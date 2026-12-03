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
    public static final int WIDTH=238;
    private final GearItem gear;
    private final Container container;
    private final List<SlotGroup> playerGroups=new ArrayList<>();
    private final Map<Long,GearCell> cellsByPosition=new HashMap<>();
    public GroundGearMenu(int id,Inventory inv,GearItem gear) { this(id,inv,gear,new SimpleContainer(gear.capacity())); }
    public GroundGearMenu(int id,Inventory inv,GearItem gear,Container storage) {
        super(gear==FieldKit.RIG.get()?FieldKit.GROUND_RIG.get():gear==FieldKit.BAG.get()?FieldKit.GROUND_PACK.get():FieldKit.GROUND_VARIANT.get(),id,inv);
        this.gear=gear; container=storage;
        checkContainerSize(storage,gear.capacity());
        int i=0;
        for (SlotGroup format:gear.compartments()) {
            SlotGroup group=format.moved(originX(),20);
            GearGrid grid=new GearGrid(storage,i,group.shape());
            for (var cell:group.shape().cells()) addSlot(new GearCell(storage,i++,group,cell,grid));
        }
        playerGroups.add(LoadoutLayout.HOTBAR.moved(-2,playerY()-LoadoutLayout.HOTBAR.y()));
        for (SlotGroup pocket:LoadoutLayout.POCKETS) playerGroups.add(pocket.moved(-59,playerY()-pocket.y()));
        int index=0;
        for (var group:playerGroups) for (var cell:group.shape().cells()) {
            addSlot(new GearCell(inv,index,group,cell,GearGrid.playerGrid(inv,index))); index++;
        }
        SlotGroup off=LoadoutLayout.OFFHAND.moved(-2,playerY()-LoadoutLayout.HOTBAR.y());
        playerGroups.add(off);
        var cell=off.shape().cells().getFirst();
        addSlot(new Slot(inv,40,off.iconX(cell),off.iconY(cell)) {
            @Override public void setByPlayer(ItemStack after,ItemStack before) {
                inv.player.onEquipItem(net.minecraft.world.entity.EquipmentSlot.OFFHAND,before,after);
                super.setByPlayer(after,before);
            }
        });
        for (Slot slot:slots) if (slot instanceof GearCell c) cellsByPosition.put(position(slot.x,slot.y),c);
        storage.startOpen(inv.player);
    }
    private static long position(int x,int y) { return ((long)x<<32) | (y&0xffffffffL); }
    public GearCell cellAt(int x,int y) { return cellsByPosition.get(position(x,y)); }
    public GearItem gear() { return gear; }
    public int playerY() { return gear.gridHeight()+37; }
    public int originX() { return (WIDTH-gear.gridWidth())/2; }
    public List<SlotGroup> playerGroups() { return playerGroups; }
    @Override public void removed(Player player) { super.removed(player); container.stopOpen(player); }
    @Override public boolean stillValid(Player player) { return player.isAlive() && container.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        int limit=gear.capacity(), end=rootSlots();
        if (index>=end) return quickMoveFromWindow(player,index,limit,end-1,end-1);
        Slot slot=getSlot(index);
        if (!slot.isActive() || !slot.hasItem() || !slot.mayPickup(player) || windows().bound(slot)) return ItemStack.EMPTY;
        ItemStack stack=slot.getItem(), original=stack.copy();
        boolean moved=index<limit ? moveItemStackTo(stack,limit,end-1,false) : moveItemStackTo(stack,0,limit,false);
        if (!moved && index<limit && stack.getItem() instanceof GearItem) moved=moveItemStackTo(stack,end-1,end,false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player,stack); return original;
    }
}
