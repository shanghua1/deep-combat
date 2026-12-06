package dev.momo.fieldkit.mixin.client;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.InventoryAttachmentSlot;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.sound.SoundManager;
import dev.momo.fieldkit.armor.RefitInventoryPool;
import dev.momo.fieldkit.client.TacticalRefitScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Surfaces compatible TaCZ gun attachments stored inside equipped Chest Rigs and Backpacks
 * directly in TaCZ's [Z] GunRefitScreen sidebar so players never have to move attachments into hotbar/pockets first.
 */
@Mixin(value = GunRefitScreen.class, remap = false)
public abstract class GunRefitBagMixin extends Screen {
    protected GunRefitBagMixin(Component title) { super(title); }

    @Inject(method = "addInventoryAttachmentButtons", at = @At("TAIL"))
    private void fieldkit$addRigAndBackpackAttachments(CallbackInfo ci) {
        if ((Object) this instanceof TacticalRefitScreen) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) return;

        AttachmentType type = RefitTransform.getCurrentTransformType();
        if (type == null || type == AttachmentType.NONE) return;

        var inv = player.getInventory();
        ItemStack gunStack = inv.getSelected();
        IGun iGun = IGun.getIGunOrNull(gunStack);
        if (iGun == null || iGun.hasAttachmentLock(gunStack)) return;

        List<RefitInventoryPool.Entry> bagEntries = RefitInventoryPool.listCandidates(player, stack -> {
            IAttachment att = IAttachment.getIAttachmentOrNull(stack);
            return att != null && att.getType(stack) == type && iGun.allowAttachment(gunStack, stack);
        }, false);
        if (bagEntries.isEmpty()) return;

        // Place bag/rig attachments neatly in a second column just to the left of TaCZ's rightmost inventory column
        int slotSize = GunRefitScreen.SLOT_SIZE;
        int colX = this.width - 12 - slotSize * 2 - 6;
        int startY = 49;
        int maxVisible = Math.min(bagEntries.size(), Math.max(1, (this.height - 75) / slotSize));
        for (int i = 0; i < maxVisible; i++) {
            RefitInventoryPool.Entry entry = bagEntries.get(i);
            int y = startY + i * slotSize;
            this.addRenderableWidget(new InventoryAttachmentSlot(colX, y, entry.stack(), inv, btn -> {
                SoundPlayManager.playerRefitSound(entry.stack(), player, SoundManager.INSTALL_SOUND);
                PacketDistributor.sendToServer(new RefitInventoryPool.RefitGunPacket(
                    entry.token(), inv.selected, type.ordinal()));
            }));
        }
    }
}
