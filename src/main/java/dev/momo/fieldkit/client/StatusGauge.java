package dev.momo.fieldkit.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** One instance per meter. The bonus segment follows the visible fill. Markers stay fixed to the scale. */
public final class StatusGauge {
    public record Marker(double threshold, int color) {}
    private double displayed;
    private long previous = -1;

    public double sample(double target, long nowNanos, boolean animated) {
        target = Mth.clamp(target, 0d, 1d);
        long elapsed = nowNanos - previous;
        if (!animated || previous < 0 || elapsed > 700_000_000L) {
            displayed = target;
        } else {
            double tauMillis = target > displayed ? 105 : 70;
            double progress = -Math.expm1(-Math.max(0L, elapsed) / (1_000_000.0 * tauMillis));
            displayed += (target - displayed) * progress;
            if (Math.abs(target - displayed) < .00025) displayed = target;
        }
        previous = nowNanos;
        return displayed;
    }
    public void draw(GuiGraphics graphics, int x, int y, int width, double value, double maximum, int color,
                     double accent, int accentColor, long now, boolean animated, Marker... markers) {
        double range = Math.max(.00001, maximum);
        float end = (float)(width * Mth.clamp(accent / range, 0d, 1d));
        float filled = Math.min(width-end, (float)(width * sample(value / range, now, animated)));
        rect(graphics, x, y, filled, 2, color);
        rect(graphics, x + filled, y, end, 2, accentColor);
        for (Marker marker : markers) {
            float at = x + (float)(width * Mth.clamp(marker.threshold() / range, 0d, 1d));
            rect(graphics, at - .6f, y - 1.25f, 1.2f, 4.5f, marker.color());
            rect(graphics, at - 1.0f, y - .65f, 2.0f, 3.3f, marker.color());
        }
    }
    private static void rect(GuiGraphics g, float x, float y, float width, float height, int color) {
        if (width <= 0) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(width, height, 1);
        g.fill(0, 0, 1, 1, color);
        g.pose().popPose();
    }
}
