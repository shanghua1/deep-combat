package dev.momo.fieldkit.layout;

/** One connected compartment, with the same geometry for drawing, slot anchors and hit testing. */
public record SlotGroup(int x, int y, int pitch, GridShape shape, SlotFrame frame) {
    public SlotGroup {
        if (pitch < 16) throw new IllegalArgumentException("Cell must fit a vanilla item icon");
    }
    public int left(GridShape.Cell cell) { return x + cell.column() * pitch; }
    public int top(GridShape.Cell cell) { return y + cell.row() * pitch; }
    public int iconX(GridShape.Cell cell) { return left(cell) + (pitch - 16) / 2; }
    public int iconY(GridShape.Cell cell) { return top(cell) + (pitch - 16) / 2; }
    public SlotGroup moved(int dx, int dy) { return new SlotGroup(x + dx, y + dy, pitch, shape, frame); }
}
