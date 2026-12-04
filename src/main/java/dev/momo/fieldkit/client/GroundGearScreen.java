package dev.momo.fieldkit.client;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.ground.GroundGearMenu;
import dev.momo.fieldkit.layout.SlotGroup;
import dev.momo.fieldkit.menu.GearMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class GroundGearScreen extends GearScreen<GroundGearMenu> {
    private static final ResourceLocation RIG_GHOST = FieldKit.id("textures/gui/rig_outline.png");
    private static final ResourceLocation PACK_GHOST = FieldKit.id("textures/gui/pack_outline.png");
    private boolean autoOpened;
    private int openTicks;
    public GroundGearScreen(GroundGearMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = GroundGearMenu.WIDTH;
        imageHeight = menu.playerY() + 44;
        inventoryLabelY = menu.playerY() - 12;
    }
    @Override protected void containerTick() {
        super.containerTick();
        if (!autoOpened && minecraft != null && minecraft.player != null && minecraft.gameMode != null) {
            boolean hasPack = menu.canOpen(menu.packSlot(), minecraft.player);
            boolean hasRig = menu.canOpen(menu.rigSlot(), minecraft.player);
            if (hasPack || hasRig) {
                autoOpened = true;
                if (hasPack) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GearMenu.openButton(menu.packSlot()));
                if (hasRig) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GearMenu.openButton(menu.rigSlot()));
            } else if (++openTicks >= 10) {
                autoOpened = true;
            }
        }
    }
    @Override protected boolean isBaseHovering(int x, int y, int width, int height, double mx, double my) {
        var cell = menu.cellAt(x,y);
        if (cell != null) {
            var size = cell.visibleSize();
            width = 18*size.columns()-2;
            height = 18*size.rows()-2;
        }
        return super.isBaseHovering(x,y,width,height,mx,my);
    }
    @Override protected void renderSlot(GuiGraphics g, net.minecraft.world.inventory.Slot slot) {
        if (slot.x>=dev.momo.fieldkit.menu.GearWindows.SLOT_X) return;
        if (slot instanceof dev.momo.fieldkit.menu.GearCell cell) {
            var size = cell.visibleSize();
            if (size.columns()>1 || size.rows()>1) {
                GridPainter.gear(g, slot.getItem(), slot.x-1, slot.y-1, 18*size.columns(), 18*size.rows());
                return;
            }
        }
        super.renderSlot(g,slot);
    }
    @Override protected void renderSlotHighlight(GuiGraphics g, net.minecraft.world.inventory.Slot slot, int mx, int my, float delta) {
        if (slot.x>=dev.momo.fieldkit.menu.GearWindows.SLOT_X) return;
        if (slot instanceof dev.momo.fieldkit.menu.GearCell cell) {
            GridPainter.highlight(g,cell,menu.getCarried(),slot.x,slot.y,18);
        } else super.renderSlotHighlight(g,slot,mx,my,delta);
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int x, int y) {
        GridPainter.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (SlotGroup group : menu.compartments()) GridPainter.draw(g, group.moved(leftPos + menu.originX(), topPos + 20));
        for (SlotGroup group : menu.playerGroups()) GridPainter.draw(g, group.moved(leftPos, topPos));
        GridPainter.goldSlots(g, menu.playerGroups().getFirst().moved(leftPos,topPos), minecraft.player);
        if (!menu.rigSlot().hasItem()) g.blit(RIG_GHOST, leftPos + menu.rigGroup().x() + 1, topPos + menu.rigGroup().y() + 1, 0, 0, 16, 16, 16, 16);
        if (!menu.packSlot().hasItem()) g.blit(PACK_GHOST, leftPos + menu.packGroup().x() + 1, topPos + menu.packGroup().y() + 1, 0, 0, 16, 16, 16, 16);
    }
    @Override protected void renderBaseLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 7, 0xff404040, false);
        g.drawString(font, Component.translatable("screen.fieldkit.hotbar"), 8, inventoryLabelY, 0xff404040, false);
        g.drawString(font, Component.translatable("screen.fieldkit.pockets"), 136, inventoryLabelY, 0xff404040, false);
        g.drawString(font, Component.translatable("screen.fieldkit.backpack"), 234, inventoryLabelY, 0xff404040, false);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        renderTooltip(g, mx, my);
    }
}
