package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.GearItem.Footprint;
import dev.momo.fieldkit.layout.GridShape;
import dev.momo.fieldkit.layout.SlotGroup;
import dev.momo.fieldkit.layout.LoadoutLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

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
        return stack.getItem() instanceof GearItem gear ? gear.footprint(stack) : Footprint.SINGLE;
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
    public Footprint visibleSize(int index) { refresh(); return visible[index-first]; }
    public static boolean allows(Inventory inventory, int index, ItemStack incoming) {
        var grid = playerGrid(inventory, index);
        if (grid == null) return true;
        // Emptying a hand/slot is always legal, including gear inherited from older saves.
        return incoming.isEmpty() || grid.mayPlace(index, incoming);
    }
    public static boolean canUseMainHand(Inventory inventory, ItemStack stack) {
        return allows(inventory, inventory.selected, stack);
    }
    public static int freeSlot(Inventory inventory, ItemStack incoming) {
        for (int i=0; i<15; i++) {
            if (inventory.getItem(i).isEmpty() && playerGrid(inventory,i).mayPlace(i, incoming)) return i;
        }
        if (incoming.getItem() instanceof GearItem && inventory.getItem(40).isEmpty()) return 40;
        for (int i=15; i<inventory.items.size(); i++) if (inventory.getItem(i).isEmpty()) return i;
        return -1;
    }
    public static int pickupSlot(Inventory inventory, ItemStack incoming) {
        int initial=freeSlot(inventory,incoming);
        if (!(incoming.getItem() instanceof GearItem gear) || initial >= 0 && initial < 9 || gear.footprint().rows()==gear.footprint().columns())
            return initial;
        var turned=incoming.copy();
        GearItem.turn(turned);
        for (int i=0;i<9;i++) if (inventory.getItem(i).isEmpty() && playerGrid(inventory,i).mayPlace(i,turned)) {
            GearItem.turn(incoming);
            return i;
        }
        return initial;
    }
}
