package dev.momo.fieldkit.layout;

import java.util.HashMap;
import java.util.Map;
import dev.momo.fieldkit.FieldKit;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/** Register a reusable border once, then pair it with any cell mask. Colors are ARGB. */
public record SlotFrame(int fill, int shadow, int highlight, int seam, int accent, boolean dashed,
                        @Nullable ResourceLocation trimTexture) {
    private static final Map<ResourceLocation, SlotFrame> REGISTRY = new HashMap<>();
    public static final SlotFrame VANILLA = register(FieldKit.id("vanilla"),
        new SlotFrame(0xff8b8b8b, 0xff373737, 0xffffffff, 0xff707070, 0, false));
    public static final SlotFrame POCKET = register(FieldKit.id("pocket_blue"),
        new SlotFrame(0xff8b9ba7, 0xff3d5971, 0xffc0dbe9, 0xff6c808e, 0xff7097b2, false));
    public static final SlotFrame OFFHAND = register(FieldKit.id("offhand_gold"),
        new SlotFrame(0xff948c79, 0xff634c32, 0xffebc780, 0xff786e5c, 0xffba9354, false,
            FieldKit.id("textures/gui/trim/brass.png")));
    public static final SlotFrame EMPTY_MOUNT = register(FieldKit.id("equipment_dashed"),
        new SlotFrame(0xffb1b1b1, 0xff6b6b6b, 0xffe4e4e4, 0xff999999, 0, true));

    public SlotFrame(int fill, int shadow, int highlight, int seam, int accent, boolean dashed) {
        this(fill, shadow, highlight, seam, accent, dashed, null);
    }

    public static SlotFrame register(ResourceLocation id, SlotFrame frame) {
        if (REGISTRY.putIfAbsent(id, frame) != null) throw new IllegalArgumentException("Duplicate frame: " + id);
        return frame;
    }
    public static SlotFrame get(ResourceLocation id) {
        SlotFrame frame = REGISTRY.get(id);
        if (frame == null) throw new IllegalArgumentException("Unknown frame: " + id);
        return frame;
    }
}
