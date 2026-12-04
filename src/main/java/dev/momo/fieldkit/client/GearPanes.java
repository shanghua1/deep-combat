package dev.momo.fieldkit.client;

import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.menu.GearCell;
import dev.momo.fieldkit.menu.GearMenu;
import dev.momo.fieldkit.menu.GearWindows;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;

/** Client-only positions and stacking order. All slots and the cursor belong to the one server menu. */
final class GearPanes {
    static final int HEADER=17;
    static final class Pane {
        final GearWindows.Window window;
        int x,y,width,height;
        long order;
        Pane(GearWindows.Window w) { window=w; }
        int contentX() { return x+(width-window.gear.gridWidth())/2; }
        int contentY() { return y+HEADER+4; }
    }
    private final GearScreen<?> screen;
    private final List<Pane> panes=new ArrayList<>();
    private Pane dragging;
    private double grabX,grabY;
    GearPanes(GearScreen<?> screen) { this.screen=screen; }
    private void sync() {
        panes.removeIf(p -> !p.window.active());
        for (var w:screen.getMenu().windows().all()) if (w.active()) {
            Pane pane=null;
            for (var p:panes) if (p.window==w) { pane=p; break; }
            if (pane==null) {
                pane=new Pane(w);
                pane.width=Math.max(w.gear.gridWidth()+16,Math.min(170,Math.max(92,Minecraft.getInstance().font.width(w.stack().getHoverName())+31)));
                pane.height=HEADER+10+w.gear.gridHeight();
                if (screen instanceof GroundGearScreen) {
                    if (panes.isEmpty()) {
                        pane.x = screen.getGuiLeft() + screen.getXSize() + 4;
                        pane.y = screen.getGuiTop();
                    } else if (panes.size() == 1) {
                        pane.x = screen.getGuiLeft() - pane.width - 4;
                        pane.y = screen.getGuiTop();
                    } else {
                        pane.x = screen.getGuiLeft() + 15 + panes.size() * 21;
                        pane.y = screen.getGuiTop() + 50 + panes.size() * 15;
                    }
                } else {
                    pane.x=screen.getGuiLeft()+15+panes.size()*21;
                    pane.y=screen.getGuiTop()+50+panes.size()*15;
                }
                panes.add(pane);
            }
            if (pane.order!=w.order) { pane.order=w.order; front(pane); }
            clamp(pane);
        }
    }
    private void front(Pane p) { panes.remove(p); panes.add(p); }
    private void clamp(Pane p) {
        p.x=Mth.clamp(p.x,2,Math.max(2,screen.width-p.width-2));
        p.y=Mth.clamp(p.y,2,Math.max(2,screen.height-p.height-2));
    }
    Pane at(double x,double y) {
        for (int i=panes.size()-1;i>=0;i--) {
            Pane p=panes.get(i);
            if (x>=p.x && x<p.x+p.width && y>=p.y && y<p.y+p.height) return p;
        }
        return null;
    }
    java.util.List<net.minecraft.client.renderer.Rect2i> bounds(){
        var result=new java.util.ArrayList<net.minecraft.client.renderer.Rect2i>();
        for(var p:panes)result.add(new net.minecraft.client.renderer.Rect2i(p.x,p.y,p.width,p.height));
        return result;
    }
    void update() { sync(); }
    int layerZ() { return 220*panes.size(); }
    boolean closeTop() {
        if (panes.isEmpty()) return false;
        close(panes.getLast()); return true;
    }
    private void close(Pane p) {
        Minecraft.getInstance().gameMode.handleInventoryButtonClick(screen.getMenu().containerId,GearMenu.closeButton(p.window.id));
    }
    boolean click(double x,double y,int button) {
        sync();
        Pane p=at(x,y);
        if (p==null) return false;
        front(p);
        if (button!=0 || y>=p.y+HEADER) return false;
        if (x>=p.x+p.width-17) close(p);
        else { dragging=p; grabX=x-p.x; grabY=y-p.y; }
        return true;
    }
    boolean drag(double x,double y) {
        if (dragging==null || !dragging.window.active()) return false;
        dragging.x=(int)Math.round(x-grabX); dragging.y=(int)Math.round(y-grabY);
        clamp(dragging); return true;
    }
    boolean release() { boolean grabbed=dragging!=null; dragging=null; return grabbed; }
    boolean hit(Pane p,int slotX,int slotY,double mx,double my) {
        if (slotX<GearWindows.SLOT_X || (slotX-GearWindows.SLOT_X)/GearWindows.STRIDE != p.window.id) return false;
        Slot slot=p.window.cellAt(slotX, slotY);
        if (!(slot instanceof GearCell cell) || !cell.isActive()) return false;
        var span=cell.visibleSize();
        int left=p.contentX()+p.window.localX(slot)-1, top=p.contentY()+slot.y-1;
        return mx>=left && mx<left+span.columns()*18 && my>=top && my<top+span.rows()*18;
    }
    void draw(GuiGraphics g,int mx,int my,Slot hovered) {
        sync();
        var font=Minecraft.getInstance().font;
        for (int i=0;i<panes.size();i++) {
            Pane p=panes.get(i);
            g.flush();
            com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            g.pose().pushPose();
            g.pose().translate(-screen.getGuiLeft(),-screen.getGuiTop(),220*(i+1));
            GridPainter.panel(g,p.x,p.y,p.width,p.height);
            g.fill(p.x+3,p.y+3,p.x+p.width-3,p.y+HEADER,0xff394039);
            var title=p.window.stack().getHoverName();
            if (font.width(title)>p.width-25) title=net.minecraft.network.chat.Component.literal(font.plainSubstrByWidth(title.getString(),p.width-32)+"…");
            g.drawString(font,title,p.x+7,p.y+5,0xfff5f2e7,false);
            int closeX=p.x+p.width-11,closeY=p.y+9;
            int color=mx>=closeX-6 && mx<closeX+7 && my>=p.y+3 && my<p.y+HEADER ? 0xffffc696 : 0xffdddacc;
            for (int j=-2;j<=2;j++) {
                g.fill(closeX+j,closeY+j,closeX+j+1,closeY+j+1,color);
                g.fill(closeX+j,closeY-j,closeX+j+1,closeY-j+1,color);
            }
            for (var group:p.window.gear.compartments()) GridPainter.draw(g,group.moved(p.contentX(),p.contentY()));
            for (int n=0;n<p.window.gear.capacity();n++) {
                var cell=(GearCell)screen.getMenu().getSlot(p.window.first+n);
                if (!cell.isActive()) continue;
                int x=p.contentX()+p.window.localX(cell), y=p.contentY()+cell.y;
                var span=cell.visibleSize();
                if (span.columns()>1 || span.rows()>1)
                    GridPainter.gear(g,cell.getItem(),x-1,y-1,span.columns()*18,span.rows()*18);
                else if (cell.hasItem()) {
                    GridPainter.quality(g,cell.getItem(),x,y,16);
                    g.renderItem(cell.getItem(),x,y);
                    g.renderItemDecorations(font,cell.getItem(),x,y);
                }
                if (cell==hovered) GridPainter.highlight(g,cell,screen.getMenu().getCarried(),x,y,18);
            }
            g.flush(); g.pose().popPose();
        }
        if (!panes.isEmpty()) com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }
}
