package dev.momo.fieldkit.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.api.item.IGun;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.storage.JunkBox;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** Fits a spinning GROUND model for FieldKit 3D gear and scaled GUI icons for TaCZ/vanilla items. */
public final class GearPreview {
    private record Bounds(float cx,float cy,float cz,float diameter,float height) {}
    private static final Map<BakedModel,Bounds> measured=new WeakHashMap<>();
    private static final float TILT=14, COS=Mth.cos(TILT*Mth.DEG_TO_RAD), SIN=Mth.sin(TILT*Mth.DEG_TO_RAD);
    private static boolean usesSpinningModel(ItemStack stack) {
        var item = stack.getItem();
        return item instanceof GearItem || item instanceof JunkBox.Item || item instanceof TacticalArmor
            || item instanceof HeadsetItem || item instanceof PlateItem || item instanceof WorkbenchBlock.Item;
    }
    private static Bounds measure(BakedModel item) {
        var transform=new PoseStack();
        var ground=item.applyTransform(ItemDisplayContext.GROUND,transform,false);
        transform.translate(-.5,-.5,-.5);
        var lo=new Vector3f(Float.POSITIVE_INFINITY);
        var hi=new Vector3f(Float.NEGATIVE_INFINITY);
        var point=new Vector3f();
        var random=RandomSource.create(42);
        var directions=Direction.values();
        for (int face=0;face<=directions.length;face++) {
            random.setSeed(42);
            for (var quad:ground.getQuads(null,face==directions.length ? null : directions[face],random,ModelData.EMPTY,null)) {
                int[] vertices=quad.getVertices();
                int stride=vertices.length/4;
                for (int vertex=0;vertex<4;vertex++) {
                    int i=vertex*stride;
                    transform.last().pose().transformPosition(Float.intBitsToFloat(vertices[i]),Float.intBitsToFloat(vertices[i+1]),
                        Float.intBitsToFloat(vertices[i+2]),point);
                    lo.min(point); hi.max(point);
                }
            }
        }
        if (!lo.isFinite()) return new Bounds(0,0,0,1,1);
        return new Bounds((lo.x+hi.x)*.5f,(lo.y+hi.y)*.5f,(lo.z+hi.z)*.5f,
            (float)Math.max(.01,Math.hypot(hi.x-lo.x,hi.z-lo.z)),Math.max(.01f,hi.y-lo.y));
    }
    private static Bounds customBounds(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof HeadsetItem) return new Bounds(0f, 0.125f, 0f, 0.34f, 0.34f);
        if (item instanceof TacticalArmor armor) return switch (armor.getType()) {
            case HELMET -> new Bounds(0f, 0.125f, 0f, 0.42f, 0.34f);
            case CHESTPLATE -> new Bounds(0f, 0.125f, 0f, 0.46f, 0.46f);
            case LEGGINGS -> new Bounds(0f, 0.125f, 0f, 0.36f, 0.44f);
            case BOOTS -> new Bounds(0f, 0.125f, 0f, 0.38f, 0.24f);
            default -> null;
        };
        if (item instanceof JunkBox.Item) return new Bounds(0f, 0.125f, 0f, 0.62f, 0.28f);
        if (item instanceof WorkbenchBlock.Item) return new Bounds(0f, 0.125f, 0f, 0.64f, 0.56f);
        return null;
    }
    public static void draw(GuiGraphics g,ItemStack stack,int x,int y,int width,int height) {
        if (stack.isEmpty()) return;
        var mc=Minecraft.getInstance();
        var item=mc.getItemRenderer().getModel(stack,mc.level,mc.player,0);
        if (!usesSpinningModel(stack)) {
            drawGui(g, mc, stack, item, x, y, width, height);
            return;
        }
        Bounds custom = customBounds(stack);
        Bounds b = custom != null ? custom : measured.computeIfAbsent(item,GearPreview::measure);
        boolean turned=GearItem.rotated(stack);
        float scale=Math.min(((turned ? height : width)-6)/b.diameter,
            ((turned ? width : height)-6)/(b.height*COS+b.diameter*SIN));
        double seconds=mc.screen instanceof GearScreen<?> screen ? screen.previewSeconds() : 0;
        var pose=g.pose();
        var min=pose.last().pose().transformPosition(x+1,y+1,0,new Vector3f());
        var max=pose.last().pose().transformPosition(x+width-1,y+height-1,0,new Vector3f());
        g.enableScissor(Mth.floor(min.x),Mth.floor(min.y),Mth.ceil(max.x),Mth.ceil(max.y));
        g.flush(); pose.pushPose();
        pose.translate(x+width*.5f,y+height*.5f+Math.sin(seconds*Math.PI)*1.05,115);
        if (turned) pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.scale(scale,-scale,scale);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.mulPose(Axis.YP.rotationDegrees(158+(float)seconds*30));
        pose.translate(-b.cx,-b.cy,-b.cz);
        RenderSystem.enableDepthTest();
        mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.GROUND,LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,pose,g.bufferSource(),mc.level,0);
        g.flush(); pose.popPose(); g.disableScissor(); RenderSystem.disableDepthTest();
    }
    private static void drawGui(GuiGraphics g, Minecraft mc, ItemStack stack, BakedModel item, int x, int y, int width, int height) {
        boolean turned=GearItem.rotated(stack);
        float localW=turned ? height : width;
        float localH=turned ? width : height;
        float minSide=Math.min(localW,localH);
        float scale=stack.getItem() instanceof IGun && !(stack.getItem() instanceof MedicalItem) && !(stack.getItem() instanceof dev.momo.fieldkit.RationItem)
            && minSide>=32f && Math.max(localW,localH)>=70f
            ? Math.min(localW-6f,minSide*1.2f)
            : Math.max(8f,minSide-(minSide<=20f ? 2f : 4f));
        var pose=g.pose();
        var min=pose.last().pose().transformPosition(x+1,y+1,0,new Vector3f());
        var max=pose.last().pose().transformPosition(x+width-1,y+height-1,0,new Vector3f());
        g.enableScissor(Mth.floor(min.x),Mth.floor(min.y),Mth.ceil(max.x),Mth.ceil(max.y));
        g.flush(); pose.pushPose();
        pose.translate(x+width*.5f,y+height*.5f,115);
        if (turned) pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.scale(scale,-scale,scale);
        boolean flat=!item.usesBlockLight();
        if (flat) Lighting.setupForFlatItems();
        RenderSystem.enableDepthTest();
        mc.getItemRenderer().render(stack,ItemDisplayContext.GUI,false,pose,g.bufferSource(),
            LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,item);
        g.flush();
        if (flat) Lighting.setupFor3DItems();
        pose.popPose(); g.disableScissor(); RenderSystem.disableDepthTest();
    }
    private GearPreview() {}
}
