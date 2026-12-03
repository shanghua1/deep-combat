package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** A resolution-independent arc with a native-size GUI atlas sprite in the center. */
public final class StatusRing {
    public record Icon(ResourceLocation base, ResourceLocation overlay, int width, int height) {
        private void draw(GuiGraphics graphics, int x, int y, int size) {
            int left = x + (size-width)/2, top = y + (size-height)/2;
            graphics.blitSprite(base, left, top, width, height);
            if (overlay != null) graphics.blitSprite(overlay, left, top, width, height);
        }
    }
    private static final int GREEN=0xff6cad63, AMBER=0xffe3b152, RED=0xffdc6452;
    private final double warningAt, criticalAt;
    private final StatusGauge progress = new StatusGauge();
    public StatusRing(double warningAt, double criticalAt) {
        this.warningAt = warningAt;
        this.criticalAt = criticalAt;
    }
    public int colorAt(double ratio) {
        if (ratio <= criticalAt + .000001) return RED;
        return ratio <= warningAt + .000001 ? AMBER : GREEN;
    }
    public void draw(GuiGraphics g, int x, int y, int size, double fraction, long now, Icon icon) {
        double shown = progress.sample(fraction, now, FieldClient.SMOOTH_BARS.get());
        float radius=size*.5f, cx=x+radius, cy=y+radius;
        float feather=(float)(.8/Minecraft.getInstance().getWindow().getGuiScale());
        var vertices = g.bufferSource().getBuffer(RenderType.gui());
        var matrix = g.pose().last().pose();
        // At full value the ends meet at noon. A loss opens a clockwise gap on the right.
        arc(vertices,matrix,cx,cy,radius,feather,1-shown,1,colorAt(fraction));
        g.flush();
        icon.draw(g,x,y,size);
    }
    private static void arc(VertexConsumer v, Matrix4f matrix, float cx, float cy, float radius, float feather,
                            double start, double end, int color) {
        if (end <= start) return;
        int steps = Math.max(1, (int)Math.ceil((end-start)*96));
        int transparent = color & 0x00ffffff;
        float inner = radius*.724f;
        float a = (float)(start * 2*Math.PI);
        float ax = Mth.sin(a), ay = -Mth.cos(a);
        for (int i=1; i<=steps; i++) {
            float b = (float)((start+(end-start)*i/steps)*2*Math.PI);
            float bx=Mth.sin(b), by=-Mth.cos(b);
            band(v,matrix,cx,cy,ax,ay,bx,by,radius,transparent,radius-feather,color);
            band(v,matrix,cx,cy,ax,ay,bx,by,radius-feather,color,inner+feather,color);
            band(v,matrix,cx,cy,ax,ay,bx,by,inner+feather,color,inner,transparent);
            ax=bx; ay=by;
        }
    }
    private static void band(VertexConsumer v, Matrix4f matrix, float cx, float cy, float ax, float ay,
                             float bx, float by, float outer, int outside, float inner, int inside) {
        v.addVertex(matrix,cx+ax*outer,cy+ay*outer,0).setColor(outside);
        v.addVertex(matrix,cx+ax*inner,cy+ay*inner,0).setColor(inside);
        v.addVertex(matrix,cx+bx*inner,cy+by*inner,0).setColor(inside);
        v.addVertex(matrix,cx+bx*outer,cy+by*outer,0).setColor(outside);
    }
}
