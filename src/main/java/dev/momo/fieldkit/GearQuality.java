package dev.momo.fieldkit;

import net.minecraft.network.chat.Component;

public enum GearQuality {
    GREEN("green", 0x95d783, 0xff759668, 0xff526c49),
    BLUE("blue", 0x7fb6f5, 0xff688bb4, 0xff465f82);
    private final String key;
    public final int text, top, bottom;
    GearQuality(String key, int text, int top, int bottom) {
        this.key=key; this.text=text; this.top=top; this.bottom=bottom;
    }
    public Component label() { return Component.translatable("quality.fieldkit." + key).withColor(text); }
}
