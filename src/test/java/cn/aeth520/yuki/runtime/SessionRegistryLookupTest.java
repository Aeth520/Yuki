package cn.aeth520.yuki.runtime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 无会话查询必须是纯读操作。
 *
 * <p>getPlayer(OfflinePlayer) 以前在没有会话时 new PlayerSession(...)，这会在这个
 * 查询被主线程调用时同步跑完构造链（→ Penalties.reload() → async CheckToggleEvent），
 * 把 /yuki control 之类只读查询变成刷屏异常。这里用 ASM 检查编译产物：
 * getPlayer(OfflinePlayer) 的方法体不允许出现 PlayerSession 构造调用。
 * paper-api 是 compileOnly，测试运行时不能 Class.forName 该类的依赖。</p>
 */
class SessionRegistryLookupTest {

    private static final String OWNER = "cn/aeth520/yuki/runtime/SessionRegistry";
    private static final String OFFLINE_PLAYER_DESC =
            "(Lorg/bukkit/OfflinePlayer;)Lcn/aeth520/yuki/player/PlayerSession;";
    private static final String SESSION = "cn/aeth520/yuki/player/PlayerSession";

    @Test
    @DisplayName("getPlayer(OfflinePlayer) 不构造 PlayerSession")
    void offlinePlayerLookupDoesNotConstructSession() throws IOException {
        Path file = Path.of("build", "classes", "java", "main", OWNER + ".class");
        assertTrue(Files.isRegularFile(file), "编译产物不存在: " + file.toAbsolutePath());

        List<String> violations = new ArrayList<>();
        boolean[] found = {false};
        try (InputStream in = Files.newInputStream(file)) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    if (!"getPlayer".equals(name) || !OFFLINE_PLAYER_DESC.equals(descriptor)) {
                        return null;
                    }
                    found[0] = true;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitTypeInsn(int opcode, String type) {
                            if (opcode == Opcodes.NEW && SESSION.equals(type)) {
                                violations.add("NEW " + type);
                            }
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name2,
                                                    String descriptor2, boolean isInterface) {
                            if (opcode == Opcodes.INVOKESPECIAL && SESSION.equals(owner)
                                    && "<init>".equals(name2)) {
                                violations.add("INVOKESPECIAL " + owner + ".<init>");
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG);
        }

        assertTrue(found[0], "编译产物里找不到 getPlayer(OfflinePlayer) 方法");
        assertTrue(violations.isEmpty(),
                "getPlayer(OfflinePlayer) 不得构造 PlayerSession: " + violations);
    }
}
