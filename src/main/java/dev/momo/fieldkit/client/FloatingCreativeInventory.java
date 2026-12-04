package dev.momo.fieldkit.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import dev.momo.fieldkit.menu.CreativeCursor;

public final class FloatingCreativeInventory extends CreativeModeInventoryScreen {
    private final FieldScreen owner;
    private boolean dragging;
    private int grabX,grabY;
    private int header(){return topPos-64;}

    static FloatingCreativeInventory open(FieldScreen owner,Minecraft mc){
        var previous=mc.player.containerMenu;
        try {
            var palette=new FloatingCreativeInventory(owner,mc);
            palette.init(mc,owner.width,owner.height);
            palette.menu.setCarried(previous.getCarried().copy());
            palette.move(owner.getGuiLeft()+100,owner.getGuiTop()+82);
            return palette;
        } finally {mc.player.containerMenu=previous;}
    }
    private FloatingCreativeInventory(FieldScreen owner,Minecraft mc){
        super(mc.player,mc.player.connection.enabledFeatures(),mc.options.operatorItemsTab().get());
        this.owner=owner;
    }
    private void move(int x,int y){
        int nx=Mth.clamp(x,0,Math.max(0,width-imageWidth));
        int ny=Mth.clamp(y,64,Math.max(64,height-imageHeight-30));
        for(var child:children())if(child instanceof AbstractWidget widget)
            widget.setPosition(widget.getX()+nx-leftPos,widget.getY()+ny-topPos);
        leftPos=nx;topPos=ny;
    }
    Rect2i bounds(){return new Rect2i(leftPos,header(),imageWidth,64+imageHeight+30);}
    boolean contains(double x,double y){return bounds().contains((int)Math.floor(x),(int)Math.floor(y));}
    boolean draggingWindow(){return dragging;}
    void syncFromOwner(){menu.setCarried(owner.getMenu().getCarried().copy());}
    void syncCursor(){
        var carried=menu.getCarried();
        if(!ItemStack.matches(owner.getMenu().getCarried(),carried)){
            owner.getMenu().setCarried(carried.copy());
            PacketDistributor.sendToServer(new CreativeCursor(owner.getMenu().containerId,carried.copy()));
        }
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float partial){renderBg(g,partial,x,y);}
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        super.render(g,x,y,partial);
        int y0=header();
        g.fill(leftPos,y0,leftPos+imageWidth,y0+13,0xff393936);
        g.fill(leftPos+1,y0+1,leftPos+imageWidth-1,y0+2,0xffa5a69b);
        g.drawString(font,Component.translatable("screen.fieldkit.creative_palette"),leftPos+5,y0+3,0xfff3f1e9,false);
        g.drawString(font,"×",leftPos+imageWidth-10,y0+3,0xffffffff,false);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(y>=header() && y<header()+13 && button==0){
            if(x>=leftPos+imageWidth-16)owner.closeCreative();
            else {dragging=true;grabX=(int)x-leftPos;grabY=(int)y-topPos;}
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(dragging){move((int)x-grabX,(int)y-grabY);return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(dragging){dragging=false;return true;}
        return super.mouseReleased(x,y,button);
    }
    @Override public void onClose(){owner.closeCreative();}
}
