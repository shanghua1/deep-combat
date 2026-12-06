package dev.momo.fieldkit.ground;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.layout.SlotGroup;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.menu.GearCell;
import dev.momo.fieldkit.menu.GearGrid;
import dev.momo.fieldkit.menu.GearMenu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class GroundGearMenu extends GearMenu {
    public static final int WIDTH=266;
    private final List<SlotGroup> compartments;
    private final int gridWidth, gridHeight;
    private final Container container;
    private final List<SlotGroup> playerGroups=new ArrayList<>();
    private final Map<Long,GearCell> cellsByPosition=new HashMap<>();
    private final Slot rigSlot, packSlot;
    private final SlotGroup rigGroup, packGroup;
    public GroundGearMenu(int id,Inventory inv,GearItem gear) { this(id,inv,gear,new SimpleContainer(gear.capacity())); }
    public GroundGearMenu(int id,Inventory inv,GearItem gear,Container storage) {
        this(gear==FieldKit.RIG.get()?FieldKit.GROUND_RIG.get():gear==FieldKit.BAG.get()?FieldKit.GROUND_PACK.get():FieldKit.GROUND_VARIANT.get(),
                id, inv, storage, gear.compartments(), gear.gridWidth(), gear.gridHeight(), gear.capacity());
    }
    public GroundGearMenu(int id, Inventory inv) {
        this(id, inv, new SimpleContainer(63));
    }
    public GroundGearMenu(int id, Inventory inv, Container storage) {
        this(FieldKit.JUNK_MENU.get(), id, inv, storage, LoadoutLayout.JUNK_BOX, 9*18, 7*18, 63);
    }
    private GroundGearMenu(net.minecraft.world.inventory.MenuType<?> type, int id, Inventory inv, Container storage,
            List<SlotGroup> compartments, int width, int height, int capacity) {
        super(type, id, inv);
        this.compartments = compartments;
        gridWidth = width;
        gridHeight = height;
        container = storage;
        checkContainerSize(storage, capacity);
        int i=0;
        for (SlotGroup format:compartments) {
            SlotGroup group=format.moved(originX(),20);
            GearGrid grid=new GearGrid(storage,i,group.shape());
            for (var cell:group.shape().cells()) addSlot(new GearCell(storage,i++,group,cell,grid));
        }
        int dy = playerY() - LoadoutLayout.HOTBAR_GOLD_0.y();
        SlotGroup gold0 = LoadoutLayout.HOTBAR_GOLD_0.moved(-6, dy);
        SlotGroup gold1 = LoadoutLayout.HOTBAR_GOLD_1.moved(-6, dy);
        SlotGroup beltGrid = LoadoutLayout.HOTBAR_GRID.moved(-10, dy);
        playerGroups.add(LoadoutLayout.HOTBAR_GOLD_FRAME.moved(-6, dy));
        playerGroups.add(beltGrid);
        for (SlotGroup pocket : LoadoutLayout.POCKETS) playerGroups.add(pocket.moved(-59, playerY() - pocket.y()));

        var firstCell = LoadoutLayout.SINGLE.cells().getFirst();
        addSlot(new GearCell(inv, 0, gold0, firstCell, GearGrid.playerGrid(inv, 0)));
        addSlot(new GearCell(inv, 1, gold1, firstCell, GearGrid.playerGrid(inv, 1)));
        int index = 2;
        for (var cell : beltGrid.shape().cells()) {
            addSlot(new GearCell(inv, index, beltGrid, cell, GearGrid.playerGrid(inv, index)));
            index++;
        }
        for (int p = 2; p < playerGroups.size(); p++) {
            SlotGroup pg = playerGroups.get(p);
            for (var cell : pg.shape().cells()) {
                addSlot(new GearCell(inv, index, pg, cell, GearGrid.playerGrid(inv, index)));
                index++;
            }
        }
        var equipment = inv.player.level().isClientSide
            ? new net.neoforged.neoforge.items.ItemStackHandler(2)
            : inv.player.getData(FieldKit.EQUIPMENT);
        rigGroup = LoadoutLayout.group(240, playerY(), LoadoutLayout.SINGLE, dev.momo.fieldkit.layout.SlotFrame.VANILLA);
        packGroup = LoadoutLayout.group(240, playerY() + 18, LoadoutLayout.SINGLE, dev.momo.fieldkit.layout.SlotFrame.VANILLA);
        playerGroups.add(rigGroup);
        playerGroups.add(packGroup);
        var single = LoadoutLayout.SINGLE.cells().getFirst();
        rigSlot = addSlot(new net.neoforged.neoforge.items.SlotItemHandler(equipment, 0, rigGroup.iconX(single), rigGroup.iconY(single)) {
            @Override public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof GearItem g && g.mount() == GearItem.Mount.RIG
                    && !dev.momo.fieldkit.armor.TacticalArmor.hasStorage(inv.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
            }
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        });
        packSlot = addSlot(new net.neoforged.neoforge.items.SlotItemHandler(equipment, 1, packGroup.iconX(single), packGroup.iconY(single)) {
            @Override public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof GearItem g && g.mount() == GearItem.Mount.BACKPACK;
            }
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        });
        for (Slot slot:slots) if (slot instanceof GearCell c) cellsByPosition.put(position(slot.x,slot.y),c);
        storage.startOpen(inv.player);
    }
    private static long position(int x,int y) { return ((long)x<<32) | (y&0xffffffffL); }
    public GearCell cellAt(int x,int y) { return cellsByPosition.get(position(x,y)); }
    public List<SlotGroup> compartments() { return compartments; }
    public boolean views(Container target) { return container == target; }
    public int playerY() { return gridHeight+37; }
    public int originX() { return (WIDTH-gridWidth)/2; }
    public List<SlotGroup> playerGroups() { return playerGroups; }
    public Slot rigSlot() { return rigSlot; }
    public Slot packSlot() { return packSlot; }
    public SlotGroup rigGroup() { return rigGroup; }
    public SlotGroup packGroup() { return packGroup; }
    @Override public void removed(Player player) { super.removed(player); container.stopOpen(player); }
    @Override public boolean stillValid(Player player) { return player.isAlive() && container.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        int limit=container.getContainerSize(), playerEnd=limit+GearGrid.PLAYER_SLOTS, end=rootSlots();
        if (index>=end) {
            Slot slot=getSlot(index);
            if (!slot.isActive() || windows().bound(slot) || !slot.mayPickup(player) || !slot.hasItem()) return ItemStack.EMPTY;
            ItemStack stack=slot.getItem(), original=stack.copy();
            boolean moved=moveItemStackTo(stack,0,limit,false);
            if (!moved) moved=moveItemStackTo(stack,limit,playerEnd,false);
            if (!moved) return ItemStack.EMPTY;
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
            slot.onTake(player,stack); return original;
        }
        Slot slot=getSlot(index);
        if (!slot.isActive() || !slot.hasItem() || !slot.mayPickup(player) || windows().bound(slot)) return ItemStack.EMPTY;
        if (index >= playerEnd) return ItemStack.EMPTY;
        ItemStack stack=slot.getItem(), original=stack.copy();
        boolean moved=index<limit ? moveItemStackTo(stack,limit,playerEnd,false) : moveItemStackTo(stack,0,limit,false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player,stack); return original;
    }
}
