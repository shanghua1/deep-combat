package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.ai.AiFaction;
import dev.momo.fieldkit.ai.TacticalNpcEntity;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Renders sculpted 3D volumetric clothing &amp; gear details on top of each faction's 256x256 HD skin:
 * collars, knitted scarves, folded hoods, knit beanies, forehead dust goggles, ballistic glasses,
 * half-face tactical mesh masks, faction armbands/Velcro patches, GPS wrist watches, battle belts,
 * rear IFAK / dump pouches, drop-leg holsters, and 3D polymer/rubber knee pads.
 *
 * <p>Smart anti-clipping visibility automatically yields head-top gear when a helmet or headset is
 * equipped and yields leg overlays when full 3D tactical leggings are worn.
 */
final class TacticalNpcOutfitLayer extends RenderLayer<TacticalNpcEntity, HumanoidModel<TacticalNpcEntity>> {
    TacticalNpcOutfitLayer(RenderLayerParent<TacticalNpcEntity, HumanoidModel<TacticalNpcEntity>> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, TacticalNpcEntity entity,
                       float swing, float amount, float tick, float age, float yaw, float pitch) {
        if (entity.isInvisible() || entity.isSpectator()) return;
        AiFaction faction = entity.faction();
        String modelKey = modelKeyFor(faction);
        String texKey = textureKeyFor(faction);

        var model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0);

        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        boolean wearingHeadgear = !head.isEmpty()
            && (head.getItem() instanceof TacticalArmor || head.getItem() instanceof HeadsetItem);
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        boolean wearingTacticalVest = chest.getItem() instanceof TacticalArmor;
        ItemStack legs = entity.getItemBySlot(EquipmentSlot.LEGS);
        boolean wearingTacticalLegs = legs.getItem() instanceof TacticalArmor;

        // 1. Head: hair/beanie/forehead goggles auto-hide under helmets or headsets; glasses + half-mesh mask stay ON!
        if (!wearingHeadgear) {
            EquipmentModels.bodyPart(modelKey, texKey, "outfitHeadTop", model.head, poses, buffers, light, overlay);
        }
        EquipmentModels.bodyPart(modelKey, texKey, "outfitHeadFace", model.head, poses, buffers, light, overlay);

        // 2. Torso: collar/scarf/hood and waist battle-belt sit cleanly above/below plate carriers!
        if (!wearingTacticalVest) {
            EquipmentModels.bodyPart(modelKey, texKey, "outfitBodyCollar", model.body, poses, buffers, light, overlay);
        }
        EquipmentModels.bodyPart(modelKey, texKey, "outfitBodyBelt", model.body, poses, buffers, light, overlay);

        // 3. Arms: faction armbands, Crye shoulder Velcro patches, rolled cuffs, elbow pads & GPS wrist watch
        EquipmentModels.bodyPart(modelKey, texKey, "outfitRightArm", model.rightArm, poses, buffers, light, overlay);
        EquipmentModels.bodyPart(modelKey, texKey, "outfitLeftArm", model.leftArm, poses, buffers, light, overlay);

        // 4. Legs: knee pads, drop-leg holster & thigh cargo pockets (yield cleanly to full 3D Crye leggings)
        if (!wearingTacticalLegs) {
            EquipmentModels.bodyPart(modelKey, texKey, "outfitRightLeg", model.rightLeg, poses, buffers, light, overlay);
            EquipmentModels.bodyPart(modelKey, texKey, "outfitLeftLeg", model.leftLeg, poses, buffers, light, overlay);
        }
    }

    private static String modelKeyFor(AiFaction faction) {
        return switch (faction) {
            case REFUGEE -> "npc_refugee_outfit";
            case MILITIA -> "npc_militia_outfit";
            case SAGER_ARMED -> "npc_sager_outfit";
            case FX_SQUAD, AS_DEFENSE, AI_PLAYER, BOSS -> "npc_operator_outfit";
        };
    }

    private static String textureKeyFor(AiFaction faction) {
        return "npc_" + faction.id + "_outfit";
    }
}
