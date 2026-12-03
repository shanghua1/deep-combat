package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;

final class WorkbenchRenderer implements BlockEntityRenderer<WorkbenchBlock.Entity> {
    @Override public void render(WorkbenchBlock.Entity bench, float tick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        poses.translate(.5, .75, .5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - bench.getBlockState().getValue(WorkbenchBlock.FACING).toYRot()));
        poses.scale(-.5f, -.5f, .5f);
        var model = EquipmentModels.get(EquipmentModels.BENCH);
        var vertices = buffers.getBuffer(EquipmentModels.layer(EquipmentModels.BENCH));
        for (var part : model.getShouldRender()) part.render(poses, ItemDisplayContext.NONE, vertices, light, overlay);
        poses.popPose();
    }
}
