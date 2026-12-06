package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.GearItem.Footprint;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.layout.GridShape;
import dev.momo.fieldkit.layout.SlotGroup;
import dev.momo.fieldkit.layout.LoadoutLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Only the anchor stores an ItemStack. Other occupied cells are derived from the compartment mask. */
public final class GearGrid {
    public interface PlayerGrids { List<GearGrid> fieldkit$grids(); }
    private final Container container;
    private final GridShape shape;
    private final int first;
    private final Footprint[] shapes, visible;
    private final int[] owners;
    private boolean initialized;
    private int golden;
    public GearGrid(Container container, int first, GridShape shape) {
        this.container = container;
        this.first = first;
        this.shape = shape;
        int count = shape.cells().size();
        shapes = new Footprint[count];
        visible = new Footprint[count];
        owners = new int[count];
    }
    public static List<GearGrid> compartments(Container container, List<SlotGroup> groups, int first) {
        List<GearGrid> grids = new ArrayList<>();
        for (SlotGroup group : groups) {
            grids.add(new GearGrid(container, first, group.shape()));
            first += group.shape().cells().size();
        }
        return grids;
    }
    public static List<GearGrid> playerGrids(Inventory inventory) {
        List<GearGrid> result = new ArrayList<>();
        result.add(new GearGrid(inventory, 0, LoadoutLayout.BELT));
        result.addAll(compartments(inventory, LoadoutLayout.POCKETS, 9));
        return result;
    }
    public static GearGrid at(List<GearGrid> grids, int index) {
        for (var grid : grids) if (index >= grid.first && index < grid.first + grid.owners.length) return grid;
        return null;
    }
    public static GearGrid playerGrid(Inventory inventory, int index) {
        return index >= 0 && index < 15 ? at(((PlayerGrids)inventory).fieldkit$grids(), index) : null;
    }
    private static Footprint sizeOf(ItemStack stack) {
        return dev.momo.fieldkit.ItemProfile.size(stack);
    }
    private void refresh() {
        int unlocked = first == 0 && shape == LoadoutLayout.BELT && container instanceof Inventory inv
            ? dev.momo.fieldkit.skill.Training.goldenSlots(inv.player) : 0;
        boolean changed = !initialized || unlocked != golden;
        golden = unlocked;
        for (int i=0; i<shapes.length; i++) {
            ItemStack stack = container.getItem(first+i);
            Footprint size = stack.isEmpty() ? null : i < golden ? Footprint.SINGLE : sizeOf(stack);
            if (size != shapes[i]) { shapes[i] = size; changed = true; }
        }
        if (!changed) return;
        initialized = true;
        for (int i=0; i<owners.length; i++) {
            owners[i] = shapes[i] == null ? -1 : i;
            visible[i] = Footprint.SINGLE;
        }
        for (int i=0; i<shapes.length; i++) {
            Footprint size = shapes[i];
            if (size == null || size == Footprint.SINGLE || !fits(i, size)) continue;
            var cell = shape.cells().get(i);
            for (int y=0; y<size.rows(); y++) for (int x=0; x<size.columns(); x++)
                owners[shape.indexAt(cell.column()+x, cell.row()+y)] = i;
            visible[i] = size;
        }
    }
    private boolean fits(int local, Footprint size) {
        var origin = shape.cells().get(local);
        for (int y=0; y<size.rows(); y++) for (int x=0; x<size.columns(); x++) {
            int i = shape.indexAt(origin.column()+x, origin.row()+y);
            if (i < 0 || i < golden && i != local || owners[i] >= 0 && owners[i] != local) return false;
        }
        return true;
    }
    public boolean mayPlace(int index, ItemStack stack) {
        return fits(index-first, placementSize(index, stack));
    }
    public Footprint placementSize(int index, ItemStack stack) {
        refresh();
        return index-first < golden ? Footprint.SINGLE : sizeOf(stack);
    }
    public boolean containsOffset(int index, int dx, int dy) {
        var cell = shape.cells().get(index-first);
        return shape.contains(cell.column()+dx, cell.row()+dy);
    }
    public boolean covered(int index) {
        refresh();
        int local = index-first;
        return owners[local] >= 0 && owners[local] != local;
    }
    public int ownerOf(int index) {
        refresh();
        int local = index - first;
        if (local < 0 || local >= owners.length) return index;
        return owners[local] >= 0 ? first + owners[local] : index;
    }
    /** Returns the ordered inventory indices (subset of 0..8) that are active visible hotbar slots (excluding covered shadow cells). */
    public static int[] activeHotbarSlots(Inventory inventory) {
        GearGrid belt = playerGrid(inventory, 0);
        if (belt == null) return new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8};
        belt.refresh();
        int count = 0;
        for (int i = 0; i < 9; i++) {
            if (!belt.covered(i)) count++;
        }
        if (count == 0) return new int[]{0};
        int[] result = new int[count];
        int p = 0;
        for (int i = 0; i < 9; i++) {
            if (!belt.covered(i)) result[p++] = i;
        }
        return result;
    }
    /** Ensures inventory.selected never remains on a covered shadow cell; snaps to its owning anchor slot. */
    public static int sanitizeSelected(Inventory inventory) {
        GearGrid belt = playerGrid(inventory, 0);
        int sel = inventory.selected;
        if (belt == null || sel < 0 || sel >= 9) return sel;
        if (belt.covered(sel)) {
            int owner = belt.ownerOf(sel);
            if (owner >= 0 && owner < 9 && !belt.covered(owner)) {
                inventory.selected = owner;
                return owner;
            }
            int[] active = activeHotbarSlots(inventory);
            inventory.selected = active[0];
            return active[0];
        }
        return sel;
    }
    /** Maps inventory.selected into its visual index 0..slots.length-1 within the dynamic hotbar. */
    public static int visualHotbarIndex(Inventory inventory, int[] slots) {
        int sel = sanitizeSelected(inventory);
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == sel) return i;
        }
        return 0;
    }
    public Footprint visibleSize(int index) { refresh(); return visible[index-first]; }
    public static boolean allows(Inventory inventory, int index, ItemStack incoming) {
        if (index >= 15 && index < 36) return incoming.isEmpty();
        var grid = playerGrid(inventory, index);
        if (grid == null) return true;
        // Emptying a hand/slot is always legal, including gear inherited from older saves.
        return incoming.isEmpty() || grid.mayPlace(index, incoming);
    }
    public static boolean canUseMainHand(Inventory inventory, ItemStack stack) {
        return allows(inventory, inventory.selected, stack);
    }
    private static int freeHotbarOrPocket(Inventory inventory, ItemStack incoming) {
        for (int i=0; i<15; i++) {
            if (inventory.getItem(i).isEmpty() && playerGrid(inventory,i).mayPlace(i, incoming)) return i;
        }
        return -1;
    }
    public static int freeSlot(Inventory inventory, ItemStack incoming) {
        int slot = freeHotbarOrPocket(inventory, incoming);
        if (slot >= 0) return slot;
        if (dev.momo.fieldkit.ItemProfile.large(incoming) && inventory.getItem(40).isEmpty()) return 40;
        return -1;
    }
    public static int pickupHotbarOrPocket(Inventory inventory, ItemStack incoming) {
        int initial = freeHotbarOrPocket(inventory, incoming);
        if (initial >= 0 || sizeOf(incoming).rows() == sizeOf(incoming).columns()) return initial;
        var turned = incoming.copy();
        GearItem.turn(turned);
        for (int i=0; i<15; i++) if (inventory.getItem(i).isEmpty() && playerGrid(inventory,i).mayPlace(i,turned)) {
            GearItem.turn(incoming);
            return i;
        }
        return -1;
    }
    public static int pickupSlot(Inventory inventory, ItemStack incoming) {
        int slot = pickupHotbarOrPocket(inventory, incoming);
        if (slot >= 0) return slot;
        return dev.momo.fieldkit.ItemProfile.large(incoming) && inventory.getItem(40).isEmpty() ? 40 : -1;
    }
    public static boolean storeInEquipped(Inventory inventory, ItemStack incoming) {
        if (incoming.isEmpty() || inventory.player == null || !incoming.canFitInsideContainerItems()) return false;
        boolean absorbed = false;
        ItemStack chest = inventory.player.getItemBySlot(EquipmentSlot.CHEST);
        ItemStackHandler equipment = inventory.player.getData(FieldKit.EQUIPMENT);
        if (TacticalArmor.hasStorage(chest)) {
            if (storeInHolder(chest, incoming)) {
                inventory.setChanged();
                absorbed = true;
            }
        } else {
            absorbed |= storeInEquipmentSlot(equipment, 0, incoming);
        }
        if (!incoming.isEmpty()) absorbed |= storeInEquipmentSlot(equipment, 1, incoming);
        return absorbed;
    }
    private static boolean storeInEquipmentSlot(ItemStackHandler equipment, int slotIndex, ItemStack incoming) {
        ItemStack holder = equipment.getStackInSlot(slotIndex);
        if (holder.isEmpty() || !storeInHolder(holder, incoming)) return false;
        equipment.setStackInSlot(slotIndex, holder);
        return true;
    }
    private static boolean storeInHolder(ItemStack holder, ItemStack incoming) {
        if (incoming.isEmpty() || !(holder.getItem() instanceof GearStorage storage) || storage.capacity() <= 0) return false;
        GearContents contents = new GearContents(() -> holder, storage);
        List<GearGrid> grids = compartments(contents, storage.compartments(), 0);
        boolean changed = false;
        if (incoming.isStackable()) {
            for (int s = 0; s < storage.capacity() && !incoming.isEmpty(); s++) {
                ItemStack existing = contents.getItem(s);
                if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, incoming)) continue;
                int max = Math.min(contents.getMaxStackSize(), existing.getMaxStackSize());
                int take = Math.min(max - existing.getCount(), incoming.getCount());
                if (take <= 0) continue;
                existing.grow(take);
                incoming.shrink(take);
                contents.setItem(s, existing);
                changed = true;
            }
        }
        if (!incoming.isEmpty()) {
            Footprint size = sizeOf(incoming);
            for (int s = 0; s < storage.capacity() && !incoming.isEmpty(); s++) {
                if (!contents.getItem(s).isEmpty()) continue;
                GearGrid grid = at(grids, s);
                if (grid == null) continue;
                boolean fits = grid.mayPlace(s, incoming);
                if (!fits && size.columns() != size.rows()) {
                    ItemStack turned = incoming.copy();
                    GearItem.turn(turned);
                    if (grid.mayPlace(s, turned)) {
                        GearItem.turn(incoming);
                        size = sizeOf(incoming);
                        fits = true;
                    }
                }
                if (!fits) continue;
                int placeCount = Math.min(incoming.getCount(), Math.min(contents.getMaxStackSize(), incoming.getMaxStackSize()));
                if (placeCount <= 0) continue;
                contents.setItem(s, incoming.copyWithCount(placeCount));
                incoming.shrink(placeCount);
                changed = true;
            }
        }
        return changed;
    }
}
