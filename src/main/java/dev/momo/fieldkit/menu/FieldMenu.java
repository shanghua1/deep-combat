package dev.momo.fieldkit.menu;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.Container;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.armor.TacticalArmor;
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
    private final ItemStackHandler dogTag;
    private final Map<GearItem, GearContents> stores = new HashMap<>();
    private final Player owner;
    private final Map<TacticalArmor, GearContents> vestStores = new HashMap<>();
    private final CraftingContainer crafting =
        new TransientCraftingContainer(this, 2, 2);
    private final ResultContainer result = new ResultContainer();
    private final int craftingStart;
    private final int dogTagSlotIndex;
    private static final Cell FIRST = new Cell(0, 0);
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] ICONS = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
        InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};
    private static final int HOTBAR = 0, POCKET = 10, PLAYER_END = 16, ARMOR_START = 16, MOUNTS = 20, STORAGE = 22;
    // Resolve after item registration, in a stable order shared by client and server.
    private static final class Formats {
        static final List<GearItem> ALL = BuiltInRegistries.ITEM.stream().filter(GearItem.class::isInstance)
            .map(GearItem.class::cast).sorted(Comparator.comparing(GearItem::mount)
                .thenComparing(gear -> BuiltInRegistries.ITEM.getKey(gear))).toList();
        static final List<TacticalArmor> VESTS = BuiltInRegistries.ITEM.stream().filter(TacticalArmor.class::isInstance)
            .map(TacticalArmor.class::cast).filter(TacticalArmor::hasStorage)
            .sorted(Comparator.comparing(BuiltInRegistries.ITEM::getKey)).toList();
        static final int RIG_RESERVE = java.util.stream.Stream.concat(VESTS.stream(),
            ALL.stream().filter(gear -> gear.mount() == GearItem.Mount.RIG))
            .mapToInt(FieldMenu::extraRigHeight).max().orElse(0);
    }
    private static int extraRigHeight(GearStorage gear) {
        return Math.max(0, LoadoutLayout.RIG_Y + gear.gridHeight() + 8 - 83);
    }
    public static int vestX(GearStorage storage) { return storage.gridWidth() > 90 ? 149 : LoadoutLayout.RIG_X; }
    public ItemStack storageVest() {
        ItemStack chest = owner.getItemBySlot(EquipmentSlot.CHEST);
        return TacticalArmor.hasStorage(chest) ? chest : ItemStack.EMPTY;
    }
    public int rigExtra() {
        var active = storageVest().isEmpty() ? mounted(0) : storageVest();
        return active.getItem() instanceof GearStorage storage ? extraRigHeight(storage) : 0;
    }
    public int displayY(int storedY) {
        return storedY >= 83 + Formats.RIG_RESERVE ? storedY - Formats.RIG_RESERVE + rigExtra() : storedY;
    }

    public FieldMenu(int id, Inventory inventory) {
        super(FieldKit.MENU.get(), id, inventory);
        owner = inventory.player;
        equipment = owner.level().isClientSide ? new ItemStackHandler(2) : owner.getData(FieldKit.EQUIPMENT);
        dogTag = owner.level().isClientSide ? new ItemStackHandler(1) : owner.getData(FieldKit.DOGTAG);
        int i = 0;
        addInventorySlot(inventory, i++, LoadoutLayout.HOTBAR_GOLD_0, FIRST);
        addInventorySlot(inventory, i++, LoadoutLayout.HOTBAR_GOLD_1, FIRST);
        for (Cell cell : LoadoutLayout.HOTBAR_GRID.shape().cells()) addInventorySlot(inventory, i++, LoadoutLayout.HOTBAR_GRID, cell);
        for (SlotGroup group : LoadoutLayout.POCKETS) {
            SlotGroup reserved = group.moved(0, Formats.RIG_RESERVE);
            for (Cell cell : group.shape().cells()) addInventorySlot(inventory, i++, reserved, cell);
        }
        for (int row = 0; row < ARMOR.length; row++) {
            EquipmentSlot type = ARMOR[row];
            SlotGroup group = LoadoutLayout.armor(row);
            Slot slot = new Slot(inventory, 39 - row, group.iconX(FIRST), group.iconY(FIRST)) {
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) {
                    return (!TacticalArmor.hasStorage(stack) || mounted(0).isEmpty())
                        && (stack.canEquip(type, owner) || (type == EquipmentSlot.HEAD && stack.getItem() instanceof dev.momo.fieldkit.armor.HeadsetItem));
                }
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
                @Override public boolean isActive() { return mount != GearItem.Mount.RIG || storageVest().isEmpty(); }
                @Override public boolean mayPlace(ItemStack stack) {
                    return isActive() && stack.getItem() instanceof GearItem gear && gear.mount() == mount;
                }
                @Override public int getMaxStackSize() { return 1; }
                @Override public int getMaxStackSize(ItemStack stack) { return 1; }
            };
            add(slot, group, FIRST);
        }
        for (GearItem gear : Formats.ALL) {
            var shared=stores.entrySet().stream().filter(e->e.getKey().mount()==gear.mount()
                && e.getKey().compartments().equals(gear.compartments())).map(Map.Entry::getValue).findFirst();
            if(shared.isPresent()) stores.put(gear,shared.get());
            else addGearCells(gear,gear.layoutX(),gear.layoutY()+(gear.mount()==GearItem.Mount.BACKPACK?Formats.RIG_RESERVE:0));
        }
        for (TacticalArmor vest : Formats.VESTS) {
            var contents = new GearContents(this::storageVest, vest);
            vestStores.put(vest, contents);
            addStorageCells(vest, contents, vestX(vest), LoadoutLayout.RIG_Y);
        }
        craftingStart = slots.size();
        for (int cell = 0; cell < 4; cell++) {
            var group = LoadoutLayout.CRAFT_INPUTS.get(cell);
            add(new Slot(crafting, cell, group.iconX(FIRST), group.iconY(FIRST)), group, FIRST);
        }
        var out = LoadoutLayout.CRAFT_RESULT;
        add(new ResultSlot(owner, crafting, result, 0, out.iconX(FIRST), out.iconY(FIRST)), out, FIRST);
        dogTagSlotIndex = slots.size();
        SlotGroup tagGroup = LoadoutLayout.DOGTAG.moved(0, Formats.RIG_RESERVE);
        add(new SlotItemHandler(dogTag, 0, tagGroup.iconX(FIRST), tagGroup.iconY(FIRST)) {
            @Override public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof dev.momo.fieldkit.dogtag.DogTagItem;
            }
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        }, tagGroup, FIRST);
    }

    public int dogTagSlotIndex() { return dogTagSlotIndex; }

    @Override public void slotsChanged(Container changed) {
        if (changed != crafting || !(owner instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        var input = crafting.asCraftInput();
        var stack = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
            .filter(recipe -> result.setRecipeUsed(level, player, recipe))
            .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
            .filter(item -> item.isItemEnabled(level.enabledFeatures())).orElse(ItemStack.EMPTY);
        result.setItem(0, stack);
        int output = craftingStart + 4;
        setRemoteSlot(output, stack);
        player.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), output, stack));
    }
    @Override public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, crafting);
        result.clearContent();
    }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }
    @Override public boolean canOpen(Slot slot, Player player) {
        return slot != null && slot.container != result && super.canOpen(slot, player);
    }
    @Override public boolean rotate(Player player, int index) {
        return index != craftingStart + 4 && super.rotate(player, index);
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
        GearContents contents = new GearContents(() -> item.mount() == GearItem.Mount.RIG && !storageVest().isEmpty()
            ? ItemStack.EMPTY : mounted(item.mount().ordinal()), item);
        stores.put(item,contents);
        addStorageCells(item, contents, originX, originY);
    }
    private void addStorageCells(GearStorage item, GearContents contents, int originX, int originY) {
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
    @Override protected Container mountedContents(Slot origin) {
        if (origin.index == ARMOR_START + 1 && TacticalArmor.hasStorage(origin.getItem())) return vestStores.get(origin.getItem().getItem());
        return origin.index >= MOUNTS && origin.index < STORAGE ? stores.get(origin.getItem().getItem()) : null;
    }
    @Override protected Slot mountOf(Container contents) {
        if (vestStores.containsValue(contents)) return getSlot(ARMOR_START + 1);
        for (var entry:stores.entrySet()) if (entry.getValue()==contents) return getSlot(MOUNTS+entry.getKey().mount().ordinal());
        return null;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index >= rootSlots()) return quickMoveFromWindow(player, index, HOTBAR, PLAYER_END, -1);
        Slot source = getSlot(index);
        if (!source.isActive() || !source.hasItem() || !source.mayPickup(player) || windows().bound(source)) return ItemStack.EMPTY;
        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        if (index >= craftingStart && index < dogTagSlotIndex) {
            if (!moveItemStackTo(stack, HOTBAR, PLAYER_END, false) && !moveItemStackTo(stack, STORAGE, craftingStart, false)) return ItemStack.EMPTY;
            if (source.container == result) source.onQuickCraft(stack, original);
            if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY); else source.setChanged();
            source.onTake(player, stack);
            if (source.container == result && !stack.isEmpty()) player.drop(stack, false);
            return original;
        }
        if (index == dogTagSlotIndex) {
            if (!moveItemStackTo(stack, HOTBAR, PLAYER_END, false) && !moveItemStackTo(stack, STORAGE, craftingStart, false)) return ItemStack.EMPTY;
            if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY, original); else source.setChanged();
            source.onTake(player, stack);
            return original;
        }
        boolean moved = false;
        if (index < ARMOR_START || index >= STORAGE) {
            moved = moveItemStackTo(stack, ARMOR_START, STORAGE, false);
        }
        if (!moved && index < PLAYER_END) moved = moveItemStackTo(stack, STORAGE, craftingStart, false);
        if (!moved && index >= PLAYER_END) moved = moveItemStackTo(stack, HOTBAR, PLAYER_END, false);
        if (!moved && index < POCKET) moved = moveItemStackTo(stack, POCKET, PLAYER_END, false);
        if (!moved && index >= POCKET && index < PLAYER_END) moved = moveItemStackTo(stack, HOTBAR, POCKET, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY, original);
        else source.setChanged();
        source.onTake(player, stack);
        return original;
    }
}
