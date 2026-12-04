package dev.momo.fieldkit.client;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.CarryState;
import dev.momo.fieldkit.CarryRules;
import dev.momo.fieldkit.PlayerVitals;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.layout.SlotGroup;
import dev.momo.fieldkit.menu.FieldMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class FieldScreen extends GearScreen<FieldMenu> {
    private static final int RIGHT = 140;
    private static final int TRACK = 301;
    private static final int TEXT = 0xff404040;
    private static final ResourceLocation RIG_GHOST = FieldKit.id("textures/gui/rig_outline.png");
    private static final ResourceLocation PACK_GHOST = FieldKit.id("textures/gui/pack_outline.png");
    private double scroll;
    private final StatusBars stats = new StatusBars();
    private static final StatusRing.Icon BOOT = new StatusRing.Icon(FieldKit.id("status/boot"), null, 10, 9);
    private static final StatusRing.Icon FOOD = foodIcon("", false), HUNGRY_FOOD = foodIcon("_hunger", false);
    private static final StatusRing.Icon EMPTY_FOOD = foodIcon("", true), EMPTY_HUNGRY_FOOD = foodIcon("_hunger", true);
    private final StatusRing speedRing = new StatusRing(.80, .50);
    private final StatusRing foodRing = new StatusRing(.50, .30);
    private double thumbGrab = -1;

    public FieldScreen(FieldMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = LoadoutLayout.WIDTH;
    }
    private FloatingCreativeInventory creative;
    private int creativeX(){return leftPos+(exteriorRings()?12:52);}
    private boolean overCreativeButton(double x,double y){
        return minecraft.player!=null && minecraft.player.isCreative() && x>=creativeX() && x<creativeX()+13 && y>=topPos+25 && y<topPos+38;
    }
    private boolean overSkillButton(double x,double y) {
        return x>=creativeX() && x<creativeX()+13 && y>=topPos+40 && y<topPos+53;
    }
    void closeCreative(){
        if(creative==null)return;
        var old=creative;creative=null;
        old.removed();
        if(minecraft.player!=null)minecraft.player.inventoryMenu.setCarried(ItemStack.EMPTY);
    }
    @Override public void removed(){closeCreative();super.removed();}
    @Override protected void containerTick(){
        super.containerTick();
        if(creative!=null){
            if(!minecraft.player.isCreative())closeCreative();
            else creative.tick();
        }
    }
    @Override public boolean keyReleased(int key,int scan,int mods){
        return creative!=null ? creative.keyReleased(key,scan,mods) : super.keyReleased(key,scan,mods);
    }
    @Override public boolean charTyped(char ch,int modifiers){
        return creative!=null ? creative.charTyped(ch,modifiers) : super.charTyped(ch,modifiers);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(creative==null)return super.keyPressed(key,scan,mods);
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE){closeCreative();return true;}
        var popup=creative;boolean used=popup.keyPressed(key,scan,mods);
        if(creative!=null)popup.syncCursor();
        return used;
    }
    @Override public void onClose(){if(creative!=null)closeCreative();else super.onClose();}
    @Override public java.util.List<net.minecraft.client.renderer.Rect2i> extraAreas(){
        var areas=super.extraAreas();
        if(exteriorRings())areas.add(new net.minecraft.client.renderer.Rect2i(leftPos-54,topPos,54,160));
        if(creative!=null)areas.add(creative.bounds());
        return areas;
    }
    @Override protected void init() {
        closeCreative();
        imageHeight = Math.min(292, height - 8);
        super.init();
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }
    private int compact() { return Mth.clamp(LoadoutLayout.HEIGHT + StatusBars.HEIGHT + 5 - imageHeight, 0, 68); }
    private int statusTop() { return LoadoutLayout.HEIGHT - compact() + 4; }
    private SlotGroup armor(int row) {
        var base = LoadoutLayout.armor(row);
        int pitch = 26 - compact() / 7;
        return new SlotGroup(112 - pitch / 2, 24 + row * (34 - (compact() + 2) / 4), pitch, base.shape(), base.frame());
    }
    private FieldMenu.HitBox leftBounds(FieldMenu.HitBox box) {
        if (box.x() < 0) return exteriorRings() ? box : new FieldMenu.HitBox(box.x()+56, box.y()-4, box.size());
        if (box.x() == LoadoutLayout.armor(0).x() && box.y() < 160) {
            var group = armor((box.y() - 24) / 34);
            return new FieldMenu.HitBox(group.x(), group.y(), group.pitch());
        }
        return new FieldMenu.HitBox(box.x(), box.y() - compact(), box.size(), box.columns(), box.rows());
    }
    private int contentHeight() {
        int bottom = 216;
        if (menu.mounted(1).getItem() instanceof GearItem item) {
            bottom = Math.max(bottom, item.layoutY() + item.gridHeight() + 9);
        }
        return bottom + menu.rigExtra();
    }
    private int rightHeight() { return Math.min(contentHeight(), imageHeight); }
    private int maxScroll() { return Math.max(0, contentHeight() - imageHeight); }
    private int offset() { return (int)Math.round(Mth.clamp(scroll, 0, maxScroll())); }
    private int thumbSize() {
        int track = rightHeight() - 16;
        return Math.max(18, track * (rightHeight() - 10) / Math.max(1, contentHeight() - 10));
    }
    private int thumbTop() {
        int travel = rightHeight() - 16 - thumbSize();
        return 8 + (maxScroll() == 0 ? 0 : (int)Math.round(scroll * travel / maxScroll()));
    }
    private boolean overViewport(double x, double y) {
        return x >= leftPos + RIGHT + 4 && x < leftPos + imageWidth - 4
            && y >= topPos + 5 && y < topPos + rightHeight() - 5;
    }
    private void clip(GuiGraphics g) {
        g.enableScissor(leftPos + RIGHT + 4, topPos + 5, leftPos + TRACK - 1, topPos + rightHeight() - 5);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        scroll = Mth.clamp(scroll, 0, maxScroll());
        boolean covered=creative!=null && creative.contains(mouseX,mouseY);
        super.render(g,covered?-9999:mouseX,covered?-9999:mouseY,partialTick);
        if(creative!=null){
            g.flush();
            com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, net.minecraft.client.Minecraft.ON_OSX);
            g.pose().pushPose();g.pose().translate(0,0,Math.max(450,paneLayerZ()+280));
            creative.render(g,covered?mouseX:-9999,covered?mouseY:-9999,partialTick);g.pose().popPose();
            if(covered)return;
        }
        if(!onPane(mouseX,mouseY) && overCreativeButton(mouseX,mouseY))
            g.renderTooltip(font,Component.translatable("screen.fieldkit.creative_palette"),mouseX,mouseY);
        if(!onPane(mouseX,mouseY) && overSkillButton(mouseX,mouseY)) {
            g.renderTooltip(font,Component.translatable("skill.fieldkit.title"),mouseX,mouseY);
            return;
        }
        renderTooltip(g, mouseX, mouseY);
        if (onPane(mouseX,mouseY)) return;
        var vest = menu.storageVest();
        var vestIcon = LoadoutLayout.mount(0, true);
        int vestX = leftPos + vestIcon.x(), vestY = topPos + vestIcon.y() - offset();
        if (!vest.isEmpty() && menu.getCarried().isEmpty() && overViewport(mouseX, mouseY)
                && mouseX >= vestX && mouseX < vestX + vestIcon.pitch()
                && mouseY >= vestY && mouseY < vestY + vestIcon.pitch())
            g.renderTooltip(font, vest, mouseX, mouseY);
        if (minecraft.player != null && menu.getCarried().isEmpty()) {
            if (overRing(0, mouseX, mouseY)) g.renderComponentTooltip(font, speedSources(), mouseX, mouseY);
            if (overRing(1, mouseX, mouseY)) g.renderTooltip(font,
                Component.translatable("status.fieldkit.food", minecraft.player.getFoodData().getFoodLevel()), mouseX, mouseY);
        }
        if (minecraft.player != null && menu.getCarried().isEmpty() && mouseX >= leftPos + 4 && mouseX < leftPos + 131
                && mouseY >= topPos + statusTop() && mouseY < topPos + statusTop() + StatusBars.HEIGHT) {
            g.renderComponentTooltip(font, StatusBars.details(minecraft.player, mouseY-topPos-statusTop()), mouseX, mouseY);
        }
        if (hoveredSlot != null && hoveredSlot.index >= 20 && hoveredSlot.index <= 21 && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            g.renderTooltip(font, Component.translatable(hoveredSlot.index == 20 ? "screen.fieldkit.fit_rig" : "screen.fieldkit.fit_pack"), mouseX, mouseY);
        }
    }
    @Override protected void renderBaseLabels(GuiGraphics g, int mouseX, int mouseY) {
        int localX = creativeX() - leftPos;
        if (minecraft.player != null && minecraft.player.isCreative()) {
            g.pose().pushPose(); g.pose().translate(0, 0, 10);
            g.fill(localX, 25, localX + 13, 38, overCreativeButton(mouseX, mouseY) ? 0xff93958a : 0xff595b55);
            g.pose().translate(localX + 1, 26, 0); g.pose().scale(.69F, .69F, 1);
            g.renderItem(net.minecraft.world.item.Items.CHEST.getDefaultInstance(), 0, 0); g.pose().popPose();
        }
        g.pose().pushPose();
        g.pose().translate(localX, 40, 10);
        g.pose().scale(.8F, .8F, 1);
        g.renderItem(net.minecraft.world.item.Items.KNOWLEDGE_BOOK.getDefaultInstance(), 0, 0);
        g.pose().popPose();
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        g.pose().pushPose();
        g.pose().translate(leftPos, topPos, 0);
        GridPainter.panel(g, 0, 0, 135, LoadoutLayout.HEIGHT - compact());
        if (exteriorRings()) GridPainter.panel(g, -54, 0, 50, 96);
        int craftX = exteriorRings() ? -48 : 8, craftY = exteriorRings() ? 24 : 20;
        g.drawString(font, Component.translatable("container.crafting"), craftX, 9, TEXT, false);
        g.pose().pushPose();
        if (!exteriorRings()) g.pose().translate(56,-4,0);
        for (SlotGroup group : LoadoutLayout.CRAFT_INPUTS) GridPainter.draw(g,group);
        GridPainter.draw(g,LoadoutLayout.CRAFT_RESULT);
        g.pose().popPose();
        int arrow = craftX+18;
        g.fill(arrow-1,craftY+38,arrow+1,craftY+44,0xff626262);
        g.fill(arrow-3,craftY+41,arrow+3,craftY+43,0xff626262);
        g.fill(arrow-2,craftY+43,arrow+2,craftY+44,0xff626262);
        GridPainter.panel(g, RIGHT, 0, imageWidth - RIGHT, rightHeight());
        if (minecraft.player != null) {
            long now = System.nanoTime();
            speedRing.draw(g, ringX(0), ringY(0), ringSize(), PlayerVitals.walkingRatio(minecraft.player), now, BOOT);
            int food = minecraft.player.getFoodData().getFoodLevel();
            boolean hunger = minecraft.player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER);
            StatusRing.Icon icon = hunger ? (food==0 ? EMPTY_HUNGRY_FOOD : HUNGRY_FOOD) : (food==0 ? EMPTY_FOOD : FOOD);
            foodRing.draw(g, ringX(1), ringY(1), ringSize(), food/20d, now, icon);
        }
        label(g, "character", exteriorRings() ? 10 : 55, 9);
        label(g, "armor", 98, 9);
        portraitWell(g);
        for (int row = 0; row < 4; row++) GridPainter.draw(g, armor(row));
        g.pose().pushPose();
        g.pose().translate(0, -compact(), 0);
        divider(g, 9, 161, 126);
        label(g, "hotbar", 10, 171);
        Component offhand = Component.translatable("screen.fieldkit.offhand");
        int textWidth = font.width(offhand);
        int labelX = Math.min(125 - textWidth, 115 - textWidth / 2);
        g.drawString(font, offhand, labelX, textWidth > 25 ? 171 : 188, TEXT, false);
        GridPainter.draw(g, LoadoutLayout.HOTBAR);
        GridPainter.goldSlots(g, LoadoutLayout.HOTBAR, minecraft.player);
        GridPainter.draw(g, LoadoutLayout.OFFHAND);
        g.pose().popPose();
        if (minecraft.player != null) stats.draw(g, font, minecraft.player, statusTop());
        clip(g);
        g.pose().pushPose();
        g.pose().translate(0, -offset(), 0);
        label(g, menu.storageVest().isEmpty() ? "rig" : "armor_storage", 151, 12);
        renderEquipment(g, 0, RIG_GHOST);
        g.pose().translate(0, menu.rigExtra(), 0);
        divider(g, 149, 83, 296);
        label(g, "pockets", 151, 99);
        for (SlotGroup group : LoadoutLayout.POCKETS) GridPainter.draw(g, group);
        divider(g, 149, 144, 296);
        label(g, "backpack", 151, 155);
        renderEquipment(g, 1, PACK_GHOST);
        g.pose().popPose();
        g.disableScissor();
        if (maxScroll() > 0) {
            int h = rightHeight(), y = thumbTop();
            g.fill(TRACK, 8, TRACK + 3, h - 8, 0xff8b8b8b);
            g.fill(TRACK, y, TRACK + 3, y + thumbSize(), 0xff5a5a5a);
            g.fill(TRACK, y, TRACK + 1, y + thumbSize() - 1, 0xff8e8e8e);
        }
        g.pose().popPose();
        var player = minecraft.player;
        if (player != null) {
            float tick = player.tickCount + partialTick;
            float dx = Mth.clamp((leftPos + 48 - mx) / 125f, -0.85f, 0.85f);
            float dy = Mth.clamp((topPos + 70 - my) / 170f, -0.55f, 0.55f);
            InventoryScreen.renderEntityInInventoryFollowsAngle(g, leftPos + (exteriorRings()?11:51), topPos + 24, leftPos + 88, topPos + 153 - compact(),
                (exteriorRings()?62:41) - Math.round(compact() * .32F), 0.03f, dx + 0.035f * Mth.sin(tick * 0.046f), dy, player);
        }
    }
    private void label(GuiGraphics g, String name, int x, int y) {
        g.drawString(font, Component.translatable("screen.fieldkit." + name), x, y, TEXT, false);
    }
    private boolean exteriorRings() { return leftPos >= 55; }
    private static StatusRing.Icon foodIcon(String suffix, boolean empty) {
        return new StatusRing.Icon(ResourceLocation.withDefaultNamespace("hud/food_empty"+suffix),
            empty ? null : ResourceLocation.withDefaultNamespace("hud/food_full"+suffix), 9, 9);
    }
    private int ringSize() { return exteriorRings() ? 24 : 17; }
    private int ringX(int index) { return exteriorRings() ? -36 : 7 + 20*index; }
    private int ringY(int index) { return exteriorRings() ? 103 + 31*index : 86; }
    private boolean overRing(int index, double mouseX, double mouseY) {
        double r = ringSize() / 2d;
        double dx = mouseX - leftPos - ringX(index) - r, dy = mouseY - topPos - ringY(index) - r;
        return dx*dx + dy*dy <= r*r;
    }
    @Override protected boolean hasClickedOutside(double mx, double my, int left, int top, int button) {
        return !(exteriorRings() && mx>=left-54 && mx<left-4 && my>=top && my<top+96)
            && !overRing(0,mx,my) && !overRing(1,mx,my) && super.hasClickedOutside(mx,my,left,top,button);
    }
    private List<Component> speedSources() {
        List<Component> lines = new ArrayList<>();
        var state = minecraft.player.getData(FieldKit.CARRY);
        lines.add(Component.translatable("status.fieldkit.walk_rate", Math.round(100*PlayerVitals.walkingRatio(minecraft.player))));
        lines.add(Component.translatable("tooltip.fieldkit.worn_speed", CarryState.percent(state.speedPercent())));
        for (int i = 0; i < 2; i++) {
            ItemStack stack = menu.mounted(i);
            if (stack.getItem() instanceof GearItem item && item.speedPercent()!=0)
                lines.add(Component.empty().append(stack.getHoverName()).append("  " + CarryState.percent(item.speedPercent())));
        }
        for (var stack:minecraft.player.getArmorSlots()) {
            if (stack.getItem() instanceof dev.momo.fieldkit.armor.TacticalArmor armor && armor.wornSpeed()!=0)
                lines.add(Component.empty().append(stack.getHoverName()).append("  "+CarryState.percent(armor.wornSpeed())));
        }
        return lines;
    }
    private static void divider(GuiGraphics g, int x, int y, int end) {
        g.fill(x, y, end, y + 1, 0xffababab);
        g.fill(x, y + 1, end, y + 2, 0xffe4e4e4);
    }
    private void portraitWell(GuiGraphics g) {
        int x=exteriorRings()?9:49;
        g.fill(x, 22, 90, 155 - compact(), 0xff373737);
        g.fill(x+1, 23, 90, 155 - compact(), 0xffffffff);
        g.fillGradient(x+1, 23, 89, 154 - compact(), 0xff1c1c1c, 0xff323232);
    }
    private void renderEquipment(GuiGraphics g, int index, ResourceLocation ghost) {
        ItemStack vest = index == 0 ? menu.storageVest() : ItemStack.EMPTY;
        if (!vest.isEmpty() && vest.getItem() instanceof dev.momo.fieldkit.GearStorage storage) {
            var mount = LoadoutLayout.mount(0, true);
            GridPainter.draw(g, mount);
            g.renderItem(vest, mount.x()+5, mount.y()+5);
            for (SlotGroup group : storage.compartments())
                GridPainter.draw(g, group.moved(FieldMenu.vestX(storage), LoadoutLayout.RIG_Y));
            return;
        }
        ItemStack stack = menu.mounted(index);
        GridPainter.draw(g, LoadoutLayout.mount(index, !stack.isEmpty()));
        if (stack.getItem() instanceof GearItem item) {
            for (SlotGroup group : item.compartments()) GridPainter.draw(g, group.moved(item.layoutX(),item.layoutY()));
            SlotGroup mount = LoadoutLayout.mount(index, true);
            Component modifier = Component.translatable("status.fieldkit.gear_speed", CarryState.percent(item.speedPercent()));
            Component weight = Component.translatable(item.pendingWeight() && CarryRules.unitGrams(stack)==0 ? "tooltip.fieldkit.contents" : "tooltip.fieldkit.total", CarryState.kg(CarryRules.mass(stack)));
            float scale = Math.min(.8f, 52f / Math.max(font.width(modifier),font.width(weight)));
            g.pose().pushPose();
            g.pose().translate(151, mount.y()+mount.pitch()+3, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, modifier, 0, 0, item.speedPercent()<0 ? 0xff70542d : 0xff325d42, false);
            g.drawString(font, weight, 0, 12, 0xff3c494e, false);
            g.pose().popPose();
        } else {
            SlotGroup mount = LoadoutLayout.mount(index, false);
            g.blit(ghost, mount.x() + 10, mount.y() + 10, 0, 0, 16, 16, 16, 16);
        }
    }

    @Override protected void renderSlot(GuiGraphics g, Slot slot) {
        if (slot.x>=dev.momo.fieldkit.menu.GearWindows.SLOT_X) return;
        if (slot.x < RIGHT) {
            var box = leftBounds(menu.hitBox(slot.x, slot.y));
            if (box.columns()>1 || box.rows()>1) {
                GridPainter.gear(g, slot.getItem(), box.x(), box.y(), box.width(), box.height());
                return;
            }
            GridPainter.quality(g, slot.getItem(), box.x()+1, box.y()+1, box.size()-2);
            g.pose().pushPose();
            g.pose().translate(box.x() + (box.size() - 16) / 2 - slot.x, box.y() + (box.size() - 16) / 2 - slot.y, 0);
            super.renderSlot(g, slot);
            g.pose().popPose();
            return;
        }
        int visualY = menu.displayY(slot.y) - offset();
        var box = menu.hitBox(slot.x, slot.y);
        if (visualY + box.height() < 5 || visualY >= rightHeight() - 5) return;
        clip(g);
        g.pose().pushPose();
        g.pose().translate(0, visualY - slot.y, 0);
        if (box.columns()>1 || box.rows()>1) GridPainter.gear(g, slot.getItem(), box.x(), box.y(), box.width(), box.height());
        else {
            GridPainter.quality(g, slot.getItem(), box.x()+1, box.y()+1, box.size()-2);
            super.renderSlot(g, slot);
        }
        g.pose().popPose();
        g.disableScissor();
    }
    @Override protected void renderSlotHighlight(GuiGraphics g, Slot slot, int mx, int my, float partialTick) {
        if (slot.x>=dev.momo.fieldkit.menu.GearWindows.SLOT_X) return;
        boolean right = slot.x >= RIGHT;
        if (right) clip(g);
        var bounds = menu.hitBox(slot.x, slot.y);
        if (!right) bounds = leftBounds(bounds);
        int x = bounds.x() + 1, y = 1 + (right ? menu.displayY(bounds.y()) - offset() : bounds.y());
        if (slot instanceof dev.momo.fieldkit.menu.GearCell cell) GridPainter.highlight(g, cell, menu.getCarried(), x, y, bounds.size());
        else g.fillGradient(net.minecraft.client.renderer.RenderType.guiOverlay(), x, y, x + bounds.width() - 2,
            y + bounds.height() - 2, 0x68ffffff, 0x68ffffff, 0);
        if (right) g.disableScissor();
    }
    @Override protected boolean isBaseHovering(int x, int y, int w, int h, double mx, double my) {
        var box = menu.hitBox(x, y);
        if (box == null) return super.isBaseHovering(x, y, w, h, mx, my);
        if (x < RIGHT) box = leftBounds(box);
        if (x >= RIGHT && (!overViewport(mx, my) || mx >= leftPos + TRACK - 1)) return false;
        double relX = mx - leftPos, relY = my - topPos + (x >= RIGHT ? offset() : 0);
        int top = x >= RIGHT ? menu.displayY(box.y()) : box.y();
        return relX >= box.x() && relX < box.x() + box.width() && relY >= top && relY < top + box.height();
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if(creative!=null && creative.contains(x,y))return creative.mouseScrolled(x,y,horizontal,vertical);
        if (onPane(x,y)) return true;
        if (overViewport(x, y) && maxScroll() > 0 && vertical != 0) {
            scroll = Mth.clamp(scroll - vertical * 18.0, 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    private void moveThumb(double screenY) {
        int travel = rightHeight() - 16 - thumbSize();
        if (travel > 0) scroll = Mth.clamp((screenY - topPos - 8 - thumbGrab) * maxScroll() / travel, 0, maxScroll());
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if(creative!=null){
            var popup=creative;
            if(popup.contains(x,y)){popup.mouseClicked(x,y,button);if(creative!=null)popup.syncCursor();return true;}
            if(overCreativeButton(x,y)){closeCreative();return true;}
        }
        if(!onPane(x,y) && button==0 && overSkillButton(x,y)) {
            minecraft.pushGuiLayer(new SkillScreen());
            return true;
        }
        if(!onPane(x,y) && button==0 && overCreativeButton(x,y)){
            creative=FloatingCreativeInventory.open(this,minecraft);return true;
        }
        if (!onPane(x,y) && button == 0 && maxScroll() > 0 && x >= leftPos + TRACK - 1 && x < leftPos + TRACK + 5
                && y >= topPos + 8 && y < topPos + rightHeight() - 8) {
            double local = y - topPos - thumbTop();
            thumbGrab = local >= 0 && local < thumbSize() ? local : thumbSize() / 2.0;
            moveThumb(y);
            return true;
        }
        boolean handled = super.mouseClicked(x, y, button);
        if (creative != null) creative.syncFromOwner();
        return handled;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if(creative!=null && (creative.draggingWindow() || creative.contains(x,y))){
            creative.mouseDragged(x,y,button,dx,dy);if(creative!=null)creative.syncCursor();return true;
        }
        if (thumbGrab >= 0 && button == 0) { moveThumb(y); return true; }
        boolean handled = super.mouseDragged(x, y, button, dx, dy);
        if (creative != null) creative.syncFromOwner();
        return handled;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if(creative!=null && (creative.draggingWindow() || creative.contains(x,y))){
            creative.mouseReleased(x,y,button);if(creative!=null)creative.syncCursor();return true;
        }
        if (thumbGrab >= 0 && button == 0) { thumbGrab = -1; return true; }
        boolean handled = super.mouseReleased(x, y, button);
        if (creative != null) creative.syncFromOwner();
        return handled;
    }
}
