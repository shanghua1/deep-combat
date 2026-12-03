package dev.momo.fieldkit.client;

import dev.momo.fieldkit.CarryState;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.PlayerVitals;
import dev.momo.fieldkit.mixin.client.HeartTypeAccess;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

final class StatusBars {
    private static final ResourceLocation WEIGHT_ICON = FieldKit.id("status/weight");
    private static final ResourceLocation ARMOR_FULL = ResourceLocation.withDefaultNamespace("hud/armor_full");
    private static final ResourceLocation ARMOR_HALF = ResourceLocation.withDefaultNamespace("hud/armor_half");
    private static final ResourceLocation ARMOR_EMPTY = ResourceLocation.withDefaultNamespace("hud/armor_empty");
    static final int HEIGHT = 44;
    private static final int LEFT=22, RIGHT=129, WIDTH=RIGHT-LEFT;
    private static final int RED=0xffe86f61, BLUE=0xff81b6ee, GREEN=0xff9acb76, AMBER=0xffefb755, GOLD=0xffffd36e;
    private final StatusGauge healthBar = new StatusGauge(), defenseBar = new StatusGauge();
    private final StatusGauge loadBar = new StatusGauge();
    private StatusGauge.Marker[] loadMarks = {};

    void draw(GuiGraphics g, Font font, Player player, int y) {
        var state = player.getData(FieldKit.CARRY);
        var v = PlayerVitals.read(player);
        long now = System.nanoTime();
        boolean animated = FieldClient.SMOOTH_BARS.get();
        boolean gold = v.absorption() > 0;
        var health = Component.literal(number(v.health()));
        if (gold) health.append(Component.literal(" + " + number(v.absorption())).withColor(GOLD & 0xffffff));
        else health.append("/" + number(v.maximum()));
        drawHearts(g, player, v, y);
        label(g, font, y, text("health"), health);
        healthBar.draw(g, LEFT, y+10, WIDTH, v.health(), v.maximum()+v.absorption(), RED, v.absorption(), GOLD, now, animated);

        Component resistance = v.resistanceLevel() > 0 ? Component.translatable("status.fieldkit.resistance", v.resistanceLevel()).withColor(0xffcf71) : Component.empty();
        var defense = Component.translatable("status.fieldkit.armor_points",number(v.armor()));
        if (v.toughness()>0) defense.append("  ").append(Component.translatable("status.fieldkit.toughness",number(v.toughness())).withColor(0x72cfff));
        drawArmor(g, v, y+15);
        label(g, font, y+15, defense, resistance);
        double armorScale = Math.max(20, v.armor()) + Math.max(0, v.toughness());
        defenseBar.draw(g, LEFT, y+25, WIDTH, v.armor(), armorScale, BLUE, v.toughness(), 0xff65c9ff, now, animated);

        int color = switch (state.tier()) { case GREEN -> GREEN; case YELLOW -> AMBER; case RED -> RED; };
        g.blitSprite(WEIGHT_ICON,5,y+32,12,8);
        label(g, font, y+30, text(state.full() ? "full" : state.tier().name().toLowerCase(Locale.ROOT)), Component.literal(CarryState.kg(state.grams())+" kg"));
        if (loadMarks.length == 0 || loadMarks[0].threshold() != state.yellowAt() || loadMarks[1].threshold() != state.redAt())
            loadMarks = new StatusGauge.Marker[] { new StatusGauge.Marker(state.yellowAt(), AMBER), new StatusGauge.Marker(state.redAt(), RED) };
        double loadScale = state.limit();
        loadBar.draw(g, LEFT, y+40, WIDTH, state.grams(), loadScale, color, 0, 0, now, animated, loadMarks);
    }
    static List<Component> details(Player p, int y) {
        var state=p.getData(FieldKit.CARRY);
        var v=PlayerVitals.read(p);
        if (y<15) {
            var base = Component.translatable("status.fieldkit.hp_detail",number(v.health()),number(v.maximum()));
            return v.absorption()>0 ? List.of(base,Component.translatable("status.fieldkit.absorb",number(v.absorption())).withColor(GOLD & 0xffffff)) : List.of(base);
        }
        if (y<30) {
            List<Component> lines=new ArrayList<>();
            lines.add(Component.translatable("status.fieldkit.armor_points",number(v.armor())));
            if (v.toughness()>0) lines.add(Component.translatable("status.fieldkit.toughness",number(v.toughness())).withColor(0x72cfff));
            if (v.resistanceLevel()>0) lines.add(Component.translatable("status.fieldkit.resistance",v.resistanceLevel()).withColor(0xffcf71));
            return lines;
        }
        return List.of(Component.translatable("status.fieldkit.yellow_hint",CarryState.kg(state.yellowAt())).withColor(0xe2b260),
            Component.translatable("status.fieldkit.red_hint",CarryState.kg(state.redAt())).withColor(0xe18377),
            Component.translatable("status.fieldkit.limit_hint",CarryState.kg(state.limit())).withColor(0xe18377));
    }
    private static String number(double value) {
        return Math.abs(value-Math.rint(value))<.005 ? Long.toString(Math.round(value)) : String.format(Locale.ROOT,"%.1f",value);
    }
    private static Component text(String id) { return Component.translatable("status.fieldkit."+id); }
    private static void drawHearts(GuiGraphics g, Player player, PlayerVitals vitals, int y) {
        boolean hardcore = player.level().getLevelData().isHardcore();
        boolean extra = vitals.absorption() > 0;
        var container = Gui.HeartType.CONTAINER.getSprite(hardcore, false, false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (extra) {
            g.blitSprite(container, 10, y-1, 9, 9);
            g.blitSprite(Gui.HeartType.ABSORBING.getSprite(hardcore, vitals.absorption()<=1, false), 10, y-1, 9, 9);
        }
        int x = extra ? 6 : 7, top = extra ? y+2 : y+1;
        g.blitSprite(container, x, top, 9, 9);
        if (vitals.health()>0) g.blitSprite(HeartTypeAccess.fieldkit$forPlayer(player).getSprite(hardcore, vitals.health()<=1, false), x, top, 9, 9);
        RenderSystem.disableBlend();
    }
    private static void drawArmor(GuiGraphics g, PlayerVitals v, int y) {
        var sprite = Minecraft.getInstance().getGuiSprites().getSprite(ARMOR_FULL);
        if (v.resistanceLevel()>0) g.blit(11, y-1, 0, 9, 9, sprite, 1f, .78f, .34f, 1f);
        if (v.toughness()>0) g.blit(9, y, 0, 9, 9, sprite, .40f, .80f, 1f, 1f);
        var base = v.armor()>=2 ? ARMOR_FULL : v.armor()>0 ? ARMOR_HALF : ARMOR_EMPTY;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blitSprite(base, 6, y+2, 9, 9);
        RenderSystem.disableBlend();
    }
    private static void label(GuiGraphics g, Font font, int y, Component left, Component right) {
        int leftWidth=font.width(left), rightWidth=font.width(right);
        float scale=Math.min(1f,(float)WIDTH/(leftWidth+rightWidth+4));
        g.pose().pushPose();
        g.pose().translate(LEFT,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,left,0,0,0xfff7f4ed,true);
        g.drawString(font,right,(int)(WIDTH/scale)-rightWidth,0,0xfff7f4ed,true);
        g.pose().popPose();
    }
}
