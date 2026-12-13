package cn.aetheris.yuki.check;

import cn.aetheris.yuki.functionality.CheckNameMatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Config-integrity guard for {@code punishments/*.yml}.
 *
 * <p>The dangerous failure mode here is silent: a group whose {@code checks:} entry no longer matches
 * any {@code @CheckData} name (renamed check, typo, wrong case) still loads fine, logs nothing, and
 * simply never punishes anybody. These tests make that a build failure instead.</p>
 *
 * <p>Check names are read straight out of the compiled bytecode with ASM rather than via
 * {@code Class.forName}: {@code paper-api} is {@code compileOnly}, so it is absent from the test
 * runtime classpath and loading a check class would blow up with {@code NoClassDefFoundError}.</p>
 */
class PunishmentConfigIntegrityTest {

    /** One {@code @CheckData} declaration, reduced to what the matcher cares about. */
    private record CheckInfo(String name, String configName, boolean utility) {
    }

    // --- bytecode scan ---

    private static List<CheckInfo> scanChecks() throws IOException {
        Path classesRoot = Path.of("build", "classes", "java", "main");
        assertTrue(Files.isDirectory(classesRoot),
                "compiled main classes not found at " + classesRoot.toAbsolutePath()
                        + " — the test task must run after 'classes'");

        List<CheckInfo> checks = new ArrayList<>();
        try (Stream<Path> files = Files.walk(classesRoot)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                CheckInfo info = readCheckData(file);
                if (info != null) checks.add(info);
            }
        }
        assertTrue(checks.size() > 100, "expected the @CheckData scan to find many checks, got " + checks.size());
        return checks;
    }

    private static CheckInfo readCheckData(Path classFile) throws IOException {
        byte[] bytes = Files.readAllBytes(classFile);
        CheckInfo[] found = new CheckInfo[1];

        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (!"Lcn/aetheris/yuki/check/CheckData;".equals(descriptor)) return null;
                Map<String, Object> values = new LinkedHashMap<>();
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(String key, Object value) {
                        values.put(key, value);
                    }

                    @Override
                    public void visitEnd() {
                        String name = (String) values.getOrDefault("name", "UNKNOWN");
                        String configName = (String) values.getOrDefault("configName", "DEFAULT");
                        if ("DEFAULT".equals(configName)) configName = name;
                        boolean utility = Boolean.TRUE.equals(values.get("utilityClass"));
                        found[0] = new CheckInfo(name, configName, utility);
                    }
                };
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

        return found[0];
    }

    // --- yml ---

    @SuppressWarnings("unchecked")
    private static Map<String, Object> loadPunishments(String language) throws IOException {
        String resource = "/punishments/" + language + ".yml";
        try (InputStream in = PunishmentConfigIntegrityTest.class.getResourceAsStream(resource)) {
            if (in == null) fail("missing classpath resource " + resource);
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                Object root = new Yaml().load(reader);
                Map<String, Object> rootMap = (Map<String, Object>) root;
                Map<String, Object> groups = (Map<String, Object>) rootMap.get("Punishments");
                assertTrue(groups != null && !groups.isEmpty(), resource + " has no Punishments section");
                return groups;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> stringList(Map<String, Object> group, String key) {
        Object value = group.get(key);
        if (value == null) return List.of();
        List<String> out = new ArrayList<>();
        for (Object entry : (List<Object>) value) out.add(String.valueOf(entry));
        return out;
    }

    // --- tests ---

    @Test
    @DisplayName("zh.yml and en.yml define exactly the same punishment groups")
    void languagesHaveIdenticalGroups() throws IOException {
        Set<String> zh = new TreeSet<>(loadPunishments("zh").keySet());
        Set<String> en = new TreeSet<>(loadPunishments("en").keySet());

        Set<String> onlyZh = new TreeSet<>(zh);
        onlyZh.removeAll(en);
        Set<String> onlyEn = new TreeSet<>(en);
        onlyEn.removeAll(zh);

        assertEquals(Set.of(), onlyZh, "groups present only in zh.yml");
        assertEquals(Set.of(), onlyEn, "groups present only in en.yml");
    }

    @Test
    @DisplayName("every checks: entry matches at least one real check")
    void everyChecksEntryMatchesARealCheck() throws IOException {
        List<CheckInfo> checks = scanChecks();

        for (String language : List.of("zh", "en")) {
            Map<String, Object> groups = loadPunishments(language);
            List<String> dead = new ArrayList<>();

            for (Map.Entry<String, Object> entry : groups.entrySet()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> group = (Map<String, Object>) entry.getValue();
                List<String> tokens = stringList(group, "checks");

                if (tokens.isEmpty()) {
                    dead.add(language + " / " + entry.getKey() + ": no checks: entries");
                    continue;
                }

                // A group is only useful if at least one *positive* token matches something.
                boolean anyMatch = false;
                for (String token : tokens) {
                    CheckNameMatcher.Token parsed = CheckNameMatcher.Token.parse(token);
                    if (parsed.isBlank() || parsed.negated()) continue;
                    if (matchesAny(parsed, checks)) {
                        anyMatch = true;
                        break;
                    }
                }
                if (!anyMatch) {
                    dead.add(language + " / " + entry.getKey() + ": " + tokens + " matches no check");
                }
            }

            assertEquals(List.of(), dead, "punishment groups that can never fire (" + language + ".yml)");
        }
    }

    @Test
    @DisplayName("every group carries at least one command")
    void everyGroupHasCommands() throws IOException {
        for (String language : List.of("zh", "en")) {
            Map<String, Object> groups = loadPunishments(language);
            List<String> empty = new ArrayList<>();
            for (Map.Entry<String, Object> entry : groups.entrySet()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> group = (Map<String, Object>) entry.getValue();
                if (stringList(group, "commands").isEmpty()) empty.add(entry.getKey());
            }
            assertEquals(List.of(), empty, "groups without commands (" + language + ".yml)");
        }
    }

    @Test
    @DisplayName("every command in both ymls parses")
    void everyCommandParses() throws IOException {
        List<String> broken = new ArrayList<>();
        for (String language : List.of("zh", "en")) {
            Map<String, Object> groups = loadPunishments(language);
            for (Map.Entry<String, Object> entry : groups.entrySet()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> group = (Map<String, Object>) entry.getValue();
                for (String command : stringList(group, "commands")) {
                    if (cn.aetheris.yuki.functionality.PunishmentCommandParser.parse(command, null) == null) {
                        broken.add(language + " / " + entry.getKey() + ": " + command);
                    }
                }
            }
        }
        assertEquals(List.of(), broken, "unparseable commands: they would be silently dropped at load time");
    }

    @Test
    @DisplayName("no check name is declared twice")
    void checkNamesAreUnique() throws IOException {
        List<CheckInfo> checks = scanChecks();
        Set<String> seen = new LinkedHashSet<>();
        Set<String> duplicates = new TreeSet<>();
        for (CheckInfo check : checks) {
            // Utility classes are shared infrastructure, never registered as checks, and are
            // annotated without a name on purpose (they all collapse to the UNKNOWN default).
            // They therefore do not occupy the check namespace and must not be compared here.
            if (check.utility()) continue;
            if (!seen.add(check.configName())) duplicates.add(check.configName());
        }
        assertEquals(Set.of(), duplicates, "duplicate @CheckData config names");
    }

    @Test
    @DisplayName("no utility class leaked into a punishment group's positive tokens")
    void utilityClassesAreNotPunished() throws IOException {
        List<CheckInfo> checks = scanChecks();
        Set<String> utilityNames = new TreeSet<>();
        for (CheckInfo check : checks) {
            if (check.utility()) {
                utilityNames.add(check.name().toLowerCase(Locale.ROOT));
                utilityNames.add(check.configName().toLowerCase(Locale.ROOT));
            }
        }

        List<String> offenders = new ArrayList<>();
        for (String language : List.of("zh", "en")) {
            for (Map.Entry<String, Object> entry : loadPunishments(language).entrySet()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> group = (Map<String, Object>) entry.getValue();
                for (String token : stringList(group, "checks")) {
                    CheckNameMatcher.Token parsed = CheckNameMatcher.Token.parse(token);
                    if (parsed.isBlank() || parsed.negated()) continue;
                    for (String utilityName : utilityNames) {
                        if (parsed.matchesName(utilityName, utilityName)) {
                            offenders.add(language + " / " + entry.getKey() + ": " + token + " -> " + utilityName);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), offenders, "utility (infrastructure) classes must not be punished");
    }

    private static boolean matchesAny(CheckNameMatcher.Token token, List<CheckInfo> checks) {
        for (CheckInfo check : checks) {
            if (check.utility()) continue;
            if (token.matchesName(check.configName(), check.name())) return true;
        }
        return false;
    }
}
