package dev.momo.fieldkit;

import dev.momo.fieldkit.layout.SlotGroup;
import java.util.List;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import dev.momo.fieldkit.menu.FieldMenu;
import dev.momo.fieldkit.menu.GearMenu;

public interface GearStorage {
    List<SlotGroup> compartments();
    int gridWidth();
    int gridHeight();
    int capacity();
    static InteractionResultHolder<ItemStack> openHeld(
            Level level, Player player, InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (player.isSpectator() || player.containerMenu!=player.inventoryMenu)
            return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server && FieldKit.openFieldMenu(server)
                && server.containerMenu instanceof FieldMenu menu) {
            int index=hand==InteractionHand.OFF_HAND?40:player.getInventory().selected;
            var slot=menu.slots.stream().filter(s->s.container==player.getInventory() && s.getContainerSlot()==index).findFirst();
            slot.ifPresent(s->menu.clickMenuButton(server,GearMenu.openButton(s)));
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
