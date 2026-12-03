package dev.momo.fieldkit.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.storage.JunkBox;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;

final class JunkBoxRenderer implements BlockEntityRenderer<JunkBox.Entity> {
    private record Frame(float time, float angle, boolean spline) {}
    private record Clip(float duration, Map<String, List<Frame>> tracks) {}
    private final Map<String, Clip> clips = new HashMap<>();
    private ResourceManager source;

    private void load(ResourceManager manager) {
        source = manager;
        clips.clear();
        try (var reader = manager.openAsReader(FieldKit.id("animations/junk_box.json"))) {
            var animations = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
            animations.entrySet().forEach(entry -> {
                JsonObject clip = entry.getValue().getAsJsonObject();
                Map<String, List<Frame>> tracks = new HashMap<>();
                clip.getAsJsonObject("bones").entrySet().forEach(bone -> {
                    var rotation = bone.getValue().getAsJsonObject().getAsJsonObject("rotation");
                    List<Frame> frames = new ArrayList<>();
                    if (rotation.has("vector")) frames.add(frame(0, rotation));
                    else rotation.entrySet().forEach(key -> frames.add(frame(Float.parseFloat(key.getKey()), key.getValue().getAsJsonObject())));
                    frames.sort(Comparator.comparingDouble(Frame::time));
                    tracks.put(bone.getKey(), frames);
                });
                clips.put(entry.getKey(), new Clip(clip.get("animation_length").getAsFloat(), tracks));
            });
        } catch (IOException | RuntimeException error) {
            com.mojang.logging.LogUtils.getLogger().error("Loading junk box animation", error);
        }
    }

    private static Frame frame(float time, JsonObject key) {
        var value = key.has("post") ? key.getAsJsonObject("post") : key;
        return new Frame(time, value.getAsJsonArray("vector").get(0).getAsFloat(),
                key.has("lerp_mode") && key.get("lerp_mode").getAsString().equals("catmullrom"));
    }

    private static float angle(List<Frame> frames, float time) {
        if (time <= frames.getFirst().time()) return frames.getFirst().angle();
        for (int i = 1; i < frames.size(); i++) {
            Frame a = frames.get(i - 1), b = frames.get(i);
            if (time > b.time()) continue;
            float t = (time - a.time()) / (b.time() - a.time());
            if (a.spline() || b.spline()) return Mth.catmullrom(t, frames.get(Math.max(0, i - 2)).angle(),
                    a.angle(), b.angle(), frames.get(Math.min(i + 1, frames.size() - 1)).angle());
            return Mth.lerp(t, a.angle(), b.angle());
        }
        return frames.getLast().angle();
    }

    @Override public AABB getRenderBoundingBox(JunkBox.Entity box) {
        return new AABB(box.getBlockPos()).inflate(1);
    }

    @Override public void render(JunkBox.Entity box, float tick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = box.getBlockState();
        if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT || box.getLevel() == null) return;
        var manager = Minecraft.getInstance().getResourceManager();
        if (manager != source) load(manager);
        var model = EquipmentModels.get("junk_box");
        var clip = clips.get(box.opened ? "open" : "close");
        float seconds = box.transitionTick == Long.MIN_VALUE ? Float.MAX_VALUE
                : (box.getLevel().getGameTime() - box.transitionTick + tick) / 20f;
        if (clip != null && seconds >= clip.duration()) clip = clips.get(box.opened ? "idle_open" : "idle_closed");
        for (String bone : List.of("case_lid", "latch_l", "latch_r")) {
            var part = model.getNode(bone);
            var keys = clip == null ? null : clip.tracks().get(bone);
            if (part != null) part.xRot = keys == null ? 0 : angle(keys, seconds) * Mth.DEG_TO_RAD;
        }
        var side = ChestBlock.getConnectedDirection(state);
        poses.pushPose();
        poses.translate(.5 + .5 * side.getStepX(), 1.5, .5 + .5 * side.getStepZ());
        poses.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(ChestBlock.FACING).toYRot()));
        poses.scale(-1, -1, 1);
        var vertices = buffers.getBuffer(EquipmentModels.layer("junk_box_" + ((JunkBox)state.getBlock()).skin));
        for (var part : model.getShouldRender()) part.render(poses, ItemDisplayContext.NONE, vertices, light, overlay);
        poses.popPose();
    }
}
