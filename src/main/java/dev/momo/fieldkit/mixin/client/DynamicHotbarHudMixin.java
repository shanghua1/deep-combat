package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.momo.fieldkit.menu.GearGrid;
import javax.annotation.Nullable;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dynamically sizes the HUD hotbar to match the exact number of active (non-covered) hotbar slots (1..9),
 * cleanly collapsing shadow cells occupied by multi-cell items while keeping vanilla sprite fidelity & resource pack support.
 */
@Mixin(Gui.class)
public abstract class DynamicHotbarHudMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private static ResourceLocation HOTBAR_SPRITE;
    @Shadow @Final private static ResourceLocation HOTBAR_SELECTION_SPRITE;
    @Shadow @Final private static ResourceLocation HOTBAR_OFFHAND_LEFT_SPRITE;
    @Shadow @Final private static ResourceLocation HOTBAR_OFFHAND_RIGHT_SPRITE;
    @Shadow @Final private static ResourceLocation HOTBAR_ATTACK_INDICATOR_BACKGROUND_SPRITE;
    @Shadow @Final private static ResourceLocation HOTBAR_ATTACK_INDICATOR_PROGRESS_SPRITE;

    @Shadow @Nullable protected abstract Player getCameraPlayer();
    @Shadow protected abstract void renderSlot(GuiGraphics g, int x, int y, DeltaTracker delta, Player player, ItemStack stack, int seed);

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void fieldkit$renderDynamicHotbar(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        Player player = this.getCameraPlayer();
        if (player == null) return;

        int[] slots = GearGrid.activeHotbarSlots(player.getInventory());
        int count = slots.length;
        int visualSelected = GearGrid.visualHotbarIndex(player.getInventory(), slots);

        ItemStack offhand = player.getOffhandItem();
        HumanoidArm offArm = player.getMainArm().getOpposite();

        int centerX = g.guiWidth() / 2;
        int barWidth = count * 20 + 2;
        int left = centerX - barWidth / 2;
        int right = left + barWidth;
        int top = g.guiHeight() - 22;

        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, -90.0F);

        if (count == 9) {
            g.blitSprite(HOTBAR_SPRITE, left, top, 182, 22);
        } else {
            // Pixel-exact slice of vanilla 182x22 hotbar sprite: left cap + N slots + 1px right border
            g.blitSprite(HOTBAR_SPRITE, 182, 22, 0, 0, left, top, count * 20 + 1, 22);
            g.blitSprite(HOTBAR_SPRITE, 182, 22, 181, 0, left + count * 20 + 1, top, 1, 22);
        }

        g.blitSprite(HOTBAR_SELECTION_SPRITE, left - 1 + visualSelected * 20, top - 1, 24, 23);

        if (!offhand.isEmpty()) {
            if (offArm == HumanoidArm.LEFT) {
                g.blitSprite(HOTBAR_OFFHAND_LEFT_SPRITE, left - 29, g.guiHeight() - 23, 29, 24);
            } else {
                g.blitSprite(HOTBAR_OFFHAND_RIGHT_SPRITE, right, g.guiHeight() - 23, 29, 24);
            }
        }

        g.pose().popPose();
        RenderSystem.disableBlend();

        int seed = 1;
        int itemY = g.guiHeight() - 16 - 3;
        for (int v = 0; v < count; v++) {
            int itemX = left + 1 + v * 20 + 2;
            this.renderSlot(g, itemX, itemY, delta, player, player.getInventory().items.get(slots[v]), seed++);
        }

        if (!offhand.isEmpty()) {
            if (offArm == HumanoidArm.LEFT) {
                this.renderSlot(g, left - 26, itemY, delta, player, offhand, seed++);
            } else {
                this.renderSlot(g, right + 10, itemY, delta, player, offhand, seed++);
            }
        }

        if (this.minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            RenderSystem.enableBlend();
            float scale = this.minecraft.player.getAttackStrengthScale(0.0F);
            if (scale < 1.0F) {
                int indY = g.guiHeight() - 20;
                int indX = offArm == HumanoidArm.RIGHT ? left - 22 : right + 6;
                int progress = (int) (scale * 19.0F);
                g.blitSprite(HOTBAR_ATTACK_INDICATOR_BACKGROUND_SPRITE, indX, indY, 18, 18);
                g.blitSprite(HOTBAR_ATTACK_INDICATOR_PROGRESS_SPRITE, 18, 18, 0, 18 - progress, indX, indY + 18 - progress, 18, progress);
            }
            RenderSystem.disableBlend();
        }

        ci.cancel();
    }
}
