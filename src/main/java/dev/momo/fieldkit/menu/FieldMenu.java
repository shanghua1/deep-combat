package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.layout.GridShape.Cell;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.layout.SlotGroup;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class FieldMenu extends GearMenu {
    public record HitBox(int x, int y, int size, int columns, int rows) {
        public HitBox(int x, int y, int size) { this(x, y, size, 1, 1); }
        public int width() { return size*columns; }
        public int height() { return size*rows; }
    }
    private record Hit(Slot slot, HitBox bounds) {}
    private final Map<Long, List<Hit>> hitBoxes = new HashMap<>();
    private final ItemStackHandler equipment;
    private final Map<GearItem, GearContents> stores = new HashMap<>();
    private final Player owner;
    private static final Cell FIRST = new Cell(0, 0);
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] ICONS = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
        InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};
    private static final int HOTBAR = 0, POCKET = 9, OFFHAND = 15, ARMOR_START = 16, MOUNTS = 20, STORAGE = 22;
    // Resolve after item registration, in a stable order shared by client and server.
    private static final class Formats {
        static final List<GearItem> ALL = BuiltInRegistries.ITEM.stream().filter(GearItem.class::isInstance)
            .map(GearItem.class::cast).sorted(Comparator.comparing(GearItem::mount)
                .thenComparing(gear -> BuiltInRegistries.ITEM.getKey(gear))).toList();
        static final int RIG_RESERVE = ALL.stream().filter(gear -> gear.mount() == GearItem.Mount.RIG)
            .mapToInt(FieldMenu::extraRigHeight).max().orElse(0);
    }
    private static int extraRigHeight(GearItem gear) {
        return Math.max(0, LoadoutLayout.RIG_Y + gear.gridHeight() + 8 - 83);
    }
    public int rigExtra() { return mounted(0).getItem() instanceof GearItem gear ? extraRigHeight(gear) : 0; }
    public int displayY(int storedY) {
        return storedY >= 83 + Formats.RIG_RESERVE ? storedY - Formats.RIG_RESERVE + rigExtra() : storedY;
    }

    public FieldMenu(int id, Inventory inventory) {
        super(FieldKit.MENU.get(), id, inventory);
        owner = inventory.player;
        equipment = owner.level().isClientSide ? new ItemStackHandler(2) : owner.getData(FieldKit.EQUIPMENT);
        int i = 0;
        for (Cell cell : LoadoutLayout.HOTBAR.shape().cells()) addInventorySlot(inventory, i++, LoadoutLayout.HOTBAR, cell);
        for (SlotGroup group : LoadoutLayout.POCKETS) {
            SlotGroup reserved = group.moved(0, Formats.RIG_RESERVE);
            for (Cell cell : group.shape().cells()) addInventorySlot(inventory, i++, reserved, cell);
        }
        SlotGroup off = LoadoutLayout.OFFHAND;
        Slot offhand = new Slot(inventory, 40, off.iconX(FIRST), off.iconY(FIRST)) {
            @Override public void setByPlayer(ItemStack after, ItemStack before) {
                owner.onEquipItem(EquipmentSlot.OFFHAND, before, after);
                super.setByPlayer(after, before);
            }
        };
        offhand.setBackground(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD);
        add(offhand, off, FIRST);
        for (int row = 0; row < ARMOR.length; row++) {
            EquipmentSlot type = ARMOR[row];
            SlotGroup group = LoadoutLayout.armor(row);
            Slot slot = new Slot(inventory, 39 - row, group.iconX(FIRST), group.iconY(FIRST)) {
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) { return stack.canEquip(type, owner); }
                @Override public boolean mayPickup(Player player) {
                    return player.isCreative() || !EnchantmentHelper.has(getItem(), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
                }
                @Override public void setByPlayer(ItemStack after, ItemStack before) {
                    owner.onEquipItem(type, before, after);
                    super.setByPlayer(after, before);
                }
            };
            slot.setBackground(InventoryMenu.BLOCK_ATLAS, ICONS[row]);
            add(slot, group, FIRST);
        }
        for (GearItem.Mount mount : GearItem.Mount.values()) {
            SlotGroup group = LoadoutLayout.mount(mount.ordinal(), false).moved(0,
                mount == GearItem.Mount.BACKPACK ? Formats.RIG_RESERVE : 0);
            Slot slot = new SlotItemHandler(equipment, mount.ordinal(), group.iconX(FIRST), group.iconY(FIRST)) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof GearItem gear && gear.mount() == mount;
                }
                @Override public int getMaxStackSize() { return 1; }
                @Override public int getMaxStackSize(ItemStack stack) { return 1; }
            };
            add(slot, group, FIRST);
        }
        for (GearItem gear : Formats.ALL) {
            if (gear.mount() == GearItem.Mount.RIG) addGearCells(gear, LoadoutLayout.RIG_X, LoadoutLayout.RIG_Y);
            else addGearCells(gear, LoadoutLayout.BAG_X, LoadoutLayout.BAG_Y + Formats.RIG_RESERVE);
        }
    }

    private void addInventorySlot(Inventory inventory, int index, SlotGroup group, Cell cell) {
        add(new GearCell(inventory, index, group, cell, GearGrid.playerGrid(inventory, index)), group, cell);
    }
    private void add(Slot slot, SlotGroup group, Cell cell) {
        addSlot(slot);
        hitBoxes.computeIfAbsent(key(slot.x, slot.y), unused -> new ArrayList<>())
            .add(new Hit(slot, new HitBox(group.left(cell), group.top(cell), group.pitch())));
    }
    private static long key(int x, int y) { return ((long)x << 32) | (y & 0xffffffffL); }

    public HitBox hitBox(int iconX, int iconY) {
        for (Hit hit : hitBoxes.getOrDefault(key(iconX, iconY), List.of())) {
            if (!hit.slot().isActive()) continue;
            int mount = hit.slot().index - MOUNTS;
            if ((mount == 0 || mount == 1) && !mounted(mount).isEmpty()) {
                SlotGroup compact = LoadoutLayout.mount(mount, true);
                return new HitBox(compact.x(), compact.y() + (mount == 1 ? Formats.RIG_RESERVE : 0), compact.pitch());
            }
            var box = hit.bounds();
            if (hit.slot() instanceof GearCell cell) {
                var span = cell.visibleSize();
                return new HitBox(box.x, box.y, box.size, span.columns(), span.rows());
            }
            return box;
        }
        return null;
    }
    public ItemStack mounted(int index) { return equipment.getStackInSlot(index); }

    private void addGearCells(GearItem item, int originX, int originY) {
        GearContents contents = new GearContents(() -> mounted(item.mount().ordinal()), item);
        stores.put(item,contents);
        int index = 0;
        for (SlotGroup shape : item.compartments()) {
            SlotGroup group = shape.moved(originX, originY);
            GearGrid grid = new GearGrid(contents, index, group.shape());
            for (Cell cell : group.shape().cells()) {
                add(new GearCell(contents, index++, group, cell, grid), group, cell);
            }
        }
    }
    @Override public boolean stillValid(Player player) { return player == owner && player.isAlive(); }
    @Override protected net.minecraft.world.Container mountedContents(Slot origin) {
        return origin.index >= MOUNTS && origin.index < STORAGE ? stores.get(origin.getItem().getItem()) : null;
    }
    @Override protected Slot mountOf(net.minecraft.world.Container contents) {
        for (var entry:stores.entrySet()) if (entry.getValue()==contents) return getSlot(MOUNTS+entry.getKey().mount().ordinal());
        return null;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index >= rootSlots()) return quickMoveFromWindow(player,index,HOTBAR,OFFHAND,OFFHAND);
        Slot source = getSlot(index);
        if (!source.isActive() || !source.hasItem() || !source.mayPickup(player) || windows().bound(source)) return ItemStack.EMPTY;
        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        boolean moved = false;
        if (index < ARMOR_START || index >= STORAGE) {
            moved = moveItemStackTo(stack, ARMOR_START, STORAGE, false);
        }
        if (!moved && index < OFFHAND) moved = moveItemStackTo(stack, STORAGE, rootSlots(), false);
        if (!moved && index >= OFFHAND) moved = moveItemStackTo(stack, HOTBAR, OFFHAND, false);
        if (!moved && stack.getItem() instanceof GearItem && index != OFFHAND)
            moved = moveItemStackTo(stack, OFFHAND, OFFHAND+1, false);
        if (!moved && index < POCKET) moved = moveItemStackTo(stack, POCKET, OFFHAND, false);
        if (!moved && index >= POCKET && index < OFFHAND) moved = moveItemStackTo(stack, HOTBAR, POCKET, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY, original);
        else source.setChanged();
        source.onTake(player, stack);
        return original;
    }
}
