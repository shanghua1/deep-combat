package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.GearItem.Footprint;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.layout.GridShape;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.layout.SlotGroup;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Only the anchor stores an ItemStack. Other occupied cells are derived from the compartment mask. */
public final class GearGrid {
    public static final int GOLDEN_SLOTS = 2;
    public static final int HOTBAR_SIZE = 10;   // 0..1 golden universal slots, 2..9 aligned 4x2 grid
    public static final int PLAYER_SLOTS = 16;  // 0..9 hotbar, 10..15 pockets

    public interface PlayerGrids { List<GearGrid> fieldkit$grids(); }
    private final Container container;
    private final GridShape shape;
    private final int first;
    private final boolean universal;
    private final Footprint[] shapes, visible;
    private final int[] owners;
    private boolean initialized;

    public GearGrid(Container container, int first, GridShape shape) {
        this(container, first, shape, false);
    }

    public GearGrid(Container container, int first, GridShape shape, boolean universal) {
        this.container = container;
        this.first = first;
        this.shape = shape;
        this.universal = universal;
        int count = shape.cells().size();
        shapes = new Footprint[count];
        visible = new Footprint[count];
        owners = new int[count];
    }

    public static List<GearGrid> compartments(Container container, List<SlotGroup> groups, int first) {
        List<GearGrid> grids = new ArrayList<>();
        for (SlotGroup group : groups) {
            grids.add(new GearGrid(container, first, group.shape(), false));
            first += group.shape().cells().size();
        }
        return grids;
    }

    public static List<GearGrid> playerGrids(Inventory inventory) {
        List<GearGrid> result = new ArrayList<>();
        // 2 independent golden universal weapon/item slots (0 and 1)
        result.add(new GearGrid(inventory, 0, LoadoutLayout.SINGLE, true));
        result.add(new GearGrid(inventory, 1, LoadoutLayout.SINGLE, true));
        // Aligned 4x2 regular hotbar compartment (2..9)
        result.add(new GearGrid(inventory, 2, LoadoutLayout.BELT_GRID, false));
        // 6 pocket cells (10..15)
        result.addAll(compartments(inventory, LoadoutLayout.POCKETS, HOTBAR_SIZE));
        return result;
    }

    public static GearGrid at(List<GearGrid> grids, int index) {
        for (var grid : grids) if (index >= grid.first && index < grid.first + grid.owners.length) return grid;
        return null;
    }

    public static GearGrid playerGrid(Inventory inventory, int index) {
        return index >= 0 && index < PLAYER_SLOTS ? at(((PlayerGrids) inventory).fieldkit$grids(), index) : null;
    }

    private static Footprint sizeOf(ItemStack stack) {
        return dev.momo.fieldkit.ItemProfile.size(stack);
    }

    private void refresh() {
        boolean changed = !initialized;
        for (int i = 0; i < shapes.length; i++) {
            ItemStack stack = container.getItem(first + i);
            Footprint size = stack.isEmpty() ? null : universal ? Footprint.SINGLE : sizeOf(stack);
            if (size != shapes[i]) { shapes[i] = size; changed = true; }
        }
        if (!changed) return;
        initialized = true;
        for (int i = 0; i < owners.length; i++) {
            owners[i] = shapes[i] == null ? -1 : i;
            visible[i] = Footprint.SINGLE;
        }
        for (int i = 0; i < shapes.length; i++) {
            Footprint size = shapes[i];
            if (size == null || size == Footprint.SINGLE || !fits(i, size)) continue;
            var cell = shape.cells().get(i);
            for (int y = 0; y < size.rows(); y++) for (int x = 0; x < size.columns(); x++)
                owners[shape.indexAt(cell.column() + x, cell.row() + y)] = i;
            visible[i] = size;
        }
    }

    private boolean fits(int local, Footprint size) {
        var origin = shape.cells().get(local);
        for (int y = 0; y < size.rows(); y++) for (int x = 0; x < size.columns(); x++) {
            int i = shape.indexAt(origin.column() + x, origin.row() + y);
            if (i < 0 || owners[i] >= 0 && owners[i] != local) return false;
        }
        return true;
    }

    public boolean mayPlace(int index, ItemStack stack) {
        return fits(index - first, placementSize(index, stack));
    }

    public Footprint placementSize(int index, ItemStack stack) {
        refresh();
        return universal ? Footprint.SINGLE : sizeOf(stack);
    }

    public boolean containsOffset(int index, int dx, int dy) {
        var cell = shape.cells().get(index - first);
        return shape.contains(cell.column() + dx, cell.row() + dy);
    }

    public boolean covered(int index) {
        refresh();
        int local = index - first;
        return owners[local] >= 0 && owners[local] != local;
    }

    public int ownerOf(int index) {
        refresh();
        int local = index - first;
        if (local < 0 || local >= owners.length) return index;
        return owners[local] >= 0 ? first + owners[local] : index;
    }

    /** Returns the ordered active visible hotbar indices (subset of 0..9, excluding covered shadow cells). */
    public static int[] activeHotbarSlots(Inventory inventory) {
        int[] buf = new int[HOTBAR_SIZE];
        int count = 0;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            GearGrid grid = playerGrid(inventory, i);
            if (grid == null || !grid.covered(i)) buf[count++] = i;
        }
        if (count == 0) return new int[]{0};
        if (count == HOTBAR_SIZE) return buf;
        int[] trimmed = new int[count];
        System.arraycopy(buf, 0, trimmed, 0, count);
        return trimmed;
    }

    /** Ensures inventory.selected never remains on a covered shadow cell or out of bounds. */
    public static int sanitizeSelected(Inventory inventory) {
        int sel = inventory.selected;
        if (sel < 0 || sel >= HOTBAR_SIZE) {
            inventory.selected = 0;
            return 0;
        }
        GearGrid grid = playerGrid(inventory, sel);
        if (grid != null && grid.covered(sel)) {
            int owner = grid.ownerOf(sel);
            if (owner >= 0 && owner < HOTBAR_SIZE && !grid.covered(owner)) {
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

    public Footprint visibleSize(int index) { refresh(); return visible[index - first]; }

    public static boolean allows(Inventory inventory, int index, ItemStack incoming) {
        if (index == 40) return incoming.isEmpty(); // Offhand slot removed
        if (index >= PLAYER_SLOTS && index < 36) return incoming.isEmpty();
        var grid = playerGrid(inventory, index);
        if (grid == null) return true;
        return incoming.isEmpty() || grid.mayPlace(index, incoming);
    }

    public static boolean canUseMainHand(Inventory inventory, ItemStack stack) {
        return allows(inventory, inventory.selected, stack);
    }

    private static int freeHotbarOrPocket(Inventory inventory, ItemStack incoming) {
        for (int i = 0; i < PLAYER_SLOTS; i++) {
            if (inventory.getItem(i).isEmpty() && playerGrid(inventory, i).mayPlace(i, incoming)) return i;
        }
        return -1;
    }

    public static int freeSlot(Inventory inventory, ItemStack incoming) {
        return freeHotbarOrPocket(inventory, incoming);
    }

    public static int pickupHotbarOrPocket(Inventory inventory, ItemStack incoming) {
        int initial = freeHotbarOrPocket(inventory, incoming);
        if (initial >= 0 || sizeOf(incoming).rows() == sizeOf(incoming).columns()) return initial;
        var turned = incoming.copy();
        GearItem.turn(turned);
        for (int i = 0; i < PLAYER_SLOTS; i++) if (inventory.getItem(i).isEmpty() && playerGrid(inventory, i).mayPlace(i, turned)) {
            GearItem.turn(incoming);
            return i;
        }
        return -1;
    }

    public static int pickupSlot(Inventory inventory, ItemStack incoming) {
        return pickupHotbarOrPocket(inventory, incoming);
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
