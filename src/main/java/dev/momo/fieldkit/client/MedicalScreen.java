package dev.momo.fieldkit.client;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.input.InspectKey;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=FieldKit.ID,value=Dist.CLIENT)
public final class MedicalScreen extends Screen {
    private final boolean loading;
    private final int session;
    private int hover=-1, selected, page;
    @SubscribeEvent public static void refit(net.neoforged.neoforge.client.event.ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof com.tacz.guns.client.gui.GunRefitScreen && kit()){
            e.setCanceled(true);
            send(MedicalActions.REFIT,0,0);
        }
    }
    private java.util.List<Integer> candidates(){
        var inv=minecraft.player.getInventory();
        var choices=new java.util.ArrayList<Integer>();
        for(int i=0;i<inv.getContainerSize();i++)if(MedicalActions.doses(inv.getItem(i))>0)choices.add(i);
        return choices;
    }
    private int choiceAt(double mx,double my){
        int x=(int)Math.floor(mx)-(width/2-90),y=(int)Math.floor(my)-(height/2+32);
        return x>=0 && x<180 && y>=0 && y<20 ? page*9+x/20 : -1;
    }
    private final org.joml.Matrix4f[] platePoses = new org.joml.Matrix4f[4];
    private final long[] projectedAt=new long[4];
    public static void capturePlate(int slot,org.joml.Matrix4f pose) {
        if(slot<0 || slot>=4 || !(Minecraft.getInstance().screen instanceof MedicalScreen screen) || screen.loading)return;
        var mvp=new org.joml.Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix())
            .mul(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix()).mul(pose);
        if(Math.abs(mvp.determinant())>1e-10f) {
            screen.platePoses[slot]=mvp;
            screen.projectedAt[slot]=net.minecraft.Util.getMillis();
        }
    }
    private float targetX,targetY,tiltX,tiltY;
    private MedicalScreen(boolean loading,int session){
        super(Component.translatable(loading?"medical.fieldkit.load":"medical.fieldkit.select"));this.loading=loading;this.session=session;
    }
    private static ItemStack hand(){var p=Minecraft.getInstance().player;return p==null?ItemStack.EMPTY:p.getMainHandItem();}
    private static boolean kit(){return hand().getItem() instanceof MedicalItem m && m.kit;}
    private static void send(int action,int slot,int session){PacketDistributor.sendToServer(new MedicalActions.Command(action,slot,session));}
    private static void trigger(String input){TimelessAPI.getGunDisplay(hand()).ifPresent(display->{
        var machine=display.getAnimationStateMachine();if(machine!=null)machine.trigger(input);
    });}
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre e){
        var mc=Minecraft.getInstance();
        if(mc.screen!=null || !(hand().getItem() instanceof MedicalItem) || e.getAction()!=GLFW.GLFW_PRESS)return;
        if(mc.options.keyUse.matchesMouse(e.getButton()) || mc.options.keyAttack.matchesMouse(e.getButton())){
            if(kit() && mc.options.keyUse.matchesMouse(e.getButton()) && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof com.tacz.guns.block.AbstractGunSmithTableBlock)return;
            e.setCanceled(true);send(MedicalActions.BEGIN,0,0);
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        var stack=hand();
        var tag=MedicalActions.tag(stack);
        int phase=stack.getItem() instanceof MedicalItem ? tag.getInt("med_phase") : 0;
        updateTreatmentView(mc,phase);
        if(kit() && mc.screen==null) {
            if(phase==MedicalActions.SELECT || phase==MedicalActions.LOAD)
                mc.setScreen(new MedicalScreen(phase==MedicalActions.LOAD,tag.getInt("med_session")));
        }
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void modelFov(ViewportEvent.ComputeFov e){
        if(!e.usedConfiguredFov() && hand().getItem() instanceof MedicalItem item) {
            int phase=MedicalActions.tag(hand()).getInt("med_phase");
            e.setFOV(item.kit && (phase==0 || phase==MedicalActions.LOAD)?52:50);
        }
    }
    private static net.minecraft.client.CameraType savedCamera;
    private static boolean savedHideGui;
    private static void updateTreatmentView(Minecraft mc,int phase) {
        if(phase!=0 && phase!=MedicalActions.LOAD && savedCamera==null) {
            savedCamera=mc.options.getCameraType();
            savedHideGui=mc.options.hideGui;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.hideGui=false;
        } else if((phase==0 || phase==MedicalActions.LOAD) && savedCamera!=null) {
            mc.options.setCameraType(savedCamera);
            mc.options.hideGui=savedHideGui;
            savedCamera=null;
        }
    }
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
        if(Minecraft.getInstance().screen instanceof MedicalScreen s && !s.loading){
            s.tiltX+=(s.targetX-s.tiltX)*.12f;s.tiltY+=(s.targetY-s.tiltY)*.12f;
            e.setYaw(e.getYaw()+s.tiltX);e.setPitch(e.getPitch()+s.tiltY);
        }
    }
    @Override public void tick(){
        if(!kit() || MedicalActions.tag(hand()).getInt("med_phase")!=(loading?MedicalActions.LOAD:MedicalActions.SELECT) || MedicalActions.tag(hand()).getInt("med_session")!=session)minecraft.setScreen(null);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    private int hit(double x,double y){
        if(!loading) {
            var slots=MedicalActions.contents(hand());
            for(int i=0;i<4;i++){
                if(platePoses[i]==null || net.minecraft.Util.getMillis()-projectedAt[i]>250 || MedicalActions.doses(slots.get(i))==0)continue;
                var inv=new org.joml.Matrix4f(platePoses[i]).invert();
                float u=(float)(2*x/width-1), v=(float)(1-2*y/height);
                var near=inv.transformProject(new org.joml.Vector3f(u,v,-1));
                var direction=inv.transformProject(new org.joml.Vector3f(u,v,.9f)).sub(near);
                if(org.joml.Intersectionf.testRayAab(near.x,near.y,near.z,direction.x,direction.y,direction.z,
                    -1.18f/16,-1.39f/16,-.15f/16,1.18f/16,1.39f/16,.15f/16))return i;
            }
            return -1;
        }
        int dx=(int)Math.floor(x)-(width/2-90),dy=(int)Math.floor(y)-(height/2-28);
        return dx>=0 && dx<180 && dy>=0 && dy<56 ? dx/90+2*(dy/28) : -1;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        int h=hit(mx,my);
        if(h!=hover){hover=h;if(!loading)trigger("med_hover_"+(h+1));}
        targetX=Math.clamp((mx-width*.5f)/width*6,-3,3);targetY=Math.clamp((my-height*.5f)/height*6,-3,3);
        if(!loading)return;
        var stacks=MedicalActions.contents(hand());
        int x=width/2-90,y=height/2-28;
        g.drawCenteredString(font,title,width/2,y-16,0xffeeeeea);
        for(int i=0;i<4;i++){
            int left=x+i%2*90,top=y+i/2*28;
            g.fill(left,top,left+88,top+26,0xc6323734);
            if(h==i || selected==i)g.renderOutline(left,top,88,26,0xbfe5edda);
            if(!stacks.get(i).isEmpty())g.renderItem(stacks.get(i),left+3,top+4);
            g.drawString(font,Component.translatable("medical.fieldkit.slot"),left+23,top+3,0xffffffff,true);
            if(!stacks.get(i).isEmpty()) g.drawString(font,stacks.get(i).getHoverName(),left+23,top+14,0xffe9ebcf,true);
        }
        var choices=candidates();
        page=Math.clamp(page,0,Math.max(0,(choices.size()-1)/9));
        for(int j=0;j<9 && page*9+j<choices.size();j++){
            var drug=minecraft.player.getInventory().getItem(choices.get(page*9+j));
            int left=x+j*20,top=height/2+32;
            g.fill(left,top,left+19,top+19,0xc6323734);g.renderItem(drug,left+1,top+1);
        }
        if(choices.size()>9)g.drawCenteredString(font,(page+1)+"/"+((choices.size()+8)/9),width/2,height/2+55,0xffffffff);
        int candidate=choiceAt(mx,my);
        var shown=candidate>=0 && candidate<choices.size()?minecraft.player.getInventory().getItem(choices.get(candidate)):h>=0?stacks.get(h):ItemStack.EMPTY;
        if(!shown.isEmpty())g.renderComponentTooltip(font,java.util.List.of(shown.getHoverName(),Component.literal(MedicalActions.doses(shown)+"/6")),mx,my);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        int i=hit(x,y);
        if(loading){
            if(i>=0 && (button==0 || button==1)){
                selected=i;
                if(button==1)send(MedicalActions.REMOVE,i,session);
                return true;
            }
            int index=choiceAt(x,y);var choices=candidates();
            if(button==0 && index>=0 && index<choices.size()){
                send(MedicalActions.INSTALL,selected*minecraft.player.getInventory().getContainerSize()+choices.get(index),session);
                return true;
            }
        }else if(button==0 && i>=0){send(MedicalActions.PICK,i,session);return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(loading && vertical!=0){page=Math.clamp(page+(vertical<0?1:-1),0,Math.max(0,(candidates().size()-1)/9));return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(loading && com.tacz.guns.client.input.RefitKey.REFIT_KEY.matches(key,scan)){onClose();return true;}
        if(loading && com.tacz.guns.client.input.ReloadKey.RELOAD_KEY.matches(key,scan)){
            send(MedicalActions.REFILL,-1,session);
            return true;
        }
        if(!loading && InspectKey.INSPECT_KEY.matches(key,scan)){trigger("inspect");return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose(){send(MedicalActions.CANCEL,-1,session);super.onClose();}
}
