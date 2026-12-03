package dev.momo.fieldkit.layout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** An immutable cell mask. Coordinates and slot ordering both follow reading order. */
public final class GridShape {
    public record Cell(int column, int row) {}
    public enum Edge { TOP_OR_LEFT, BOTTOM_OR_RIGHT, DIVIDER }
    /** A maximal straight span measured in cells. The fixed coordinate is a lattice line. */
    public record Span(boolean vertical, int line, int start, int length, Edge edge) {}
    private static final Map<ResourceLocation, GridShape> REGISTRY = new HashMap<>();
    private final List<String> rows;
    private final int[][] indices;
    private final List<Cell> cells;
    private final List<Span> spans;

    public GridShape(String... mask) {
        if (mask.length == 0 || mask[0].isEmpty()) throw new IllegalArgumentException("Empty grid");
        rows = List.of(mask);
        List<Cell> occupied = new ArrayList<>();
        int width = mask[0].length();
        indices = new int[mask.length][width];
        for (int y = 0; y < mask.length; y++) {
            java.util.Arrays.fill(indices[y], -1);
            if (mask[y].length() != width) throw new IllegalArgumentException("Unequal row widths");
            for (int x = 0; x < width; x++) {
                char cell = mask[y].charAt(x);
                if (cell == '#') {
                    indices[y][x] = occupied.size();
                    occupied.add(new Cell(x, y));
                }
                else if (cell != '.') throw new IllegalArgumentException("Use # for a cell and . for a gap");
            }
        }
        if (occupied.isEmpty()) throw new IllegalArgumentException("Grid has no cells");
        cells = List.copyOf(occupied);
        List<Span> geometry = new ArrayList<>();
        collectSpans(geometry, false, mask.length, width);
        collectSpans(geometry, true, width, mask.length);
        spans = List.copyOf(geometry);
    }

    private void collectSpans(List<Span> result, boolean vertical, int lines, int steps) {
        for (int line = 0; line <= lines; line++) {
            Edge current = null;
            int start = 0;
            for (int step = 0; step <= steps; step++) {
                Edge next = null;
                if (step < steps) {
                    boolean before = vertical ? contains(line - 1, step) : contains(step, line - 1);
                    boolean after = vertical ? contains(line, step) : contains(step, line);
                    if (before && after) next = Edge.DIVIDER;
                    else if (before) next = Edge.BOTTOM_OR_RIGHT;
                    else if (after) next = Edge.TOP_OR_LEFT;
                }
                if (current == next) continue;
                if (current != null) result.add(new Span(vertical, line, start, step - start, current));
                current = next;
                start = step;
            }
        }
    }

    public boolean contains(int x, int y) {
        return y >= 0 && y < rows.size() && x >= 0 && x < rows.get(y).length() && rows.get(y).charAt(x) == '#';
    }
    public List<Cell> cells() { return cells; }
    public int indexAt(int x, int y) { return contains(x, y) ? indices[y][x] : -1; }
    public List<Span> spans() { return spans; }

    public static GridShape register(ResourceLocation id, String... mask) {
        GridShape shape = new GridShape(mask);
        if (REGISTRY.putIfAbsent(id, shape) != null) throw new IllegalArgumentException("Duplicate grid: " + id);
        return shape;
    }
    public static GridShape get(ResourceLocation id) {
        GridShape shape = REGISTRY.get(id);
        if (shape == null) throw new IllegalArgumentException("Unknown grid: " + id);
        return shape;
    }
}
