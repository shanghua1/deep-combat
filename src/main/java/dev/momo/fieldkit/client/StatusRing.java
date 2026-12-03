package dev.momo.fieldkit.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** A beveled ring drawn on the GUI pixel grid with a native-size GUI atlas sprite in the center. */
public final class StatusRing {
    public record Icon(ResourceLocation base, ResourceLocation overlay, int width, int height) {
        private void draw(GuiGraphics graphics, int x, int y, int size) {
            int left = x + (size-width)/2, top = y + (size-height)/2;
            graphics.blitSprite(base, left, top, width, height);
            if (overlay != null) graphics.blitSprite(overlay, left, top, width, height);
        }
    }
    // Outline, shadow, face, lit face and glint. The light falls from the upper left.
    private static final int[] GREEN = {0xff203627, 0xff3e6946, 0xff73aa60, 0xffa6ce7e, 0xffd4e6a1};
    private static final int[] AMBER = {0xff443023, 0xff98632d, 0xffd9a449, 0xffefca71, 0xffffe6ac};
    private static final int[] RED = {0xff48262c, 0xff8b4340, 0xffc96050, 0xffed9273, 0xffffc4a0};
    private record Pixel(int x, int y, double turn, int shade) {}
    private static final Map<Integer, Pixel[]> MASKS = new HashMap<>();
    private final double warningAt, criticalAt;
    private final StatusGauge progress = new StatusGauge();

    public StatusRing(double warningAt, double criticalAt) {
        this.warningAt = warningAt;
        this.criticalAt = criticalAt;
    }

    private int[] palette(double fraction) {
        if (fraction <= criticalAt + .000001) return RED;
        return fraction <= warningAt + .000001 ? AMBER : GREEN;
    }

    public int colorAt(double ratio) { return palette(ratio)[2]; }

    private static Pixel[] makeMask(int size) {
        var pixels = new ArrayList<Pixel>();
        double radius = size / 2d;
        double inner = radius - (size >= 22 ? 4 : 3);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double dx = x + .5 - radius, dy = y + .5 - radius;
                double distance = Math.hypot(dx, dy);
                if (distance >= radius || distance < inner) continue;
                double light = (-dx - dy) / distance;
                int shade = 2;
                if (distance > radius - .85) shade = light > .25 ? 3 : 0;
                else if (distance < inner + .8) shade = light < -.5 ? 3 : 0;
                else if (light < -.45) shade = 1;
                else if (light > .85 && distance > radius - 2) shade = 4;
                // Recess a single face pixel at the four compass marks, keeping the silhouette continuous.
                if (Math.min(Math.abs(dx), Math.abs(dy)) <= .5 && Math.abs(distance - (radius + inner)/2) < .75)
                    shade = 1;
                double turn = Math.atan2(dx, -dy) / (2 * Math.PI);
                pixels.add(new Pixel(x, y, turn < 0 ? turn + 1 : turn, shade));
            }
        }
        return pixels.toArray(Pixel[]::new);
    }

    public void draw(GuiGraphics g, int x, int y, int size, double fraction, long now, Icon icon) {
        double gap = 1 - progress.sample(fraction, now, FieldClient.SMOOTH_BARS.get());
        int[] colors = palette(fraction);
        var vertices = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        var matrix = g.pose().last().pose();
        for (var pixel : MASKS.computeIfAbsent(size, StatusRing::makeMask)) {
            if (pixel.turn < gap) continue;
            int left = x + pixel.x, top = y + pixel.y;
            int color = colors[pixel.shade];
            vertices.addVertex(matrix, left, top, 0).setColor(color);
            vertices.addVertex(matrix, left, top + 1, 0).setColor(color);
            vertices.addVertex(matrix, left + 1, top + 1, 0).setColor(color);
            vertices.addVertex(matrix, left + 1, top, 0).setColor(color);
        }
        g.flush();
        icon.draw(g, x, y, size);
    }
}
