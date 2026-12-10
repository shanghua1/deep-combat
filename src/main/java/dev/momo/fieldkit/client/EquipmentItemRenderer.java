package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import dev.momo.fieldkit.storage.JunkBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

final class EquipmentItemRenderer extends BlockEntityWithoutLevelRenderer {
    EquipmentItemRenderer(Minecraft mc) { super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()); }

    static void register(RegisterClientExtensionsEvent event) {
        var extension = new IClientItemExtensions() {
            private EquipmentItemRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new EquipmentItemRenderer(Minecraft.getInstance());
                return renderer;
            }
        };
        for (var item : BuiltInRegistries.ITEM) {
            if (item instanceof HeadsetItem || item instanceof TacticalArmor || item instanceof BlockItem block &&
                    (block.getBlock() instanceof JunkBox || block.getBlock() instanceof WorkbenchBlock))
                event.registerItem(extension, item);
        }
    }

    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        String key = EquipmentModels.key(stack);
        boolean box = stack.getItem() instanceof JunkBox.Item;
        boolean ears = stack.getItem() instanceof HeadsetItem;
        TacticalArmor tacticalArmor = stack.getItem() instanceof TacticalArmor ta ? ta : null;
        String mesh = box ? "junk_box" : ears ? ((HeadsetItem) stack.getItem()).modelId()
            : tacticalArmor != null ? tacticalArmor.modelKey() : key;
        var model = EquipmentModels.get(mesh);
        String texture = tacticalArmor != null ? tacticalArmor.textureKey() : key;
        boolean translucent = tacticalArmor != null && tacticalArmor.translucent();
        // Bedrock authoring coordinates retain the 24 px player origin even for standalone equipment.
        float centerY = tacticalArmor != null ? switch (tacticalArmor.getType()) {
            case HELMET -> 28.6f;
            case CHESTPLATE -> 18f;
            case LEGGINGS -> 8.5f;
            default -> 2.85f;
        } : ears ? 28.6f : switch (mesh) {
            case "junk_box" -> 7.27f;
            case "deep_combat_workbench" -> 15.26f;
            default -> 2.85f;
        };
        float scale = box || mesh.equals(EquipmentModels.BENCH) ? .59f : 1;
        pose.pushPose();
        pose.translate(.5, .5, .5);
        pose.scale(-scale, -scale, scale);
        pose.translate(0, (centerY - 24) / 16f, 0);
        if (box) for (String bone : new String[]{"case_lid", "latch_l", "latch_r"}) {
            var part = model.getNode(bone);
            if (part != null) part.xRot = 0;
        }
        var defaultEars = model.getNode("default_headset");
        if (defaultEars != null) defaultEars.visible = false;
        if (ears) headset(((HeadsetItem) stack.getItem()).modelId(), true, key, pose, buffers, light, overlay, context);
        else {
            var vertices = buffers.getBuffer(EquipmentModels.layer(texture, translucent));
            for (var part : model.getShouldRender()) part.render(pose, context, vertices, light, overlay);
            if (tacticalArmor != null && tacticalArmor.refitSlots().contains(ArmorRefit.Slot.HEADSET)) {
                var attachment = ArmorRefit.part(stack, ArmorRefit.Slot.HEADSET);
                if (attachment.getItem() instanceof HeadsetItem mounted)
                    headset(mounted.modelId(), false, EquipmentModels.key(attachment), pose, buffers, light, overlay, context);
            }
        }
        pose.popPose();
    }

    private static void headset(String modelId, boolean bare, String skin, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay, ItemDisplayContext context) {
        var model = EquipmentModels.get(modelId);
        var band = model.getNode("headband_bare");
        var rails = model.getNode("rail_mounts");
        boolean oldBand = band != null && band.visible, oldRails = rails != null && rails.visible;
        if (band != null) band.visible = bare;
        if (rails != null) rails.visible = !bare;
        var vertices = buffers.getBuffer(EquipmentModels.layer(skin));
        for (var part : model.getShouldRender()) part.render(pose, context, vertices, light, overlay);
        if (band != null) band.visible = oldBand;
        if (rails != null) rails.visible = oldRails;
    }
}
