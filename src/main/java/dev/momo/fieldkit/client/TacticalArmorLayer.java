package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.TacticalArmor;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

final class TacticalArmorLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    TacticalArmorLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) { super(renderer); }

    @Override public void render(PoseStack poses, MultiBufferSource buffers, int light, AbstractClientPlayer player,
            float swing, float amount, float tick, float age, float yaw, float pitch) {
        if (player.isInvisible() || player.isSpectator()) return;
        var model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0);
        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet.getItem() instanceof TacticalArmor) {
            String key = EquipmentModels.key(helmet);
            var headset = ArmorRefit.part(helmet, ArmorRefit.Slot.HEADSET);
            var defaultHeadset = EquipmentModels.get(key).getNode("default_headset");
            if (defaultHeadset != null) defaultHeadset.visible = false;
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorHead", model.head, poses, buffers, light, overlay);
            if (headset.getItem() instanceof dev.momo.fieldkit.armor.HeadsetItem attached) {
                renderHeadsetOnHead(attached, false, EquipmentModels.key(headset), model, poses, buffers, light, overlay);
            }
        } else if (helmet.getItem() instanceof dev.momo.fieldkit.armor.HeadsetItem bareHeadset) {
            // Bare-head wearing mode: show headband_bare and hide rail_mounts!
            renderHeadsetOnHead(bareHeadset, true, EquipmentModels.key(helmet), model, poses, buffers, light, overlay);
        }
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof TacticalArmor) {
            String key = EquipmentModels.key(chest);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorBody", model.body, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorRightArm", model.rightArm, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorLeftArm", model.leftArm, poses, buffers, light, overlay);
        }
        var legs = player.getItemBySlot(EquipmentSlot.LEGS);
        if (legs.getItem() instanceof TacticalArmor) {
            String key = EquipmentModels.key(legs);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorRightLeg", model.rightLeg, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorLeftLeg", model.leftLeg, poses, buffers, light, overlay);
        }
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (feet.getItem() instanceof TacticalArmor) {
            String key = EquipmentModels.key(feet);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorRightBoot", model.rightLeg, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, "as_snow_armor", "armorLeftBoot", model.leftLeg, poses, buffers, light, overlay);
        }
    }

    private static void renderHeadsetOnHead(dev.momo.fieldkit.armor.HeadsetItem headset, boolean bare, String skin,
            PlayerModel<AbstractClientPlayer> model, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var mesh = EquipmentModels.get(headset.modelId());
        var band = mesh.getNode("headband_bare");
        var rails = mesh.getNode("rail_mounts");
        boolean oldBand = band != null && band.visible;
        boolean oldRails = rails != null && rails.visible;
        if (band != null) band.visible = bare;
        if (rails != null) rails.visible = !bare;
        EquipmentModels.bodyPart(headset.modelId(), skin, "armorHead", model.head, poses, buffers, light, overlay);
        if (band != null) band.visible = oldBand;
        if (rails != null) rails.visible = oldRails;
    }
}
