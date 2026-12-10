package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.resource.pojo.model.BedrockModelPOJO;
import com.tacz.guns.client.resource.pojo.model.BedrockVersion;
import dev.momo.fieldkit.FieldKit;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class EquipmentModels {
    static final String BENCH = "deep_combat_workbench";
    private static final Map<String, BedrockModel> CACHE = new HashMap<>();
    private static ResourceManager source;

    static BedrockModel get(String key) {
        var manager = Minecraft.getInstance().getResourceManager();
        if (source != manager) { CACHE.clear(); source = manager; }
        return CACHE.computeIfAbsent(key, name -> {
            try (var reader = manager.openAsReader(FieldKit.id(name.startsWith("medical/")
                    ? "geo_models/" + name + ".json" : "models/equipment/" + name + ".geo.json"))) {
                var data = ClientAssetsManager.GSON.fromJson(reader, BedrockModelPOJO.class);
                return new BedrockModel(data, BedrockVersion.NEW);
            } catch (IOException | RuntimeException failure) {
                com.mojang.logging.LogUtils.getLogger().error("Could not load equipment model {}", name, failure);
                return BedrockModel.dummyModel;
            }
        });
    }

    static String key(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(); }
    static RenderType layer(String texture) {
        return layer(texture, false);
    }
    static RenderType layer(String texture, boolean translucent) {
        var loc = FieldKit.id("textures/equipment/" + texture + ".png");
        return translucent ? RenderType.entityTranslucent(loc) : RenderType.entityCutoutNoCull(loc);
    }
    static void bodyPart(String model, String texture, String bone, net.minecraft.client.model.geom.ModelPart parent,
            PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        bodyPart(model, texture, false, bone, parent, poses, buffers, light, overlay);
    }
    static void bodyPart(String model, String texture, boolean translucent, String bone, net.minecraft.client.model.geom.ModelPart parent,
            PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var part = get(model).getNode(bone);
        if (part == null) return;
        poses.pushPose();
        parent.translateAndRotate(poses);
        // Bedrock roots use a shared 24-pixel player origin. Vanilla already positioned this joint.
        poses.translate(-part.x / 16f, -part.y / 16f, -part.z / 16f);
        part.render(poses, ItemDisplayContext.NONE, buffers.getBuffer(layer(texture, translucent)), light, overlay);
        poses.popPose();
    }

    private EquipmentModels() {}
}
