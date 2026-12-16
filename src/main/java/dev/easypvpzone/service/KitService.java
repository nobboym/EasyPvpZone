package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Kit;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class KitService {
    private static final int HELMET_SLOT = 10;
    private static final int CHESTPLATE_SLOT = 12;
    private static final int LEGGINGS_SLOT = 14;
    private static final int BOOTS_SLOT = 16;
    private static final int SAVE_SLOT = 0;
    private static final int CANCEL_SLOT = 8;
    private static final Set<Integer> ARMOR_SLOTS =
            Set.of(HELMET_SLOT, CHESTPLATE_SLOT, LEGGINGS_SLOT, BOOTS_SLOT);

    private final EasyPvpZonePlugin plugin;
    private final File file;
    private final Map<String, Kit> kits = new LinkedHashMap<>();

    public KitService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "kits.yml");
        load();
    }

    public Kit get(String name) {
        return name == null ? null : kits.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<Kit> all() {
        return kits.values();
    }

    public boolean create(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (kits.containsKey(key)) return false;
        kits.put(key, new Kit(name, null, null));
        save();
        return true;
    }

    public boolean delete(String name) {
        boolean result = kits.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (result) save();
        return result;
    }

    public void apply(org.bukkit.entity.Player player, Kit kit) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(kit.armor());
        ItemStack[] contents = kit.contents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item != null && item.getType() == Material.BOW && plugin.rules().makeBowsInfinite())
                item.addUnsafeEnchantment(Enchantment.INFINITY, 1);
            player.getInventory().setItem(slot, item);
        }
        player.getInventory().setItemInOffHand(null);
        player.updateInventory();
    }

    public Inventory openEditor(Kit kit) {
        KitEditor holder = new KitEditor(kit.name());
        Inventory inventory = Bukkit.createInventory(holder, 54, "EasyPvpZone Kit: " + kit.name());
        holder.inventory = inventory;
        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < inventory.getSize(); slot++)
            if (!isEditable(slot)) inventory.setItem(slot, filler);
        inventory.setItem(1, named(Material.PAPER, "Helmet"));
        inventory.setItem(3, named(Material.PAPER, "Chestplate"));
        inventory.setItem(5, named(Material.PAPER, "Leggings"));
        inventory.setItem(7, named(Material.PAPER, "Boots"));
        inventory.setItem(0, named(Material.LIME_DYE, "Save Kit"));
        inventory.setItem(8, named(Material.BARRIER, "Discard Changes"));
        inventory.setItem(17, named(Material.CHEST, "Kit Inventory (first row is hotbar)"));

        ItemStack[] armor = kit.armor();
        inventory.setItem(HELMET_SLOT, armor[3]);
        inventory.setItem(CHESTPLATE_SLOT, armor[2]);
        inventory.setItem(LEGGINGS_SLOT, armor[1]);
        inventory.setItem(BOOTS_SLOT, armor[0]);
        ItemStack[] contents = kit.contents();
        for (int slot = 0; slot < contents.length; slot++)
            inventory.setItem(18 + slot, contents[slot]);
        return inventory;
    }

    public boolean isEditor(Inventory inventory) {
        return inventory.getHolder() instanceof KitEditor;
    }

    public void handleEditorClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof KitEditor editor)) return;
        int rawSlot = event.getRawSlot();
        if (rawSlot == SAVE_SLOT) {
            event.setCancelled(true);
            saveEditor(editor);
            event.getWhoClicked().closeInventory();
            return;
        }
        if (rawSlot == CANCEL_SLOT) {
            event.setCancelled(true);
            editor.discarded = true;
            event.getWhoClicked().closeInventory();
            return;
        }
        if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
            if (event.isShiftClick()) event.setCancelled(true);
            return;
        }
        if (!isEditable(rawSlot) || event.isShiftClick() || event.getHotbarButton() >= 0) {
            event.setCancelled(true);
            return;
        }
        ItemStack cursor = event.getCursor();
        if (!cursor.getType().isAir() && ARMOR_SLOTS.contains(rawSlot) && !accepts(rawSlot, cursor))
            event.setCancelled(true);
    }

    public void handleEditorDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof KitEditor)) return;
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < event.getView().getTopInventory().getSize() && !isEditable(rawSlot)) {
                event.setCancelled(true);
                return;
            }
            ItemStack incoming = event.getNewItems().get(rawSlot);
            if (ARMOR_SLOTS.contains(rawSlot)
                    && incoming != null
                    && !incoming.getType().isAir()
                    && !accepts(rawSlot, incoming)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    public void closeEditor(Inventory inventory) {
        if (inventory.getHolder() instanceof KitEditor editor && !editor.discarded)
            saveEditor(editor);
    }

    private void saveEditor(KitEditor editor) {
        Inventory inventory = editor.inventory;
        ItemStack[] armor = new ItemStack[4];
        armor[3] = inventory.getItem(HELMET_SLOT);
        armor[2] = inventory.getItem(CHESTPLATE_SLOT);
        armor[1] = inventory.getItem(LEGGINGS_SLOT);
        armor[0] = inventory.getItem(BOOTS_SLOT);
        ItemStack[] contents = new ItemStack[36];
        for (int slot = 0; slot < contents.length; slot++)
            contents[slot] = inventory.getItem(18 + slot);
        kits.put(editor.name.toLowerCase(Locale.ROOT), new Kit(editor.name, contents, armor));
        save();
    }

    private boolean accepts(int slot, ItemStack item) {
        String name = item.getType().name();
        return switch (slot) {
            case HELMET_SLOT ->
                    name.endsWith("_HELMET") || item.getType() == Material.TURTLE_HELMET;
            case CHESTPLATE_SLOT ->
                    name.endsWith("_CHESTPLATE") || item.getType() == Material.ELYTRA;
            case LEGGINGS_SLOT -> name.endsWith("_LEGGINGS");
            case BOOTS_SLOT -> name.endsWith("_BOOTS");
            default -> false;
        };
    }

    private boolean isEditable(int slot) {
        return ARMOR_SLOTS.contains(slot) || slot >= 18 && slot <= 53;
    }

    public void load() {
        kits.clear();
        ConfigurationSection root =
                YamlConfiguration.loadConfiguration(file).getConfigurationSection("kits");
        if (root == null) return;
        for (String name : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(name);
            kits.put(
                    name.toLowerCase(Locale.ROOT),
                    new Kit(
                            name,
                            items(
                                    section,
                                    section != null && section.contains("contents")
                                            ? "contents"
                                            : "hotbar",
                                    36),
                            items(section, "armor", 4)));
        }
    }

    public void save() {
        YamlConfiguration config = new YamlConfiguration();
        for (Kit kit : kits.values()) {
            config.set("kits." + kit.name() + ".contents", kit.contents());
            config.set("kits." + kit.name() + ".armor", kit.armor());
        }
        try {
            config.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save kits.yml", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private ItemStack[] items(ConfigurationSection section, String key, int size) {
        ItemStack[] result = new ItemStack[size];
        if (section == null) return result;
        List<ItemStack> values = (List<ItemStack>) section.getList(key, List.of());
        for (int i = 0; i < Math.min(size, values.size()); i++) result[i] = values.get(i);
        return result;
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        item.setItemMeta(meta);
        return item;
    }

    private static final class KitEditor implements InventoryHolder {
        private final String name;
        private Inventory inventory;
        private boolean discarded;

        private KitEditor(String name) {
            this.name = name;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
