package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.TacticalArmor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

final class TacticalArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    TacticalArmorLayer(RenderLayerParent<T, M> renderer) { super(renderer); }

    @Override public void render(PoseStack poses, MultiBufferSource buffers, int light, T entity,
            float swing, float amount, float tick, float age, float yaw, float pitch) {
        if (entity.isInvisible() || entity.isSpectator()) return;
        var model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0);
        var helmet = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet.getItem() instanceof TacticalArmor armor) {
            String key = armor.modelKey();
            var headset = ArmorRefit.part(helmet, ArmorRefit.Slot.HEADSET);
            var defaultHeadset = EquipmentModels.get(key).getNode("default_headset");
            if (defaultHeadset != null) defaultHeadset.visible = false;
            EquipmentModels.bodyPart(key, armor.textureKey(), armor.translucent(), "armorHead", model.head, poses, buffers, light, overlay);
            if (headset.getItem() instanceof dev.momo.fieldkit.armor.HeadsetItem attached) {
                renderHeadsetOnHead(attached, false, EquipmentModels.key(headset), model, poses, buffers, light, overlay);
            }
        } else if (helmet.getItem() instanceof dev.momo.fieldkit.armor.HeadsetItem bareHeadset) {
            // Bare-head wearing mode: show headband_bare and hide rail_mounts!
            renderHeadsetOnHead(bareHeadset, true, EquipmentModels.key(helmet), model, poses, buffers, light, overlay);
        }
        var chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof TacticalArmor armor) {
            String key = armor.modelKey();
            String tex = armor.textureKey();
            boolean trans = armor.translucent();
            EquipmentModels.bodyPart(key, tex, trans, "armorBody", model.body, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, tex, trans, "armorRightArm", model.rightArm, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, tex, trans, "armorLeftArm", model.leftArm, poses, buffers, light, overlay);
        }
        var legs = entity.getItemBySlot(EquipmentSlot.LEGS);
        if (legs.getItem() instanceof TacticalArmor armor) {
            String key = armor.modelKey();
            String tex = armor.textureKey();
            boolean trans = armor.translucent();
            EquipmentModels.bodyPart(key, tex, trans, "armorRightLeg", model.rightLeg, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, tex, trans, "armorLeftLeg", model.leftLeg, poses, buffers, light, overlay);
        }
        var feet = entity.getItemBySlot(EquipmentSlot.FEET);
        if (feet.getItem() instanceof TacticalArmor armor) {
            String key = armor.modelKey();
            String tex = armor.textureKey();
            boolean trans = armor.translucent();
            EquipmentModels.bodyPart(key, tex, trans, "armorRightBoot", model.rightLeg, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(key, tex, trans, "armorLeftBoot", model.leftLeg, poses, buffers, light, overlay);
        }
    }

    private static <T extends LivingEntity> void renderHeadsetOnHead(dev.momo.fieldkit.armor.HeadsetItem headset, boolean bare, String skin,
            HumanoidModel<T> model, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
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
