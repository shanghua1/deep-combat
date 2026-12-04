package dev.momo.fieldkit.client;

import dev.momo.fieldkit.layout.GridShape;
import dev.momo.fieldkit.layout.SlotFrame;
import dev.momo.fieldkit.layout.SlotGroup;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;

/** Derives the outside contour and the interior dividers from neighboring cells. */
public final class GridPainter {
    /** One quality-colored rectangle and one item icon for the complete occupied area. */
    public static void gear(GuiGraphics g, net.minecraft.world.item.ItemStack stack, int x, int y, int width, int height) {
        var quality = dev.momo.fieldkit.ItemProfile.quality(stack);
        if (quality!=null) g.fillGradient(x+1, y+1, x+width-1, y+height-1, quality.top, quality.bottom);
        else g.fill(x+1, y+1, x+width-1, y+height-1, 0xff8b8b8b);
        g.fill(x+1, y+1, x+width-1, y+2, 0x80606055);
        GearPreview.draw(g,stack,x,y,width,height);
        if (!stack.isEmpty()) g.renderItemDecorations(net.minecraft.client.Minecraft.getInstance().font, stack, x+width-17, y+height-17);
    }
    public static void quality(GuiGraphics g, net.minecraft.world.item.ItemStack stack, int x, int y, int size) {
        var quality=dev.momo.fieldkit.ItemProfile.quality(stack);
        if (quality!=null)
            g.fillGradient(x, y, x + size, y + size, quality.top, quality.bottom);
    }
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation PANEL = AbstractContainerScreen.INVENTORY_LOCATION;

    public static void draw(GuiGraphics g, SlotGroup group) {
        GridShape shape = group.shape();
        SlotFrame frame = group.frame();
        int size = group.pitch();
        if (shape.cells().size() == 1 && size == 18 && frame == SlotFrame.VANILLA) {
            GridShape.Cell cell = shape.cells().getFirst();
            g.blitSprite(SLOT, group.left(cell), group.top(cell), size, size);
            return;
        }
        for (GridShape.Cell cell : shape.cells()) {
            int x = group.left(cell), y = group.top(cell);
            g.fill(x, y, x + size, y + size, frame.fill());
        }
        for (GridShape.Span span : shape.spans()) drawSpan(g, group, span);
        if (frame.trimTexture() != null) drawTrim(g, group, frame.trimTexture());
    }

    static void goldSlots(GuiGraphics g, SlotGroup belt, net.minecraft.world.entity.player.Player player) {
        if(player == null) return;
        int count = dev.momo.fieldkit.skill.Training.goldenSlots(player);
        for (int i = 0; i < count; i++) {
            var cell = belt.shape().cells().get(i);
            draw(g, new SlotGroup(belt.left(cell), belt.top(cell), belt.pitch(),
                dev.momo.fieldkit.layout.LoadoutLayout.SINGLE, SlotFrame.OFFHAND));
        }
    }
    static void highlight(GuiGraphics g, dev.momo.fieldkit.menu.GearCell cell, net.minecraft.world.item.ItemStack carried,
                          int x, int y, int pitch) {
        var size = cell.highlightSize(carried);
        boolean fits = carried.isEmpty() || cell.mayPlace(carried);
        int color = fits ? 0x52ffffff : 0x70e66457;
        boolean fullRect = true;
        for (int row=0; row<size.rows() && fullRect; row++)
            for (int col=0; col<size.columns() && fullRect; col++)
                if (!cell.containsOffset(col,row)) fullRect = false;
        if (fullRect) {
            g.fillGradient(net.minecraft.client.renderer.RenderType.guiOverlay(), x, y,
                x + pitch * size.columns() - 2, y + pitch * size.rows() - 2, color, color, 0);
            return;
        }
        for (int row=0; row<size.rows(); row++) {
            for (int col=0; col<size.columns(); col++) {
                if (!cell.containsOffset(col,row)) continue;
                int left=x+pitch*col, top=y+pitch*row;
                g.fillGradient(net.minecraft.client.renderer.RenderType.guiOverlay(), left, top, left+pitch-2, top+pitch-2, color, color, 0);
            }
        }
    }

    private static void drawSpan(GuiGraphics g, SlotGroup group, GridShape.Span span) {
        SlotFrame frame = group.frame();
        boolean vertical = span.vertical();
        int start = (vertical ? group.y() : group.x()) + span.start() * group.pitch();
        int axis = (vertical ? group.x() : group.y()) + span.line() * group.pitch();
        int length = span.length() * group.pitch();
        if (span.edge() == GridShape.Edge.DIVIDER) {
            // Reserve the complete outer rim plus one pixel of the compartment floor at both ends.
            int inset = frame.accent() == 0 ? 2 : 3;
            line(g, vertical, axis - 1, start + inset, length - 2 * inset, frame.seam(), false);
            return;
        }
        boolean leading = span.edge() == GridShape.Edge.TOP_OR_LEFT;
        int outer = leading ? axis : axis - 1;
        line(g, vertical, outer, start, length, leading ? frame.shadow() : frame.highlight(), frame.dashed());
        if (frame.accent() != 0) {
            line(g, vertical, leading ? outer + 1 : outer - 1, start + 1, length - 2, frame.accent(), false);
        }
    }

    private static void line(GuiGraphics g, boolean vertical, int axis, int start, int length, int color, boolean dashed) {
        int step = dashed ? 7 : length;
        for (int offset = 0; offset < length; offset += step) {
            int end = start + Math.min(length, offset + (dashed ? 4 : length));
            if (vertical) g.fill(axis, start + offset, axis + 1, end, color);
            else g.fill(start + offset, axis, end, axis + 1, color);
        }
    }

    /** A resource-packable 32×16 trim sheet. Caps sit only on convex outside corners. */
    private static void drawTrim(GuiGraphics g, SlotGroup group, ResourceLocation texture) {
        GridShape shape = group.shape();
        int size = group.pitch();
        for (GridShape.Cell cell : shape.cells()) {
            int c = cell.column(), r = cell.row(), x = group.left(cell), y = group.top(cell);
            boolean top = !shape.contains(c, r - 1), bottom = !shape.contains(c, r + 1);
            boolean left = !shape.contains(c - 1, r), right = !shape.contains(c + 1, r);
            if (top && left && !shape.contains(c - 1, r - 1)) cap(g, texture, x - 2, y - 2, 0);
            if (top && right && !shape.contains(c + 1, r - 1)) cap(g, texture, x + size - 4, y - 2, 1);
            if (bottom && left && !shape.contains(c - 1, r + 1)) cap(g, texture, x - 2, y + size - 4, 2);
            if (bottom && right && !shape.contains(c + 1, r + 1)) cap(g, texture, x + size - 4, y + size - 4, 3);
        }
        for (GridShape.Span span : shape.spans()) {
            if (span.vertical() || span.edge() != GridShape.Edge.TOP_OR_LEFT) continue;
            int middle = group.x() + span.start() * size + (span.length() * size - 6) / 2;
            g.blit(texture, middle, group.y() + span.line() * size - 3, 0, 8, 6, 4, 32, 16);
        }
    }
    private static void cap(GuiGraphics g, ResourceLocation texture, int x, int y, int tile) {
        g.blit(texture, x, y, tile * 8, 0, 6, 6, 32, 16);
    }
    /** Sample the four original inventory corners and stretch only clean edge pixels. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        part(g,x+4,y+4,w-8,h-8,5,5,1,1);
        part(g,x+4,y,w-8,4,6,0,1,4);
        part(g,x+4,y+h-4,w-8,4,6,162,1,4);
        part(g,x,y+4,4,h-8,0,5,4,1);
        part(g,x+w-4,y+4,4,h-8,172,5,4,1);
        part(g,x,y,4,4,0,0,4,4);
        part(g,x+w-4,y,4,4,172,0,4,4);
        part(g,x,y+h-4,4,4,0,162,4,4);
        part(g,x+w-4,y+h-4,4,4,172,162,4,4);
    }
    private static void part(GuiGraphics g, int x, int y, int w, int h, int u, int v, int sw, int sh) {
        g.blit(PANEL, x, y, w, h, u, v, sw, sh, 256, 256);
    }
    private GridPainter() {}
}
