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
    private int hover=-1;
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
        int dx=(int)Math.floor(x)-(width/2-48),dy=(int)Math.floor(y)-(height/2-28);
        return dx>=0 && dx<96 && dy>=0 && dy<56 ? dx/48+2*(dy/28) : -1;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        int h=hit(mx,my);
        if(h!=hover){hover=h;if(!loading)trigger("med_hover_"+(h+1));}
        targetX=Math.clamp((mx-width*.5f)/width*6,-3,3);targetY=Math.clamp((my-height*.5f)/height*6,-3,3);
        if(!loading)return;
        var stacks=MedicalActions.contents(hand());
        int x=width/2-48,y=height/2-28;
        g.drawCenteredString(font,title,width/2,y-16,0xffeeeeea);
        for(int i=0;i<4;i++){
            int left=x+i%2*48,top=y+i/2*28;
            g.fill(left,top,left+46,top+26,0xc6323734);
            if(h==i)g.renderOutline(left,top,46,26,0xbfe5edda);
            if(!stacks.get(i).isEmpty())g.renderItem(stacks.get(i),left+3,top+4);
            g.drawString(font,MedicalActions.doses(stacks.get(i))+"/6",left+22,top+9,0xffe9ebcf,true);
        }
        g.drawCenteredString(font,Component.translatable("medical.fieldkit.swap"),width/2,y+62,0xffd6dfd4);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        int i=hit(x,y);
        if(button==0 && i>=0){send(loading?MedicalActions.SWAP:MedicalActions.PICK,i,session);return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(loading && com.tacz.guns.client.input.ReloadKey.RELOAD_KEY.matches(key,scan)){
            send(MedicalActions.REFILL,-1,session);
            return true;
        }
        if(!loading && InspectKey.INSPECT_KEY.matches(key,scan)){trigger("inspect");return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose(){send(MedicalActions.CANCEL,-1,session);super.onClose();}
}
