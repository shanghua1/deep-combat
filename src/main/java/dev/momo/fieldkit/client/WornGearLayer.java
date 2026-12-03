package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.FieldKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

public final class WornGearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public WornGearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> owner) { super(owner); }
    @Override public void render(PoseStack poses, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing,
            float amount, float tick, float age, float yaw, float pitch) {
        var state = player.getData(FieldKit.CARRY);
        if (player.isInvisible() || (!state.rig() && !state.pack())) return;
        poses.pushPose();
        getParentModel().body.translateAndRotate(poses);
        var renderer = Minecraft.getInstance().getBlockRenderer();
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0);
        boolean chestArmor = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        if (state.rig() && net.minecraft.core.registries.BuiltInRegistries.ITEM.get(state.rigId()) instanceof dev.momo.fieldkit.GearItem rig) {
            poses.pushPose();
            poses.scale(chestArmor ? 1.11F : 1F, 1F, chestArmor ? 1.25F : 1F);
            float scale=rig.wornModelScale();
            poses.translate(0,.35F*(1-scale),0);
            poses.scale(scale,scale,scale);
            poses.translate(.5, .696, -.5);
            poses.scale(-1, -1, 1);
            renderer.renderSingleBlock(rig.getBlock().defaultBlockState(), poses, buffers, light, overlay);
            poses.popPose();
        }
        if (state.pack() && net.minecraft.core.registries.BuiltInRegistries.ITEM.get(state.packId()) instanceof dev.momo.fieldkit.GearItem pack) {
            poses.pushPose();
            poses.translate(-.5, .735, chestArmor ? .92 : .87);
            poses.scale(1, -1, -1);
            renderer.renderSingleBlock(pack.getBlock().defaultBlockState(), poses, buffers, light, overlay);
            poses.popPose();
        }
        poses.popPose();
    }
}
