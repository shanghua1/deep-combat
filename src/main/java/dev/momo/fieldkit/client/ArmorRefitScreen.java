package dev.momo.fieldkit.client;

import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.ArmorRefitMenu;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class ArmorRefitScreen extends TacticalRefitScreen implements MenuAccess<ArmorRefitMenu> {
    private final ArmorRefitMenu menu;

    ArmorRefitScreen(ArmorRefitMenu menu, Inventory inventory, Component title) { this.menu = menu; }
    @Override public ArmorRefitMenu getMenu() { return menu; }
    @Override protected ItemStack equipment() { return menu.equipment(); }
    @Override protected int slotCount() { return ArmorRefit.slots(equipment()).size(); }
    private ArmorRefit.Slot slot(int index) { return ArmorRefit.slots(equipment()).get(index); }
    @Override protected Component label(int index) { return Component.translatable("refit.fieldkit." + slot(index).key); }
    @Override protected ItemStack part(int index) { return ArmorRefit.part(equipment(), slot(index)); }
    @Override protected float slotYaw(int index) { return slot(index) == ArmorRefit.Slot.BACK ? -18 : 162; }
    @Override protected boolean accepts(int index, ItemStack stack) { return slot(index).accepts(stack); }
    @Override protected void change(int target, int source) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, target * (menu.candidateCount() + 1) + source + 1);
    }
    @Override public void onClose() { minecraft.player.closeContainer(); }
}
