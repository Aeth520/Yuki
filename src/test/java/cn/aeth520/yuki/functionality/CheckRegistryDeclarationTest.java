package cn.aeth520.yuki.functionality;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Guards the single declaration table in {@code CheckRegistry}.
 *
 * <p>The table is the only place a check becomes live, so the failure modes worth failing the build
 * over are all silent at runtime: a class declared in a phase whose interface it does not implement
 * (registered, never called), the same class declared twice in one phase (two instances, double
 * buffer), or a stale entry whose class no longer exists (crash on first player join).</p>
 *
 * <p>Declarations are read from the source file and the interface hierarchy from compiled bytecode.
 * {@code paper-api} is {@code compileOnly}, so check classes cannot be loaded with
 * {@code Class.forName} in the test runtime — ASM is the only option here.</p>
 */
class CheckRegistryDeclarationTest {

    private static final Path SOURCE =
            Path.of("src", "main", "java", "cn", "aeth520", "yuki", "functionality", "CheckRegistry.java");
    private static final Path CLASSES = Path.of("build", "classes", "java", "main");

    /** {@code declare(X.class, X::new, PHASE, ...)} — captures the class and the phase list. */
    private static final Pattern DECLARE = Pattern.compile(
            "declare\\(\\s*(\\w+)\\.class\\s*,.*?,\\s*((?:[A-Z][A-Z_]*)(?:\\s*,\\s*[A-Z][A-Z_]*)*)\\s*\\)");

    /** The interface each phase dispatches through; mirrors {@link CheckPhase}. */
    private static final Map<String, String> REQUIRED_INTERFACE = Map.ofEntries(
            Map.entry("PACKET", "cn/aeth520/yuki/check/type/PacketCheck"),
            Map.entry("PRE_VIA_PACKET", "cn/aeth520/yuki/check/type/PacketCheck"),
            Map.entry("PRE_PREDICTION", "cn/aeth520/yuki/check/type/PacketCheck"),
            Map.entry("POSITION", "cn/aeth520/yuki/check/type/PositionCheck"),
            Map.entry("ROTATION", "cn/aeth520/yuki/check/type/RotationCheck"),
            Map.entry("VEHICLE", "cn/aeth520/yuki/check/type/VehicleCheck"),
            Map.entry("PRE_VIA_POST_PREDICTION", "cn/aeth520/yuki/check/type/PostPredictionCheck"),
            Map.entry("POST_PREDICTION", "cn/aeth520/yuki/check/type/PostPredictionCheck"),
            Map.entry("BLOCK_PLACE", "cn/aeth520/yuki/check/type/BlockPlaceCheck"),
            Map.entry("BLOCK_BREAK", "cn/aeth520/yuki/check/type/BlockBreakCheck"));

    /** One row of the table. */
    private record Declaration(String simpleName, List<String> phases) {
    }

    // --- source scan ---

    private static List<Declaration> readDeclarations() throws IOException {
        assertTrue(Files.isRegularFile(SOURCE), "declaration table not found at " + SOURCE.toAbsolutePath());
        String source = Files.readString(SOURCE, StandardCharsets.UTF_8);

        List<Declaration> declarations = new ArrayList<>();
        Matcher matcher = DECLARE.matcher(source);
        while (matcher.find()) {
            List<String> phases = new ArrayList<>();
            for (String phase : matcher.group(2).split(",")) {
                phases.add(phase.trim());
            }
            declarations.add(new Declaration(matcher.group(1), List.copyOf(phases)));
        }
        return declarations;
    }

    // --- bytecode hierarchy ---

    /** Superclass and interfaces of one class, as internal names. */
    private record Shape(String superName, Set<String> interfaces) {
    }

    private static Shape shapeOf(String internalName) throws IOException {
        Path file = CLASSES.resolve(internalName + ".class");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            ClassReader reader = new ClassReader(in);
            Set<String> interfaces = new LinkedHashSet<>(List.of(reader.getInterfaces()));
            return new Shape(reader.getSuperName(), interfaces);
        }
    }

    /**
     * Whether {@code internalName} implements or extends {@code target}.
     *
     * <p>Walks the superclass chain because some phases are served by a concrete base class
     * ({@code BlockPlaceCheck}) rather than an interface.</p>
     */
    private static boolean isAssignableTo(String internalName, String target, Map<String, Shape> cache)
            throws IOException {
        if (internalName == null) {
            return false;
        }
        if (internalName.equals(target)) {
            return true;
        }
        Shape shape = cache.get(internalName);
        if (shape == null && !cache.containsKey(internalName)) {
            shape = shapeOf(internalName);
            cache.put(internalName, shape);
        }
        if (shape == null) {
            return false;
        }
        if (shape.interfaces().contains(target)) {
            return true;
        }
        for (String parent : shape.interfaces()) {
            if (isAssignableTo(parent, target, cache)) {
                return true;
            }
        }
        return isAssignableTo(shape.superName(), target, cache);
    }

    private static String internalNameOf(String simpleName, Map<String, String> bySimpleName) throws IOException {
        String cached = bySimpleName.get(simpleName);
        if (cached != null) {
            return cached;
        }
        try (Stream<Path> files = Files.walk(CLASSES)) {
            List<Path> matches = files
                    .filter(path -> path.getFileName().toString().equals(simpleName + ".class"))
                    .toList();
            if (matches.isEmpty()) {
                bySimpleName.put(simpleName, null);
                return null;
            }
            if (matches.size() > 1) {
                fail("ambiguous check class name '" + simpleName + "': " + matches);
            }
            String internal = CLASSES.relativize(matches.get(0)).toString()
                    .replace('\\', '/')
                    .replaceAll("\\.class$", "");
            bySimpleName.put(simpleName, internal);
            return internal;
        }
    }

    // --- tests ---

    @Test
    @DisplayName("every declared check exists as a compiled class")
    void declarationsResolve() throws IOException {
        assertTrue(Files.isDirectory(CLASSES),
                "compiled main classes not found at " + CLASSES.toAbsolutePath()
                        + " — the test task must run after 'classes'");

        List<String> missing = new ArrayList<>();
        Map<String, String> bySimpleName = new HashMap<>();
        for (Declaration declaration : readDeclarations()) {
            if (internalNameOf(declaration.simpleName(), bySimpleName) == null) {
                missing.add(declaration.simpleName());
            }
        }
        assertTrue(missing.isEmpty(), "declared but not compiled: " + missing);
    }

    @Test
    @DisplayName("every declared check implements the interface its phase dispatches through")
    void declarationsServeTheirPhase() throws IOException {
        Map<String, Shape> shapes = new HashMap<>();
        Map<String, String> bySimpleName = new HashMap<>();
        List<String> mismatches = new ArrayList<>();

        for (Declaration declaration : readDeclarations()) {
            String internal = internalNameOf(declaration.simpleName(), bySimpleName);
            if (internal == null) {
                continue;
            }
            for (String phase : declaration.phases()) {
                String required = REQUIRED_INTERFACE.get(phase);
                if (required == null) {
                    mismatches.add(declaration.simpleName() + " declares unknown phase " + phase);
                    continue;
                }
                if (!isAssignableTo(internal, required, shapes)) {
                    mismatches.add(declaration.simpleName() + " is declared in " + phase
                            + " but does not implement " + required.substring(required.lastIndexOf('/') + 1));
                }
            }
        }
        assertTrue(mismatches.isEmpty(), String.join("\n", mismatches));
    }

    @Test
    @DisplayName("no check is declared twice in the same phase")
    void noDuplicatePhaseDeclarations() throws IOException {
        Map<String, Integer> seen = new LinkedHashMap<>();
        List<String> duplicates = new ArrayList<>();
        for (Declaration declaration : readDeclarations()) {
            for (String phase : declaration.phases()) {
                String key = phase + "/" + declaration.simpleName();
                if (seen.merge(key, 1, Integer::sum) > 1) {
                    duplicates.add(key);
                }
            }
        }
        assertTrue(duplicates.isEmpty(), "duplicate declarations: " + duplicates);
    }

    @Test
    @DisplayName("the table still covers the full check set")
    void tableIsNotEmpty() throws IOException {
        List<Declaration> declarations = readDeclarations();
        assertFalse(declarations.isEmpty(), "no declarations parsed — the declare(...) format changed");

        Set<String> distinct = new LinkedHashSet<>();
        for (Declaration declaration : declarations) {
            distinct.add(declaration.simpleName());
        }
        assertTrue(distinct.size() > 200,
                "only " + distinct.size() + " distinct checks declared — expected the full set");
    }

    @Test
    @DisplayName("each phase still declares the same number of checks as before the table rewrite")
    void phaseCountsAreStable() throws IOException {
        Map<String, Integer> expected = Map.ofEntries(
                Map.entry("PACKET", 127),
                Map.entry("PRE_VIA_PACKET", 7),
                Map.entry("PRE_PREDICTION", 20),
                Map.entry("POSITION", 3),
                Map.entry("ROTATION", 34),
                Map.entry("VEHICLE", 1),
                Map.entry("PRE_VIA_POST_PREDICTION", 5),
                Map.entry("POST_PREDICTION", 47),
                Map.entry("BLOCK_PLACE", 17),
                Map.entry("BLOCK_BREAK", 13));

        Map<String, Integer> actual = new LinkedHashMap<>();
        for (String phase : expected.keySet()) {
            actual.put(phase, 0);
        }
        for (Declaration declaration : readDeclarations()) {
            for (String phase : declaration.phases()) {
                actual.merge(phase, 1, Integer::sum);
            }
        }

        List<String> drift = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : expected.entrySet()) {
            int count = actual.getOrDefault(entry.getKey(), 0);
            if (count != entry.getValue()) {
                drift.add(entry.getKey() + ": expected " + entry.getValue() + " but found " + count);
            }
        }
        assertTrue(drift.isEmpty(), "phase membership changed:\n" + String.join("\n", drift)
                + "\nIf a check was added or moved on purpose, update the expected counts here.");
    }
}
