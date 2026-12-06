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
    private final int session;
    private static int dismissedRefit;
    static void dismissRefit(int session) { dismissedRefit = session; }
    private int hover=-1;
    @SubscribeEvent public static void refit(net.neoforged.neoforge.client.event.ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof com.tacz.guns.client.gui.GunRefitScreen
            && !(e.getNewScreen() instanceof TacticalRefitScreen) && kit()){
            e.setCanceled(true);
            send(MedicalActions.REFIT,0,0);
        }
    }
    private final org.joml.Matrix4f[] platePoses = new org.joml.Matrix4f[4];
    private final long[] projectedAt=new long[4];
    private final dev.momo.fieldkit.medical.Medicine[] projectedMedicine=new dev.momo.fieldkit.medical.Medicine[4];
    public static void capturePlate(int slot,org.joml.Matrix4f pose,dev.momo.fieldkit.medical.Medicine medicine) {
        if(slot<0 || slot>=4 || !(Minecraft.getInstance().screen instanceof MedicalScreen screen))return;
        var mvp=new org.joml.Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix())
            .mul(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix()).mul(pose);
        if(Math.abs(mvp.determinant())>1e-10f) {
            screen.platePoses[slot]=mvp;
            screen.projectedMedicine[slot]=medicine;
            screen.projectedAt[slot]=net.minecraft.Util.getMillis();
        }
    }
    private float targetX,targetY,tiltX,tiltY;
    private MedicalScreen(int session) {
        super(Component.translatable("medical.fieldkit.select"));
        this.session=session;
    }
    private static ItemStack hand(){var p=Minecraft.getInstance().player;return p==null?ItemStack.EMPTY:p.getMainHandItem();}
    private static boolean kit(){return hand().getItem() instanceof MedicalItem m && m.kit;}
    private static void send(int action,int slot,int session){PacketDistributor.sendToServer(new MedicalActions.Command(action,slot,session));}
    private static void trigger(String input){TimelessAPI.getGunDisplay(hand()).ifPresent(display->{
        var machine=display.getAnimationStateMachine();if(machine!=null)machine.trigger(input);
    });}
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void mouse(InputEvent.MouseButton.Pre e){
        var mc=Minecraft.getInstance();
        var stack=hand();
        boolean isMed = stack.getItem() instanceof MedicalItem;
        boolean isRation = stack.getItem() instanceof dev.momo.fieldkit.RationItem;
        if(mc.screen!=null || (!isMed && !isRation) || e.getAction()!=GLFW.GLFW_PRESS)return;
        boolean useKey = mc.options.keyUse.matchesMouse(e.getButton());
        boolean attackKey = mc.options.keyAttack.matchesMouse(e.getButton());
        if(!useKey && !attackKey) return;

        if(useKey && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
            && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && mc.level != null && mc.player != null) {
            // IFAK right-clicking a workbench opens IFAK refit
            if(kit() && !mc.player.isShiftKeyDown()
                && MedicalActions.isBench(mc.level.getBlockState(hit.getBlockPos()).getBlock())) return;
            // Backpack-style ground/table placement & stacking on normal Right-Click!
            if(dev.momo.fieldkit.ground.DisplayPropPlacement.canPlaceAt(mc.level, mc.player, hit, stack)) {
                e.setCanceled(true);
                PacketDistributor.sendToServer(new dev.momo.fieldkit.ground.DisplayPropPlacement.PlacePacket(
                    hit.getBlockPos(), hit.getDirection(), hit.getLocation()));
                return;
            }
            // Clicking a chest/door/workbench without sneaking preserves block interaction
            if(!mc.player.isShiftKeyDown()
                && dev.momo.fieldkit.ground.DisplayPropPlacement.isInteractiveBlock(mc.level, hit.getBlockPos(), mc.level.getBlockState(hit.getBlockPos()))) {
                return;
            }
        }

        e.setCanceled(true);
        if(isMed) send(MedicalActions.BEGIN,0,0);
        else PacketDistributor.sendToServer(dev.momo.fieldkit.RationActions.Start.INSTANCE);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        var stack=hand();
        var tag=MedicalActions.tag(stack);
        int phase = stack.getItem() instanceof MedicalItem ? tag.getInt("med_phase")
            : stack.getItem() instanceof dev.momo.fieldkit.RationItem ? tag.getInt("ration_phase") : 0;
        updateTreatmentView(mc,phase);
        if(kit() && mc.screen==null) {
            if (phase == MedicalActions.SELECT) mc.setScreen(new MedicalScreen(tag.getInt("med_session")));
            else if (phase == MedicalActions.LOAD && tag.getInt("med_session") != dismissedRefit)
                mc.setScreen(new MedicalRefitScreen(tag.getInt("med_session")));
        }
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void modelFov(ViewportEvent.ComputeFov e){
        if(!e.usedConfiguredFov()) {
            var stack = hand();
            if (stack.getItem() instanceof MedicalItem item) {
                int phase=MedicalActions.tag(stack).getInt("med_phase");
                e.setFOV(item.kit && (phase==0 || phase==MedicalActions.LOAD)?52:50);
            } else if (stack.getItem() instanceof dev.momo.fieldkit.RationItem) {
                e.setFOV(50);
            }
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
        if(Minecraft.getInstance().screen instanceof MedicalScreen s){
            s.tiltX+=(s.targetX-s.tiltX)*.12f;s.tiltY+=(s.targetY-s.tiltY)*.12f;
            e.setYaw(e.getYaw()+s.tiltX);e.setPitch(e.getPitch()+s.tiltY);
        }
    }
    @Override public void tick(){
        if(!kit() || MedicalActions.tag(hand()).getInt("med_phase")!=MedicalActions.SELECT || MedicalActions.tag(hand()).getInt("med_session")!=session)minecraft.setScreen(null);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    private int hit(double x,double y){
        var slots=MedicalActions.contents(hand());
        for(int i=0;i<4;i++){
            if(platePoses[i]==null || net.minecraft.Util.getMillis()-projectedAt[i]>250 || MedicalActions.doses(slots.get(i))==0)continue;
            var mvp = platePoses[i];
            if (mvp.m33() <= 0) continue;
            var inverse = new org.joml.Matrix4f(mvp).invert();
            // The perspective eye maps to clip (0, 0, z, 0) even when a hand shader rescales depth.
            var eye = inverse.transform(new org.joml.Vector4f(0, 0, 1, 0));
            if (!eye.isFinite() || eye.w == 0) continue;
            eye.div(eye.w);
            float u = (float)(2*x/width-1), v = (float)(1-2*y/height);
            float plateDepth = mvp.m32() / mvp.m33();
            var direction = inverse.transformProject(new org.joml.Vector3f(u, v, plateDepth))
                    .sub(eye.x, eye.y, eye.z);
            var type=projectedMedicine[i];
            boolean pills=type==dev.momo.fieldkit.medical.Medicine.PAINKILLERS;
            boolean roll=type==dev.momo.fieldkit.medical.Medicine.BANDAGE;
            float w=(pills?1.18f:roll?.84f:.50f)/16, h=(roll?1.05f:1.39f)/16, d=pills?.15f/16:w;
            if(org.joml.Intersectionf.testRayAab(eye.x,eye.y,eye.z,direction.x,direction.y,direction.z,
                -w,-h,-d,w,h,d))return i;
        }
        return -1;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        int h=hit(mx,my);
        if(h!=hover){hover=h;trigger("med_hover_"+(h+1));}
        targetX=Math.clamp((mx-width*.5f)/width*6,-3,3);targetY=Math.clamp((my-height*.5f)/height*6,-3,3);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        int i=hit(x,y);
        if(button==0 && i>=0){send(MedicalActions.PICK,i,session);return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(InspectKey.INSPECT_KEY.matches(key,scan)){trigger("inspect");return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose(){send(MedicalActions.CANCEL,-1,session);super.onClose();}
}
