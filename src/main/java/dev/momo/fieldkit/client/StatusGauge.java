package dev.momo.fieldkit.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** One instance per meter. The bonus segment follows the visible fill. Markers stay fixed to the scale. */
public final class StatusGauge {
    enum Tint {
        GREEN(0xffa6ce7e, 0xff73aa60, 0xff3e6946),
        AMBER(0xffefca71, 0xffd9a449, 0xff98632d),
        RED(0xffed9273, 0xffc96050, 0xff8b4340),
        GOLD(0xffffedaa, 0xffffcf66, 0xffac7939),
        BLUE(0xffaccdf2, 0xff799fc8, 0xff466387),
        SKY(0xffb5efff, 0xff62c6f3, 0xff387fa5);

        final int light, face, shadow;
        Tint(int light, int face, int shadow) {
            this.light = light;
            this.face = face;
            this.shadow = shadow;
        }
    }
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
    void draw(GuiGraphics g, int x, int y, int width, double value, double maximum, Tint tint,
              double accent, Tint accentTint, long now, boolean animated) {
        double range = Math.max(.00001, maximum);
        int bonus = (int)Math.round(width * Mth.clamp(accent / range, 0d, 1d));
        int filled = Math.min(width - bonus, (int)Math.round(width * sample(value / range, now, animated)));
        strip(g, x, y, filled, tint);
        strip(g, x + filled, y, bonus, accentTint);
    }

    void drawLoad(GuiGraphics g, int x, int y, int width, double value, double yellow, double red,
                  double limit, long now, boolean animated) {
        double load = sample(value / limit, now, animated) * limit;
        int first = (int)Math.round(width * yellow / limit);
        int second = (int)Math.round(width * red / limit);
        segment(g, x, y, first - 2, load, 0, yellow, Tint.GREEN);
        segment(g, x + first + 2, y, second - first - 4, load, yellow, red, Tint.AMBER);
        segment(g, x + second + 2, y, width - second - 2, load, red, limit, Tint.RED);
        divider(g, x + first, y, Tint.AMBER);
        divider(g, x + second, y, Tint.RED);
    }

    private static void segment(GuiGraphics g, int x, int y, int width, double load,
                                double start, double end, Tint tint) {
        if (end <= start || width <= 0) return;
        int filled = (int)Math.round(width * Mth.clamp((load - start) / (end - start), 0d, 1d));
        strip(g, x, y, filled, tint);
    }

    private static void strip(GuiGraphics g, int x, int y, int width, Tint tint) {
        if (width <= 0) return;
        g.fill(x, y, x + width, y + 1, tint.light);
        g.fill(x, y + 1, x + width, y + 2, tint.face);
        g.fill(x, y + 2, x + width, y + 3, tint.shadow);
    }

    private static void divider(GuiGraphics g, int x, int y, Tint tint) {
        // Two-pixel inset post, with one clear GUI pixel on either side.
        g.fill(x - 1, y - 1, x + 1, y, tint.light);
        g.fill(x - 1, y, x, y + 3, tint.face);
        g.fill(x, y, x + 1, y + 3, tint.shadow);
        g.fill(x - 1, y + 3, x + 1, y + 4, tint.shadow);
    }
}
