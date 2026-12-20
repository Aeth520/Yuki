package cn.aeth520.yuki.gui;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.config.file.YamlConfiguration;

import github.scarsz.configuralize.Language;
import org.bukkit.Material;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Menu appearance configuration.
 *
 * <p>Unlike settings/messages, the menu configuration affects only presentation, so a missing or
 * corrupt file must not stop the anti-cheat from working. It therefore follows a lenient
 * "fall back to built-in defaults on read failure" policy and takes no part in the
 * config-version merge.</p>
 */
public final class MenuConfig {
    private static final String DEFAULT_MAIN_TITLE = "&3Yuki &8» &f反作弊面板";
    private static final String DEFAULT_CHECK_TITLE = "&3Yuki &8» &f%category% &7(%page%/%pages%)";

    private static final String DEFAULT_MOVEMENT = "LEATHER_BOOTS";
    private static final String DEFAULT_COMBAT = "IRON_SWORD";
    private static final String DEFAULT_MISC = "BOOK";
    private static final String DEFAULT_PLAYER = "PLAYER_HEAD";
    private static final String DEFAULT_CHECK = "PAPER";
    private static final String DEFAULT_BACK = "ARROW";
    private static final String DEFAULT_PREV = "ARROW";
    private static final String DEFAULT_NEXT = "ARROW";

    private YamlConfiguration config;
    private long loadedAt;

    public void reload() {
        config = null;
        loadedAt = 0L;
        getConfig();
    }

    private YamlConfiguration getConfig() {
        long now = System.currentTimeMillis();
        if (config != null && now - loadedAt < 30_000L) {
            return config;
        }

        String lang = PluginLoader.INSTANCE.getPluginSettings().getLanguage() == Language.EN ? "en" : "zh";
        String resourcePath = "menu/" + lang + ".yml";

        YamlConfiguration loaded = null;
        try (InputStream in = Yuki.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in != null) {
                loaded = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
            loaded = null;
        }

        if (loaded == null) {
            File file = new File(Yuki.getInstance().getDataFolder(), "menu.yml");
            if (file.isFile()) {
                try {
                    loaded = YamlConfiguration.loadConfiguration(file);
                } catch (Exception ignored) {
                    loaded = null;
                }
            }
        }

        config = loaded;
        loadedAt = now;
        return config;
    }

    private String string(String path, String def) {
        YamlConfiguration yaml = getConfig();
        if (yaml == null) return def;
        String value = yaml.getString(path);
        return value == null ? def : value;
    }

    private List<String> stringList(String path) {
        YamlConfiguration yaml = getConfig();
        if (yaml == null) return Collections.emptyList();
        List<String> value = yaml.getStringList(path);
        return value == null ? Collections.emptyList() : new ArrayList<>(value);
    }

    public String mainTitle() {
        return string("main.title", DEFAULT_MAIN_TITLE);
    }

    public int mainSize() {
        YamlConfiguration yaml = getConfig();
        int size = yaml == null ? 27 : yaml.getInt("main.size", 27);
        if (size < 9) size = 9;
        if (size > 54) size = 54;
        return (size / 9) * 9;
    }

    public String checkTitle() {
        return string("checks.title", DEFAULT_CHECK_TITLE);
    }

    public int checkSize() {
        YamlConfiguration yaml = getConfig();
        int size = yaml == null ? 54 : yaml.getInt("checks.size", 54);
        if (size < 27) size = 27;
        if (size > 54) size = 54;
        return (size / 9) * 9;
    }

    public String categoryName(String key, String def) {
        return string("main.items." + key + ".name", def);
    }

    public List<String> categoryLore(String key) {
        return stringList("main.items." + key + ".lore");
    }

    public int categorySlot(String key, int def) {
        YamlConfiguration yaml = getConfig();
        return yaml == null ? def : yaml.getInt("main.items." + key + ".slot", def);
    }

    public String categoryIcon(String key) {
        String def = switch (key) {
            case "movement" -> DEFAULT_MOVEMENT;
            case "combat" -> DEFAULT_COMBAT;
            case "player" -> DEFAULT_PLAYER;
            default -> DEFAULT_MISC;
        };
        return string("main.items." + key + ".material", def);
    }

    public String checkIcon() {
        return string("checks.item.material", DEFAULT_CHECK);
    }

    public List<String> checkLore() {
        List<String> lore = stringList("checks.item.lore");
        if (lore.isEmpty()) {
            lore = new ArrayList<>(List.of(
                    "&8%config_name%",
                    "",
                    "&7类型 &f%type%",
                    "&7状态 %status%",
                    "&7违规值 &f%violations% &7/ &f%max_vl%",
                    "&7缓冲 &f%buffer%",
                    "",
                    "&e左键 &7切换该检查",
                    "&e右键 &7重置违规值"
            ));
        }
        return lore;
    }

    public String backIcon() {
        return string("checks.controls.back.material", DEFAULT_BACK);
    }

    public String backName() {
        return string("checks.controls.back.name", "&c返回");
    }

    public int backSlot() {
        YamlConfiguration yaml = getConfig();
        return yaml == null ? 45 : yaml.getInt("checks.controls.back.slot", 45);
    }

    public String prevIcon() {
        return string("checks.controls.prev.material", DEFAULT_PREV);
    }

    public String prevName() {
        return string("checks.controls.prev.name", "&e上一页");
    }

    public int prevSlot() {
        YamlConfiguration yaml = getConfig();
        return yaml == null ? 48 : yaml.getInt("checks.controls.prev.slot", 48);
    }

    public String nextIcon() {
        return string("checks.controls.next.material", DEFAULT_NEXT);
    }

    public String nextName() {
        return string("checks.controls.next.name", "&e下一页");
    }

    public int nextSlot() {
        YamlConfiguration yaml = getConfig();
        return yaml == null ? 50 : yaml.getInt("checks.controls.next.slot", 50);
    }

    public List<Integer> contentSlots() {
        List<Integer> slots = new ArrayList<>();
        YamlConfiguration yaml = getConfig();
        if (yaml != null) {
            for (Integer slot : yaml.getIntegerList("checks.content-slots")) {
                if (slot != null && slot >= 0 && slot < checkSize()) {
                    slots.add(slot);
                }
            }
        }
        if (slots.isEmpty()) {
            int size = checkSize();
            for (int i = 0; i < size - 9; i++) {
                slots.add(i);
            }
        }
        return slots;
    }

    /**
     * Falls back through the candidate aliases when the 1.8 and newer material names differ,
     * so one unknown material name cannot keep the whole menu from opening.
     */
    public static Material material(String name, Material fallback) {
        if (name == null || name.isEmpty()) return fallback;
        String upper = name.toUpperCase();
        Material material = Material.getMaterial(upper);
        if (material != null) return material;

        // Common material name differences between 1.8 and 1.9+.
        for (String alias : ALIASES.getOrDefault(upper, List.of())) {
            material = Material.getMaterial(alias);
            if (material != null) return material;
        }
        return fallback;
    }

    private static final java.util.Map<String, List<String>> ALIASES = java.util.Map.of(
            "PLAYER_HEAD", List.of("SKULL_ITEM"),
            "PLAYER_HEAD_ITEM", List.of("SKULL_ITEM"),
            "GRAY_STAINED_GLASS_PANE", List.of("STAINED_GLASS_PANE"),
            "BLACK_STAINED_GLASS_PANE", List.of("STAINED_GLASS_PANE"),
            "IRON_SWORD", List.of("IRON_SWORD"),
            "LEATHER_BOOTS", List.of("LEATHER_BOOTS"),
            "ENCHANTED_BOOK", List.of("ENCHANTED_BOOK"),
            "CLOCK", List.of("WATCH"),
            "COMPASS", List.of("COMPASS")
    );
}
