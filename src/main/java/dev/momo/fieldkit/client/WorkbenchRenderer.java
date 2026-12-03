package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;

final class WorkbenchRenderer implements BlockEntityRenderer<WorkbenchBlock.Entity> {
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(WorkbenchBlock.Entity bench) {
        return new net.minecraft.world.phys.AABB(bench.getBlockPos()).inflate(1);
    }
    @Override public void render(WorkbenchBlock.Entity bench, float tick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        poses.pushPose();
        var state = bench.getBlockState();
        boolean legacy = state.getValue(WorkbenchBlock.PART) == 0;
        var side = state.getValue(WorkbenchBlock.FACING).getClockWise();
        float scale = legacy ? .5f : 1f;
        poses.translate(.5 + (legacy ? 0 : side.getStepX() * .5), 1.5 * scale, .5 + (legacy ? 0 : side.getStepZ() * .5));
        poses.mulPose(Axis.YP.rotationDegrees(180 - bench.getBlockState().getValue(WorkbenchBlock.FACING).toYRot()));
        poses.scale(-scale, -scale, scale);
        var model = EquipmentModels.get(EquipmentModels.BENCH);
        var vertices = buffers.getBuffer(EquipmentModels.layer(EquipmentModels.BENCH));
        for (var part : model.getShouldRender()) part.render(poses, ItemDisplayContext.NONE, vertices, light, overlay);
        poses.popPose();
    }
}
