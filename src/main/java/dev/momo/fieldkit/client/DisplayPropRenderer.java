package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.RationItem;
import dev.momo.fieldkit.SupplyItem;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.ground.DisplayPropBlockEntity;
import dev.momo.fieldkit.ground.DisplayPropBlockEntity.Entry;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.medical.Medicine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Renders every placed Deep Combat display prop (meds, cans, stacked plates, armor, helmets+headsets,
 * headsets, supply packs) with mathematically exact floor contact and authentic Tarkov hideout poses.
 */
final class DisplayPropRenderer implements BlockEntityRenderer<DisplayPropBlockEntity> {
    @Override
    public AABB getRenderBoundingBox(DisplayPropBlockEntity entity) {
        return new AABB(entity.getBlockPos()).inflate(0.5);
    }

    @Override
    public void render(
        DisplayPropBlockEntity be, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        for (Entry entry : be.entries()) {
            ItemStack stack = entry.stack();
            if (stack.isEmpty()) continue;
            poses.pushPose();
            poses.translate(0.5 + entry.offsetX(), 0.0, 0.5 + entry.offsetZ());
            renderEntry(entry, stack, poses, buffers, light, overlay);
            poses.popPose();
        }
    }

    private static void renderEntry(
        Entry entry, ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        Item item = stack.getItem();
        if (item instanceof PlateItem) {
            renderStackedPlate(entry, stack, poses, buffers, light, overlay);
            return;
        }
        if (item instanceof RationItem) {
            // Cans ALWAYS stand neatly upright ("老老实实正着"); 4th can crowns the 3-can pyramid!
            float scale = 0.88f;
            float baseY = entry.stackLayer() * (3.80f * scale / 16f);
            renderBedrock(
                "canned_beef",
                EquipmentModels.layer("canned_beef"),
                1.91f, 1.91f, 2.66f, scale, baseY,
                entry.yaw(), DisplayPropBlockEntity.POSE_UPRIGHT, 0f,
                poses, buffers, light, overlay
            );
            return;
        }
        if (item instanceof MedicalItem med) {
            renderMedical(entry, med, poses, buffers, light, overlay);
            return;
        }
        if (item instanceof TacticalArmor) {
            renderArmor(entry, stack, poses, buffers, light, overlay);
            return;
        }
        if (item instanceof HeadsetItem) {
            renderHeadsetProp(entry, stack, poses, buffers, light, overlay);
            return;
        }
        if (item instanceof SupplyItem) {
            renderSupplyPack(entry, stack, poses, buffers, light, overlay);
            return;
        }
        if (item instanceof dev.momo.fieldkit.dogtag.DogTagItem) {
            renderDogTag(entry, stack, poses, buffers, light, overlay);
        }
    }

    private static void renderStackedPlate(
        Entry entry, ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        // SAPI plate block model spans Y:[0.45..11.12] (center ~5.78), Z:[7.05..8.52] (thickness 1.47px = 0.092 blocks)
        float scale = 0.92f;
        float layerY = 0.048f + entry.stackLayer() * 0.092f * scale;
        poses.translate(0.0, layerY, 0.0);
        poses.mulPose(Axis.YP.rotationDegrees(180f - entry.yaw()));
        poses.mulPose(Axis.XP.rotationDegrees(90f));
        // Re-center vertically since plate's baked model is bottom-aligned around Y=5.8 rather than 8.0
        poses.translate(0.0, 0.12f * scale, 0.0);
        poses.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            stack, ItemDisplayContext.NONE, light, overlay, poses, buffers, null, 0
        );
    }

    private static void renderSupplyPack(
        Entry entry, ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        float scale = 0.62f;
        float layerY = 0.025f + entry.stackLayer() * 0.048f;
        poses.translate(0.0, layerY, 0.0);
        poses.mulPose(Axis.YP.rotationDegrees(180f - entry.yaw()));
        poses.mulPose(Axis.XP.rotationDegrees(90f));
        poses.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            stack, ItemDisplayContext.FIXED, light, overlay, poses, buffers, null, 0
        );
    }

    private static void renderDogTag(
        Entry entry, ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        // Ready for future Blockbench 3D dog_tag.geo.json: falls back cleanly to flat-lying metallic item sprite until supplied.
        float scale = 0.42f;
        poses.translate(0.0, 0.016f, 0.0);
        poses.mulPose(Axis.YP.rotationDegrees(180f - entry.yaw()));
        poses.mulPose(Axis.XP.rotationDegrees(90f));
        poses.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            stack, ItemDisplayContext.FIXED, light, overlay, poses, buffers, null, 0
        );
    }

    private static void renderMedical(
        Entry entry, MedicalItem med, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        String id = med.kit ? "ifak_medkit" : med.medicine.id;
        String modelKey = "medical/" + id + "_exterior";
        RenderType layer = RenderType.entityCutoutNoCull(FieldKit.id("textures/medical/" + id + ".png"));

        if (med.kit) {
            renderBedrock(
                modelKey, layer,
                4.27f, 4.27f, 2.95f, 0.72f, 0f,
                entry.yaw(), entry.pose(), 90f,
                poses, buffers, light, overlay
            );
            return;
        }
        if (med.medicine == Medicine.BANDAGE) {
            // Bandage roll: minY=1.35, maxY=5.85 (midY=3.60, halfH=2.25, radius=1.84)
            // Pose 0 = upright (hollow core up), Pose 1 = lying flat (90°), Pose 2 = tilted/angled (62°)
            renderBedrock(
                modelKey, layer,
                3.60f, 2.25f, 1.84f, 0.90f, 0f,
                entry.yaw(), entry.pose(), 62f,
                poses, buffers, light, overlay
            );
            return;
        }
        if (med.medicine == Medicine.PAINKILLERS) {
            // Painkillers: minY=0.25, maxY=6.95 (midY=3.60, halfH=3.35, halfDepth=0.62)
            renderBedrock(
                modelKey, layer,
                3.60f, 3.35f, 0.62f, 0.80f, 0f,
                entry.yaw(), entry.pose(), 78f,
                poses, buffers, light, overlay
            );
            return;
        }
        // Injectors (adrenaline / morphine / artificial blood): minY=0.05, maxY=6.86 (midY=3.455, halfH=3.405, halfR=1.00)
        renderBedrock(
            modelKey, layer,
            3.455f, 3.405f, 1.00f, 0.85f, 0f,
            entry.yaw(), entry.pose(), 76f,
            poses, buffers, light, overlay
        );
    }

    private static void renderArmor(
        Entry entry, ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        TacticalArmor armor = (TacticalArmor) stack.getItem();
        String key = armor.modelKey();
        RenderType layer = EquipmentModels.layer(armor.textureKey(), armor.translucent());
        switch (armor.getType()) {
            case HELMET -> {
                float scale = 0.88f;
                float midY = 28.90f, halfH = 5.04f;
                poses.translate(0.0, halfH * scale / 16f, 0.0);
                poses.mulPose(Axis.YP.rotationDegrees(180f - entry.yaw()));
                poses.scale(-scale, -scale, scale);
                poses.translate(0.0, (midY - 24f) / 16f, 0.0);
                var model = EquipmentModels.get(key);
                var defaultEars = model.getNode("default_headset");
                if (defaultEars != null) defaultEars.visible = false;
                var vertices = buffers.getBuffer(layer);
                for (var part : model.getShouldRender()) {
                    part.render(poses, ItemDisplayContext.NONE, vertices, light, overlay);
                }
                // Render attached modular headset mounted on helmet ARC rails (rail_mounts only, no headband!)
                ItemStack attached = ArmorRefit.part(stack, ArmorRefit.Slot.HEADSET);
                if (attached.getItem() instanceof HeadsetItem mounted) {
                    renderHeadsetMesh(mounted.modelId(), false, EquipmentModels.key(attached), poses, buffers, light, overlay);
                }
            }
            case CHESTPLATE -> renderBedrock(
                key, layer, 17.935f, 8.185f, 3.95f, 0.80f, 0f,
                entry.yaw(), DisplayPropBlockEntity.POSE_UPRIGHT, 0f,
                poses, buffers, light, overlay
            );
            case LEGGINGS -> renderBedrock(
                key, layer, 8.485f, 3.835f, 2.90f, 0.85f, 0f,
                entry.yaw(), DisplayPropBlockEntity.POSE_LYING, 90f,
                poses, buffers, light, overlay
            );
            case BOOTS -> renderBedrock(
                key, layer, 2.83f, 2.83f, 3.17f, 0.90f, 0f,
                entry.yaw(), DisplayPropBlockEntity.POSE_UPRIGHT, 0f,
                poses, buffers, light, overlay
            );
            default -> renderBedrock(
                key, layer, 12.0f, 6.0f, 4.0f, 0.80f, 0f,
                entry.yaw(), DisplayPropBlockEntity.POSE_UPRIGHT, 0f,
                poses, buffers, light, overlay
            );
        }
    }

    private static void renderHeadsetProp(
        Entry entry, ItemStack stack, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        float scale = 0.82f;
        float midY = 28.075f;
        float halfH = 5.715f * scale / 16f;
        float halfR = 3.20f * scale / 16f;
        boolean lying = entry.pose() != DisplayPropBlockEntity.POSE_UPRIGHT;
        float lift = lying ? halfR : halfH;
        poses.translate(0.0, lift, 0.0);
        poses.mulPose(Axis.YP.rotationDegrees(180f - entry.yaw()));
        if (lying) {
            poses.mulPose(Axis.XP.rotationDegrees(88f));
        }
        poses.scale(-scale, -scale, scale);
        poses.translate(0.0, (midY - 24f) / 16f, 0.0);
        String modelId = stack.getItem() instanceof HeadsetItem h ? h.modelId() : "tactical_headset";
        renderHeadsetMesh(modelId, true, EquipmentModels.key(stack), poses, buffers, light, overlay);
    }

    private static void renderHeadsetMesh(
        String modelId, boolean bare, String skin, PoseStack poses, MultiBufferSource buffers, int light, int overlay
    ) {
        var model = EquipmentModels.get(modelId);
        var band = model.getNode("headband_bare");
        var rails = model.getNode("rail_mounts");
        boolean oldBand = band != null && band.visible;
        boolean oldRails = rails != null && rails.visible;
        if (band != null) band.visible = bare;
        if (rails != null) rails.visible = !bare;
        var vertices = buffers.getBuffer(EquipmentModels.layer(skin));
        for (var part : model.getShouldRender()) {
            part.render(poses, ItemDisplayContext.NONE, vertices, light, overlay);
        }
        if (band != null) band.visible = oldBand;
        if (rails != null) rails.visible = oldRails;
    }

    private static void renderBedrock(
        String modelKey,
        RenderType layer,
        float midY,
        float halfHpx,
        float halfRpx,
        float scale,
        float baseY,
        float yaw,
        int pose,
        float tiltDeg,
        PoseStack poses,
        MultiBufferSource buffers,
        int light,
        int overlay
    ) {
        float halfH = halfHpx * scale / 16f;
        float halfR = halfRpx * scale / 16f;
        float lift;
        float pitchDeg;
        if (pose == DisplayPropBlockEntity.POSE_LYING) {
            lift = halfR;
            pitchDeg = 90f;
        } else if (pose == DisplayPropBlockEntity.POSE_TILTED) {
            float rad = tiltDeg * Mth.DEG_TO_RAD;
            lift = Math.abs(Mth.cos(rad)) * halfH + Math.abs(Mth.sin(rad)) * halfR;
            pitchDeg = tiltDeg;
        } else {
            lift = halfH;
            pitchDeg = 0f;
        }

        poses.translate(0.0, baseY + lift, 0.0);
        poses.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        if (pitchDeg != 0f) {
            poses.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        }
        poses.scale(-scale, -scale, scale);
        poses.translate(0.0, (midY - 24f) / 16f, 0.0);

        var model = EquipmentModels.get(modelKey);
        var vertices = buffers.getBuffer(layer);
        for (var part : model.getShouldRender()) {
            part.render(poses, ItemDisplayContext.NONE, vertices, light, overlay);
        }
    }
}
