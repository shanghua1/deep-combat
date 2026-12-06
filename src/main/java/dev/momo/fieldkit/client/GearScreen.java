package dev.momo.fieldkit.client;

import dev.momo.fieldkit.menu.GearMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A double click opens an unmoved gear stack. Moving to another slot immediately resolves a single click. */
public abstract class GearScreen<T extends GearMenu> extends AbstractContainerScreen<T> {
    private final GearPanes panes=new GearPanes(this);
    private final long previewStart=Util.getMillis();
    double previewSeconds() { return ((Util.getMillis()-previewStart)%12000L)/1000.0; }
    private Slot pending;
    private ItemStack clickedStack = ItemStack.EMPTY;
    private long firstClick;
    private boolean eatRelease;
    protected GearScreen(T menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    protected boolean onPane(double x,double y) { return panes.at(x,y)!=null; }
    public java.util.List<net.minecraft.client.renderer.Rect2i> extraAreas(){return panes.bounds();}
    public int paneLayerZ() { return panes.layerZ(); }
    @Override public void render(net.minecraft.client.gui.GuiGraphics g,int mx,int my,float delta) {
        panes.update();
        super.render(g,mx,my,delta);
    }
    @Override protected final void renderLabels(net.minecraft.client.gui.GuiGraphics g,int mx,int my) {
        renderBaseLabels(g,mx,my);
        panes.draw(g,mx,my,hoveredSlot);
    }
    protected abstract void renderBaseLabels(net.minecraft.client.gui.GuiGraphics g,int mx,int my);
    @Override protected boolean hasClickedOutside(double x,double y,int left,int top,int button) {
        return !onPane(x,y) && super.hasClickedOutside(x,y,left,top,button);
    }
    @Override protected final boolean isHovering(int x,int y,int w,int h,double mx,double my) {
        var pane=panes.at(mx,my);
        if (pane!=null) return panes.hit(pane,x,y,mx,my);
        return x<dev.momo.fieldkit.menu.GearWindows.SLOT_X && isBaseHovering(x,y,w,h,mx,my);
    }
    protected boolean isBaseHovering(int x,int y,int w,int h,double mx,double my) { return super.isHovering(x,y,w,h,mx,my); }
    @Override protected void renderTooltip(net.minecraft.client.gui.GuiGraphics g,int mx,int my) {
        g.pose().pushPose(); g.pose().translate(0,0,panes.layerZ()); super.renderTooltip(g,mx,my); g.pose().popPose();
    }
    private Slot slotAt(double x, double y) {
        for (Slot slot : menu.slots) if (slot.isActive() && isHovering(slot.x,slot.y,16,16,x,y)) return slot;
        return null;
    }
    private void takePending() {
        Slot slot = pending;
        pending = null;
        if (slot != null && menu.getCarried().isEmpty() && menu.canOpen(slot, minecraft.player)
            && ItemStack.matches(clickedStack, slot.getItem())) slotClicked(slot, slot.index, 0, ClickType.PICKUP);
        clickedStack = ItemStack.EMPTY;
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (panes.click(x,y,button)) { pending=null; eatRelease=true; return true; }
        Slot target = slotAt(x,y);
        long now = Util.getMillis();
        boolean plain = button == 0 && !hasShiftDown() && !hasControlDown() && !hasAltDown();
        if (plain && target != null && pending == target && now-firstClick < 250 && menu.getCarried().isEmpty()
            && ItemStack.matches(clickedStack, target.getItem()) && menu.canOpen(target, minecraft.player)) {
            pending = null;
            clickedStack = ItemStack.EMPTY;
            eatRelease = true;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GearMenu.openButton(target));
            return true;
        }
        takePending();
        if (plain && menu.getCarried().isEmpty() && menu.canOpen(target, minecraft.player)) {
            pending = target;
            clickedStack = target.getItem().copy();
            firstClick = now;
            eatRelease = true;
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public void mouseMoved(double x, double y) {
        if (pending != null && slotAt(x,y) != pending) takePending();
        super.mouseMoved(x,y);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button==0 && panes.drag(x,y)) return true;
        if (pending != null && slotAt(x,y) != pending) takePending();
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button==0 && panes.release()) { eatRelease=false; return true; }
        if (button == 0 && eatRelease) { eatRelease = false; return true; }
        return super.mouseReleased(x,y,button);
    }
    @Override protected void containerTick() {
        super.containerTick();
        if (pending != null && Util.getMillis()-firstClick >= 250) takePending();
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (FieldClient.KEY_OPEN_LOADOUT.matches(key, scan) && !hasAltDown()) {
            pending = null;
            while (FieldClient.KEY_OPEN_LOADOUT.consumeClick()) {}
            onClose();
            return true;
        }
        if (!FieldClient.KEY_QUICK_MED.isUnbound()
            && FieldClient.KEY_QUICK_MED.getKey().equals(minecraft.options.keyInventory.getKey())
            && minecraft.options.keyInventory.matches(key, scan)) {
            return true;
        }
        if (key==org.lwjgl.glfw.GLFW.GLFW_KEY_R && !hasControlDown() && !hasAltDown()) {
            Slot target=pending!=null ? pending : hoveredSlot;
            boolean carrying=dev.momo.fieldkit.ItemProfile.large(menu.getCarried());
            if (carrying || menu.getCarried().isEmpty() && target!=null && dev.momo.fieldkit.ItemProfile.large(target.getItem())) {
                pending=null;
                int index=carrying ? -1 : target.index;
                menu.rotate(minecraft.player,index);
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,GearMenu.rotateButton(index));
                return true;
            }
        }
        pending = null;
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose() { if (!panes.closeTop()) super.onClose(); }
}
