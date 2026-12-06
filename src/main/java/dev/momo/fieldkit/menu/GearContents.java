package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.GearStorage;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** A live view of one item's container component. Child edits are committed through its parent slot. */
public final class GearContents extends SimpleContainer {
    private final Supplier<ItemStack> mounted;
    private final GearStorage expected;
    private final Runnable commitParent;
    private ItemStack owner = ItemStack.EMPTY;
    private ItemContainerContents snapshot = ItemContainerContents.EMPTY;

    public GearContents(Supplier<ItemStack> mounted, GearStorage expected) {
        this(mounted, expected, () -> {});
    }
    public GearContents(Supplier<ItemStack> mounted, GearStorage expected, Runnable commitParent) {
        super(expected.capacity());
        this.mounted = mounted;
        this.expected = expected;
        this.commitParent = commitParent;
    }
    private boolean matches(ItemStack stack) {
        if (stack.getItem() == expected) return true;
        return expected instanceof GearItem reference && stack.getItem() instanceof GearItem gear
            && gear.mount() == reference.mount() && gear.compartments().equals(reference.compartments());
    }
    boolean active() { return matches(mounted.get()); }

    private void refresh() {
        ItemStack stack = mounted.get();
        if (!matches(stack)) stack = ItemStack.EMPTY;
        ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        if (stack == owner && contents == snapshot) return;
        owner = stack;
        snapshot = contents;
        contents.copyInto(getItems());
    }
    @Override public ItemStack getItem(int index) {
        refresh();
        return super.getItem(index);
    }
    @Override public void setItem(int index, ItemStack stack) {
        refresh();
        if (active()) super.setItem(index, stack);
    }
    @Override public ItemStack removeItem(int index, int count) {
        refresh();
        return active() ? super.removeItem(index, count) : ItemStack.EMPTY;
    }
    @Override public boolean isEmpty() { refresh(); return super.isEmpty(); }
    @Override public ItemStack removeItemNoUpdate(int index) {
        refresh();
        ItemStack removed=active() ? super.removeItemNoUpdate(index) : ItemStack.EMPTY;
        if (!removed.isEmpty()) setChanged();
        return removed;
    }
    @Override public void clearContent() { refresh(); if (active()) super.clearContent(); }
    @Override public void setChanged() {
        if (!matches(owner) || mounted.get() != owner) return;
        if (owner.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY) != snapshot) {
            refresh();
            return;
        }
        ItemContainerContents updated = ItemContainerContents.fromItems(getItems());
        if (updated.equals(snapshot)) return;
        if (updated == ItemContainerContents.EMPTY) owner.remove(DataComponents.CONTAINER);
        else owner.set(DataComponents.CONTAINER, updated);
        snapshot = updated;
        commitParent.run();
    }
}
