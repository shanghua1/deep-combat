package dev.momo.fieldkit.client;

import dev.momo.fieldkit.CarryState;
import dev.momo.fieldkit.GearItem;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

public final class GearTooltip implements ClientTooltipComponent {
    private final Component capacity, quality, color;
    private final List<Component> stats;
    private final List<FormattedCharSequence> description;
    private static final float LARGE=1.45F, SMALL=.875F;
    public GearTooltip(GearItem.Details details) {
        GearItem gear=details.gear();
        capacity=Component.translatable("tooltip.fieldkit.cells",gear.capacity());
        quality=gear.quality().label();
        String colorKey = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gear).toLanguageKey("color");
        color = Component.translatable("tooltip.fieldkit.color", Component.translatable(colorKey));
        stats=List.of(
            gear.pendingWeight() && details.shellGrams()==0 ? Component.translatable("tooltip.fieldkit.pending_weight") :
                Component.translatable("tooltip.fieldkit.shell_load",CarryState.kg(details.shellGrams()),CarryState.kg(details.totalGrams()-details.shellGrams())),
            Component.translatable(gear.pendingWeight() && details.shellGrams()==0?"tooltip.fieldkit.contents":"tooltip.fieldkit.total",CarryState.kg(details.totalGrams())),
            Component.translatable("tooltip.fieldkit.worn_speed",CarryState.percent(gear.speedPercent())),
            Component.translatable("tooltip.fieldkit.footprint", details.outerSize().columns(), details.outerSize().rows()));
        var mc=Minecraft.getInstance();
        int width=Math.min(154,mc.getWindow().getGuiScaledWidth()-42);
        description=mc.font.split(Component.translatable(gear.descriptionKey()),(int)(width/SMALL));
    }
    @Override public int getHeight() { return 74 + description.size()*9; }
    @Override public int getWidth(Font font) {
        int width=Mth.ceil(font.width(capacity)*LARGE)+10+font.width(quality);
        width=Math.max(width,font.width(color));
        for (var line:stats) width=Math.max(width,font.width(line));
        for (var line:description) width=Math.max(width,Mth.ceil(font.width(line)*SMALL));
        return width;
    }
    @Override public void renderImage(Font font,int x,int y,GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(x,y+1,0);
        g.pose().scale(LARGE,LARGE,1);
        g.drawString(font,capacity,0,0,0xffe8ebdf,false);
        g.pose().popPose();
        g.drawString(font,quality,x+getWidth(font)-font.width(quality),y+4,0xffffffff,false);
        g.drawString(font,color,x,y+18,0xffcbd2c5,false);
        int row=y+28;
        for (var line:stats) {
            g.drawString(font,line,x,row,0xffd8cbaa,false);
            row+=10;
        }
        g.pose().pushPose();
        g.pose().translate(x,y+72,0);
        g.pose().scale(SMALL,SMALL,1);
        int offset=0;
        for (var line:description) { g.drawString(font,line,0,offset,0xffaaaaaa,false); offset+=10; }
        g.pose().popPose();
    }
}
