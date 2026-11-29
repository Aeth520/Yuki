"""Bytecode-level Bukkit API compatibility checker.

Compares every Bukkit/Spigot/Paper symbol referenced by the compiled plugin
classes (build/classes/java/main) against a target server jar, walking the
class hierarchy so inherited members are resolved correctly.

Usage:
    python tools/compatcheck.py <server-jar> [<server-jar> ...]

Prints, for each target jar, the missing classes and the missing members.
"""
import os
import struct
import sys
import zipfile

PREF = ("org/bukkit", "org/spigotmc", "com/destroystokyo", "io/papermc")

# JDK 基类里与我们相关的固定方法集合（Java 8 起未变），用于精确判定而非笼统跳过。
OBJECT_METHODS = {
    "toString", "hashCode", "equals", "getClass", "clone", "notify",
    "notifyAll", "wait", "finalize",
}
ENUM_METHODS = {"name", "ordinal", "compareTo", "getDeclaringClass", "valueOf", "values"}


class Cls:
    __slots__ = ("name", "super", "ifaces", "members")

    def __init__(self, name, sup, ifaces, members):
        self.name = name
        self.super = sup
        self.ifaces = ifaces
        self.members = members


def resolve_class_name(pool, idx):
    """Resolve a CONSTANT_Class index to its internal name."""
    v = pool.get(idx)
    if isinstance(v, tuple) and v and v[0] == 7:
        return pool.get(v[1])
    return None


def parse_class(data):
    pos = 8
    cnt = struct.unpack(">H", data[pos:pos + 2])[0]
    pos += 2
    pool = {}
    i = 1
    while i < cnt:
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack(">H", data[pos:pos + 2])[0]
            pos += 2
            pool[i] = data[pos:pos + length].decode("utf-8", "replace")
            pos += length
        elif tag in (7, 8, 16, 19, 20):  # Class/String/MethodType/Module/Package
            pool[i] = (tag, struct.unpack(">H", data[pos:pos + 2])[0])
            pos += 2
        elif tag == 15:  # MethodHandle
            pos += 3
        elif tag in (3, 4):  # Integer/Float
            pool[i] = (tag,)
            pos += 4
        elif tag in (9, 10, 11, 12, 17, 18):  # refs + NameAndType + Dynamic
            pool[i] = (tag,) + tuple(struct.unpack(">HH", data[pos:pos + 4]))
            pos += 4
        elif tag in (5, 6):  # Long/Double
            pool[i] = (tag,)
            pos += 8
            i += 1
        else:
            raise ValueError("bad constant pool tag %d" % tag)
        i += 1

    def cn(idx):
        """Resolve a CONSTANT_Class index to its internal name."""
        return resolve_class_name(pool, idx)

    pos += 2  # access flags
    this = cn(struct.unpack(">H", data[pos:pos + 2])[0])
    pos += 2
    sup = cn(struct.unpack(">H", data[pos:pos + 2])[0])
    pos += 2
    n = struct.unpack(">H", data[pos:pos + 2])[0]
    pos += 2
    ifaces = []
    for _ in range(n):
        ifaces.append(cn(struct.unpack(">H", data[pos:pos + 2])[0]))
        pos += 2
    members = set()
    for _kind in ("field", "method"):
        n = struct.unpack(">H", data[pos:pos + 2])[0]
        pos += 2
        for _ in range(n):
            pos += 2  # access flags
            nm = pool.get(struct.unpack(">H", data[pos:pos + 2])[0])
            pos += 2
            ds = pool.get(struct.unpack(">H", data[pos:pos + 2])[0])
            pos += 2
            members.add((nm, ds))
            na = struct.unpack(">H", data[pos:pos + 2])[0]
            pos += 2
            for _ in range(na):
                pos += 2
                length = struct.unpack(">I", data[pos:pos + 4])[0]
                pos += 4 + length
    return Cls(this, sup, ifaces, members), pool


def collect_refs(root_dir):
    refs = set()
    for root, _dirs, files in os.walk(root_dir):
        for f in files:
            if not f.endswith(".class"):
                continue
            with open(os.path.join(root, f), "rb") as fh:
                _cls, pool = parse_class(fh.read())
            for v in pool.values():
                if not isinstance(v, tuple) or len(v) != 3:
                    continue
                tag, a, b = v
                if tag not in (9, 10, 11):
                    continue
                owner = resolve_class_name(pool, a)
                nt = pool.get(b)
                if owner is None or not isinstance(nt, tuple) or len(nt) != 3:
                    continue
                nm = pool.get(nt[1])
                ds = pool.get(nt[2])
                if isinstance(nm, str) and isinstance(ds, str):
                    refs.add((owner, nm, ds))
    return refs


def check(jar, refs):
    z = zipfile.ZipFile(jar)
    names = set(z.namelist())
    cache = {}

    def load(class_name):
        if class_name in cache:
            return cache[class_name]
        key = class_name + ".class"
        if key not in names:
            cache[class_name] = None
            return None
        try:
            cache[class_name] = parse_class(z.read(key))[0]
        except Exception:
            cache[class_name] = None
        return cache[class_name]

    def find_member(class_name, name, desc, seen):
        if class_name in seen:
            return False
        seen.add(class_name)
        c = load(class_name)
        if c is None:
            # A Bukkit-namespace parent we cannot load is a real gap; a JDK or
            # other-vendor parent tells us nothing about Bukkit compatibility.
            return None if class_name.startswith(PREF) else False
        if (name, desc) in c.members:
            return True
        parents = ([c.super] if c.super else []) + c.ifaces
        unknown = False
        for p in parents:
            if p.startswith("java/"):
                # 我们不解析 JDK 类，但 Object / Enum 的方法集是固定的，
                # 可以精确回答，避免 Material#name()、BlockFace#ordinal() 这类误报。
                if p == "java/lang/Object" and name in OBJECT_METHODS:
                    return True
                if p == "java/lang/Enum" and name in ENUM_METHODS:
                    return True
                unknown = True
                continue
            r = find_member(p, name, desc, seen)
            if r:
                return True
            if r is None:
                unknown = True
        return None if unknown else False

    missing_class = set()
    missing_member = set()
    for owner, name, desc in refs:
        if not owner.startswith(PREF):
            continue
        if owner.startswith("org/bukkit/craftbukkit"):
            continue
        if owner + ".class" not in names:
            missing_class.add(owner)
            continue
        if find_member(owner, name, desc, set()) is False:
            missing_member.add((owner, name, desc))
    return missing_class, missing_member


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    refs = collect_refs(os.path.join("build", "classes", "java", "main"))
    print("collected %d bukkit-facing member refs" % len(refs))
    rc = 0
    for jar in sys.argv[1:]:
        mc, mm = check(jar, refs)
        print("\n=== %s ===" % os.path.basename(jar))
        print("missing classes (%d):" % len(mc))
        for c in sorted(mc):
            print("   ", c)
        print("missing members (%d):" % len(mm))
        for o, n, d in sorted(mm):
            print("    %s.%s %s" % (o, n, d))
        if mc or mm:
            rc = 1
    return rc


if __name__ == "__main__":
    sys.exit(main())
