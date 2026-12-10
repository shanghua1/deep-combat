package dev.momo.fieldkit.layout;

import dev.momo.fieldkit.FieldKit;
import java.util.List;

public final class LoadoutLayout {
    public static final int WIDTH = 308, HEIGHT = 232;
    public static final GridShape SINGLE = GridShape.register(FieldKit.id("single"), "#");
    public static final GridShape TALL = GridShape.register(FieldKit.id("vertical_pair"), "#", "#");
    public static final GridShape SQUARE = GridShape.register(FieldKit.id("two_by_two"), "##", "##");
    public static final GridShape MAIN = GridShape.register(FieldKit.id("five_by_four"), "#####","#####","#####","#####");
    public static final GridShape BELT_GRID = GridShape.register(FieldKit.id("aligned_hotbar"), "####", "####");
    /** Two fixed stacked golden universal weapon/tool slots (inv 0 & 1) + aligned 4x2 regular hotbar grid (inv 2..9). */
    public static final SlotGroup HOTBAR_GOLD_0 = group(14, 186, SINGLE, SlotFrame.OFFHAND);
    public static final SlotGroup HOTBAR_GOLD_1 = group(14, 204, SINGLE, SlotFrame.OFFHAND);
    public static final SlotGroup HOTBAR_GOLD_FRAME = group(14, 186, TALL, SlotFrame.OFFHAND);
    public static final SlotGroup HOTBAR_GRID = group(46, 186, BELT_GRID, SlotFrame.VANILLA);
    public static final List<SlotGroup> CRAFT_INPUTS = List.of(
        group(-48,24,SINGLE,SlotFrame.VANILLA), group(-30,24,SINGLE,SlotFrame.VANILLA),
        group(-48,42,SINGLE,SlotFrame.VANILLA), group(-30,42,SINGLE,SlotFrame.VANILLA));
    public static final SlotGroup CRAFT_RESULT = group(-39,72,SINGLE,SlotFrame.VANILLA);
    public static final List<SlotGroup> POCKETS = List.of(
        group(182, 97, SINGLE, SlotFrame.POCKET), group(204, 97, TALL, SlotFrame.POCKET),
        group(226, 97, TALL, SlotFrame.POCKET), group(248, 97, SINGLE, SlotFrame.POCKET));
    /** Dedicated 1x1 operator Dog Tag slot placed at the far right of the Pockets row. */
    public static final SlotGroup DOGTAG = group(274, 97, SINGLE, SlotFrame.OFFHAND);
    public static final int RIG_X = 207, RIG_Y = 18, BAG_X = 207, BAG_Y = 167;
    public static final List<SlotGroup> BASIC_RIG = List.of(
        group(0, 0, SINGLE, SlotFrame.VANILLA), group(30, 0, SINGLE, SlotFrame.VANILLA),
        group(0, 21, TALL, SlotFrame.VANILLA), group(30, 21, TALL, SlotFrame.VANILLA));
    public static final List<SlotGroup> JUNK_BOX = List.of(group(0, 0,
        GridShape.register(FieldKit.id("junk_box"), "#########", "#########", "#########", "#########",
            "#########", "#########", "#########"), SlotFrame.VANILLA));
    public static final List<SlotGroup> FIELD_PACK = List.of(
        group(0, 0, MAIN, SlotFrame.VANILLA),
        group(0, 78, SQUARE, SlotFrame.VANILLA), group(54, 78, SQUARE, SlotFrame.VANILLA));

    public static SlotGroup group(int x, int y, GridShape shape, SlotFrame style) {
        return new SlotGroup(x, y, 18, shape, style);
    }
    public static SlotGroup armor(int row) {
        return new SlotGroup(99, 24 + row * 34, 26, SINGLE, SlotFrame.VANILLA);
    }
    public static SlotGroup mount(int index, boolean equipped) {
        int left = 151, top = index == 0 ? 27 : 172;
        return equipped ? new SlotGroup(left + 5, top + 5, 26, SINGLE, SlotFrame.VANILLA)
                        : new SlotGroup(left, top, 36, SINGLE, SlotFrame.EMPTY_MOUNT);
    }
    private LoadoutLayout() {}
}
