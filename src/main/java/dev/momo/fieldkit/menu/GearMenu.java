package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.GearStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public abstract class GearMenu extends AbstractContainerMenu {
    protected final Inventory inventory;
    private final GearWindows windows;
    protected GearMenu(MenuType<?> type, int id, Inventory inventory) {
        super(type, id);
        this.inventory = inventory;
        this.windows = new GearWindows(this, inventory.player);
    }
    public GearWindows windows() { return windows; }
    void addWindowSlot(Slot slot) { addSlot(slot); }
    /** Supplies the same live backing when a mounted compartment is also visible on the character sheet. */
    protected Container mountedContents(Slot origin) { return null; }
    protected Slot mountOf(Container contents) { return null; }
    public boolean canOpen(Slot slot, Player player) {
        return slot != null && slot.isActive() && slot.mayPickup(player) && slot.getItem().getItem() instanceof GearStorage storage && storage.capacity() > 0;
    }
    public static int openButton(Slot slot) { return 1+3*slot.index; }
    public static int closeButton(int window) { return 2+3*window; }
    public static int rotateButton(int index) { return index < 0 ? 0 : 3+3*index; }
    public boolean rotate(Player player, int index) {
        Slot slot = index < 0 ? null : getSlot(index);
        ItemStack stack = slot == null ? getCarried() : slot.getItem();
        if (!(dev.momo.fieldkit.ItemProfile.large(stack)) || slot != null && (!slot.isActive() || !slot.mayPickup(player))) return false;
        var turned = stack.copy();
        GearItem.turn(turned);
        if (slot instanceof GearCell && !slot.mayPlace(turned)) {
            if (player instanceof ServerPlayer) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("screen.fieldkit.no_turn"), true);
            return false;
        }
        GearItem.turn(stack);
        if (slot != null) slot.setChanged();
        return true;
    }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer server) || server.containerMenu != this || !stillValid(player) || button < 0) return false;
        windows.prune();
        if (button == 0) return rotate(server,-1);
        int index = (button-1)/3;
        return switch ((button-1)%3) {
            case 0 -> index < slots.size() && getCarried().isEmpty() && canOpen(getSlot(index),player) && windows.open(getSlot(index));
            case 1 -> windows.close(index);
            default -> index < slots.size() && getCarried().isEmpty() && rotate(server,index);
        };
    }
    @Override public void broadcastChanges() {
        if (inventory.player instanceof ServerPlayer) windows.prune();
        super.broadcastChanges();
    }
    @Override public void clicked(int index, int button, ClickType type, Player player) {
        if (!stillValid(player) || index >= slots.size()) return;
        if (player instanceof ServerPlayer) windows.prune();
        if (index >= 0 && (!getSlot(index).isActive() || windows.bound(getSlot(index)))) return;
        if (type == ClickType.SWAP && (button == 40 || button >= 0 && button < 9)
            && windows.bound(inventory,button)) return;
        super.clicked(index, button, type, player);
    }
    @Override public boolean canDragTo(Slot slot) { return slot.isActive() && !windows.bound(slot) && super.canDragTo(slot); }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return slot.isActive() && !windows.bound(slot); }
    protected int rootSlots() { return windows.rootSlots(); }
    protected ItemStack quickMoveFromWindow(Player player, int index, int playerStart, int playerEnd, int offhand) {
        Slot slot = getSlot(index);
        if (!slot.isActive() || windows.bound(slot) || !slot.mayPickup(player) || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        boolean moved = moveItemStackTo(stack,playerStart,playerEnd,false);
        if (!moved && offhand >= 0 && dev.momo.fieldkit.ItemProfile.large(stack)) moved = moveItemStackTo(stack,offhand,offhand+1,false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player,stack);
        return original;
    }
}
