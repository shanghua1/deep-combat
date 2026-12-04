package dev.momo.fieldkit;

import net.minecraft.network.chat.Component;

public enum GearQuality {
    WHITE("white",0xf0f0ec,0xffa6aaa9,0xff757978),
    GREEN("green", 0x95d783, 0xff759668, 0xff526c49),
    BLUE("blue", 0x7fb6f5, 0xff688bb4, 0xff465f82),
    PURPLE("purple",0xc49af3,0xff906dad,0xff634876),
    GOLD("gold",0xffffcf62,0xffa28a50,0xff685431),
    RED("red",0xff7771,0xffaa605b,0xff753d42);
    private final String key;
    public final int text, top, bottom;
    GearQuality(String key, int text, int top, int bottom) {
        this.key=key; this.text=text; this.top=top; this.bottom=bottom;
    }
    public Component label() { return Component.translatable("quality.fieldkit." + key).withColor(text); }
}
