package cn.aeth520.yuki.gui;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.util.message.ColorUtils;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds the anti-cheat GUI and routes its clicks.
 *
 * <p>The GUI only reads check runtime state (enabled flag, violation level, buffer), and clicks
 * change that state through methods exposed by {@link AbstractCheck}, so it depends on no internal
 * structure beyond Bukkit events.</p>
 */
public final class GuiManager {
    /** Category order and display names, kept in sync with the {@link CheckType} group constants. */
    private static final Map<String, String> CATEGORY_NAMES = new LinkedHashMap<>();
    private static final Map<String, List<CheckType>> CATEGORY_TYPES = new LinkedHashMap<>();

    static {
        CATEGORY_NAMES.put("movement", "移动");
        CATEGORY_NAMES.put("combat", "战斗");
        CATEGORY_NAMES.put("player", "玩家");
        CATEGORY_NAMES.put("misc", "杂项");

        CATEGORY_TYPES.put("movement", List.of(
                CheckType.ELYTRA, CheckType.GROUNDSPOOF, CheckType.NOSLOW,
                CheckType.MOVEMENT_VALIDATION, CheckType.SPRINT, CheckType.VEHICLE));
        CATEGORY_TYPES.put("combat", List.of(
                CheckType.AIM, CheckType.ANALYSIS, CheckType.AUTOBLOCK,
                CheckType.KILLAURA, CheckType.REACH, CheckType.VELOCITY));
        CATEGORY_TYPES.put("misc", List.of(CheckType.CLIENT, CheckType.SPAM, CheckType.CHAT));
        CATEGORY_TYPES.put("player", List.of(
                CheckType.AIRPLACE, CheckType.AUTOCLICKER, CheckType.AUTOTOTEM, CheckType.BADPACKETS,
                CheckType.BARITONE, CheckType.BLINK, CheckType.BREAK, CheckType.CRASH, CheckType.ENTITY,
                CheckType.EXPLOIT, CheckType.IMPOSSIBLE, CheckType.INTERACT, CheckType.FASTPLACE,
                CheckType.INVENTORY, CheckType.PINGSPOOF, CheckType.POST, CheckType.SCAFFOLD,
                CheckType.TIMER, CheckType.XRAY, CheckType.MULTIACTIONS));
    }

    private static final int PAGE_SIZE_FALLBACK = 45;

    private final MenuConfig menuConfig = new MenuConfig();
    /** Context of the GUI each player currently has open, used to restore it on click and paging. */
    private final Map<UUID, View> views = new ConcurrentHashMap<>();

    public MenuConfig getMenuConfig() {
        return menuConfig;
    }

    public void reload() {
        menuConfig.reload();
        views.clear();
    }

    // ------------------------------------------------------------------
    // Open
    // ------------------------------------------------------------------

    public void openMain(Player player) {
        List<AbstractCheck> checks = checksOf(player);
        if (checks == null) return;

        MenuConfig cfg = menuConfig;
        MainHolder holder = new MainHolder();
        Inventory inventory = Bukkit.createInventory(holder, cfg.mainSize(),
                ColorUtils.color(cfg.mainTitle()));
        holder.inventory = inventory;

        int fallbackSlot = 10;
        for (Map.Entry<String, String> entry : CATEGORY_NAMES.entrySet()) {
            String key = entry.getKey();
            int count = countEnabled(checks, CATEGORY_TYPES.get(key));
            int total = countTotal(checks, CATEGORY_TYPES.get(key));

            Material material = MenuConfig.material(cfg.categoryIcon(key), Material.PAPER);
            ItemStack item = new ItemStack(material);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ColorUtils.color(cfg.categoryName(key, "&f" + entry.getValue())));
                List<String> lore = new ArrayList<>();
                for (String line : cfg.categoryLore(key)) {
                    lore.add(ColorUtils.color(line
                            .replace("%enabled%", String.valueOf(count))
                            .replace("%total%", String.valueOf(total))));
                }
                if (lore.isEmpty()) {
                    lore.add(ColorUtils.color("&7启用 &a" + count + " &7/ &f" + total));
                    lore.add(ColorUtils.color("&e点击查看"));
                }
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
            int slot = cfg.categorySlot(key, fallbackSlot);
            if (slot >= 0 && slot < inventory.getSize()) {
                inventory.setItem(slot, item);
                holder.categorySlots.put(slot, key);
            }
            fallbackSlot += 2;
        }

        ItemStack filler = filler();
        if (filler != null) {
            for (int i = 0; i < inventory.getSize(); i++) {
                if (inventory.getItem(i) == null) {
                    inventory.setItem(i, filler);
                }
            }
        }

        views.put(player.getUniqueId(), new View(null, 0));
        player.openInventory(inventory);
    }

    public void openCategory(Player player, String category, int page) {
        List<AbstractCheck> all = checksOf(player);
        if (all == null) return;

        List<CheckType> types = CATEGORY_TYPES.get(category);
        if (types == null) return;

        List<AbstractCheck> filtered = new ArrayList<>();
        for (AbstractCheck check : all) {
            if (check.isUtilityClass()) continue;
            if (types.contains(check.getCheckType())) {
                filtered.add(check);
            }
        }
        filtered.sort(Comparator.comparing(AbstractCheck::getConfigName, String.CASE_INSENSITIVE_ORDER));

        MenuConfig cfg = menuConfig;
        int size = cfg.checkSize();
        List<Integer> slots = cfg.contentSlots();
        int pageSize = slots.isEmpty() ? PAGE_SIZE_FALLBACK : slots.size();
        int pages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
        if (page < 0) page = 0;
        if (page >= pages) page = pages - 1;

        CheckHolder holder = new CheckHolder(category, page);
        String title = cfg.checkTitle()
                .replace("%category%", CATEGORY_NAMES.getOrDefault(category, category))
                .replace("%page%", String.valueOf(page + 1))
                .replace("%pages%", String.valueOf(pages));
        Inventory inventory = Bukkit.createInventory(holder, size, ColorUtils.color(title));
        holder.inventory = inventory;

        int start = page * pageSize;
        for (int i = 0; i < pageSize; i++) {
            int index = start + i;
            if (index >= filtered.size()) break;
            AbstractCheck check = filtered.get(index);

            ItemStack item = buildCheckItem(cfg, check);
            int slot = slots.get(i);
            inventory.setItem(slot, item);
            holder.slotChecks.put(slot, check);
        }

        ItemStack filler = filler();
        if (filler != null) {
            for (int i = 0; i < size; i++) {
                if (inventory.getItem(i) == null) {
                    inventory.setItem(i, filler);
                }
            }
        }

        ItemStack back = simpleItem(cfg.backIcon(), cfg.backName(), null);
        if (back != null && cfg.backSlot() < size) {
            inventory.setItem(cfg.backSlot(), back);
            holder.backSlot = cfg.backSlot();
        }
        if (page > 0) {
            ItemStack prev = simpleItem(cfg.prevIcon(), cfg.prevName(), null);
            if (prev != null && cfg.prevSlot() < size) {
                inventory.setItem(cfg.prevSlot(), prev);
                holder.prevSlot = cfg.prevSlot();
            }
        }
        if (page + 1 < pages) {
            ItemStack next = simpleItem(cfg.nextIcon(), cfg.nextName(), null);
            if (next != null && cfg.nextSlot() < size) {
                inventory.setItem(cfg.nextSlot(), next);
                holder.nextSlot = cfg.nextSlot();
            }
        }

        views.put(player.getUniqueId(), new View(category, page));
        player.openInventory(inventory);
    }

    private ItemStack buildCheckItem(MenuConfig cfg, AbstractCheck check) {
        Material material = MenuConfig.material(cfg.checkIcon(), Material.PAPER);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        String name = (check.isEnabled() ? "&a" : "&c") + check.getConfigName();
        meta.setDisplayName(ColorUtils.color(name));

        String status = check.isEnabled() ? "&a已启用" : "&c已禁用";
        List<String> lore = new ArrayList<>();
        for (String line : cfg.checkLore()) {
            lore.add(ColorUtils.color(line
                    .replace("%config_name%", String.valueOf(check.getConfigName()))
                    .replace("%check_name%", String.valueOf(check.getCheckName()))
                    .replace("%type%", String.valueOf(check.getCheckType()))
                    .replace("%status%", status)
                    .replace("%violations%", format(check.getViolations()))
                    .replace("%max_vl%", String.valueOf(check.getMaxVL()))
                    .replace("%buffer%", format(check.getBuffer()))
                    .replace("%description%", String.valueOf(check.getDescription()))));
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    // ------------------------------------------------------------------
    // Click handling
    // ------------------------------------------------------------------

    /**
     * @return true when the GUI consumed this click.
     */
    public boolean handleClick(Player player, InventoryHolder holder, int slot, boolean rightClick) {
        if (holder instanceof MainHolder main) {
            String category = main.categorySlots.get(slot);
            if (category != null) {
                openCategory(player, category, 0);
                return true;
            }
            return true;
        }

        if (holder instanceof CheckHolder checkHolder) {
            if (slot == checkHolder.backSlot) {
                openMain(player);
                return true;
            }
            if (slot == checkHolder.prevSlot) {
                openCategory(player, checkHolder.category, checkHolder.page - 1);
                return true;
            }
            if (slot == checkHolder.nextSlot) {
                openCategory(player, checkHolder.category, checkHolder.page + 1);
                return true;
            }

            AbstractCheck check = checkHolder.slotChecks.get(slot);
            if (check == null) {
                return true;
            }

            if (rightClick) {
                check.setViolations(0);
                if (check instanceof Check concrete) {
                    concrete.buffer = 0;
                }
            } else {
                check.setEnabled(!check.isEnabled());
            }
            openCategory(player, checkHolder.category, checkHolder.page);
            return true;
        }

        return false;
    }

    public boolean isGuiInventory(InventoryHolder holder) {
        return holder instanceof MainHolder || holder instanceof CheckHolder;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private List<AbstractCheck> checksOf(Player player) {
        if (player == null) return null;
        var data = PluginLoader.INSTANCE.getPlayerDataManager().getPlayer(player);
        if (data == null) return null;
        return new ArrayList<>(data.getChecks());
    }

    private static int countEnabled(List<AbstractCheck> checks, List<CheckType> types) {
        int count = 0;
        for (AbstractCheck check : checks) {
            if (!check.isUtilityClass() && types.contains(check.getCheckType()) && check.isEnabled()) {
                count++;
            }
        }
        return count;
    }

    private static int countTotal(List<AbstractCheck> checks, List<CheckType> types) {
        int count = 0;
        for (AbstractCheck check : checks) {
            if (!check.isUtilityClass() && types.contains(check.getCheckType())) {
                count++;
            }
        }
        return count;
    }

    private static ItemStack simpleItem(String materialName, String displayName, List<String> lore) {
        Material material = MenuConfig.material(materialName, Material.ARROW);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ColorUtils.color(displayName));
            if (lore != null && !lore.isEmpty()) {
                List<String> colored = new ArrayList<>();
                for (String line : lore) colored.add(ColorUtils.color(line));
                meta.setLore(colored);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack filler() {
        Material material = Material.getMaterial("GRAY_STAINED_GLASS_PANE");
        if (material == null) material = Material.getMaterial("STAINED_GLASS_PANE");
        if (material == null) return null;
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            item.setItemMeta(meta);
        }
        return item;
    }

    private record View(String category, int page) {
    }

    /** Main menu holder; stores only the slot-to-category mapping. */
    public static final class MainHolder implements InventoryHolder {
        private Inventory inventory;
        private final Map<Integer, String> categorySlots = new ConcurrentHashMap<>();

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    /** Category page holder; stores the current category, page number, and slot-to-check mapping. */
    public static final class CheckHolder implements InventoryHolder {
        private final String category;
        private final int page;
        private Inventory inventory;
        private final Map<Integer, AbstractCheck> slotChecks = new ConcurrentHashMap<>();
        private int backSlot = -1;
        private int prevSlot = -1;
        private int nextSlot = -1;

        CheckHolder(String category, int page) {
            this.category = category;
            this.page = page;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }
}
