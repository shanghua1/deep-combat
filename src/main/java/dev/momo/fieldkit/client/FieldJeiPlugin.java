package dev.momo.fieldkit.client;

import dev.momo.fieldkit.FieldKit;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class FieldJeiPlugin implements IModPlugin {
    @Override public ResourceLocation getPluginUid(){return FieldKit.id("loadout");}
    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration){
        registration.addGuiScreenHandler(FieldScreen.class,FieldJeiPlugin::occupiedBounds);
        registration.addGuiScreenHandler(GroundGearScreen.class,FieldJeiPlugin::occupiedBounds);
        registration.addGuiContainerHandler(FieldScreen.class,new IGuiContainerHandler<FieldScreen>(){
            @Override public List<Rect2i> getGuiExtraAreas(FieldScreen screen){return screen.extraAreas();}
        });
        registration.addGuiContainerHandler(GroundGearScreen.class,new IGuiContainerHandler<GroundGearScreen>(){
            @Override public List<Rect2i> getGuiExtraAreas(GroundGearScreen screen){return screen.extraAreas();}
        });
    }
    private record Layout(Class<? extends net.minecraft.client.gui.screens.Screen> screenClass,int guiLeft,int guiTop,
            int guiXSize,int guiYSize,int screenWidth,int screenHeight) implements mezz.jei.api.gui.handlers.IGuiProperties {}

    private static Layout occupiedBounds(GearScreen<?> screen) {
        if(screen.width<=1 || screen.height<=1)return null;
        int left=screen.getGuiLeft(),top=screen.getGuiTop();
        int right=left+screen.getXSize(),bottom=top+screen.getYSize();
        for(var area:screen.extraAreas()){
            left=Math.min(left,area.getX());right=Math.max(right,area.getX()+area.getWidth());
            top=Math.min(top,area.getY());bottom=Math.max(bottom,area.getY()+area.getHeight());
        }
        return new Layout(screen.getClass(),left,top,right-left,bottom-top,screen.width,screen.height);
    }
}
