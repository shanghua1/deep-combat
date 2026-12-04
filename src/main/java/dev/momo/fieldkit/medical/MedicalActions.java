package dev.momo.fieldkit.medical;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.FieldSounds;
import dev.momo.fieldkit.skill.Skill;
import dev.momo.fieldkit.skill.Training;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

public final class MedicalActions {
    public static final int OPENING=1, SELECT=2, GRAB=3, TREAT=4, CLOSING=5, RETURN=6, DISCARD=7, LOAD=8;
    public static final int BEGIN=0, PICK=1, CANCEL=2, REFILL=3, SWAP=4, REFIT=5, INSTALL=6, REMOVE=7;
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final class Session {
        final ItemStack stack;
        final boolean experienced;
        final int id, handSlot, speedBonus;
        int phase, ticks, slot;
        net.minecraft.core.BlockPos bench;
        Session(ServerPlayer p,ItemStack stack) {
            this.stack=stack;
            int level=Training.level(p, Skill.CARE);
            experienced=level >= Training.PRACTICED_LEVEL;
            speedBonus=Training.noviceSpeedPermille(level);
            this.id=1+p.getRandom().nextInt(Integer.MAX_VALUE-1); handSlot=p.getInventory().selected;
        }
        int actionTicks(int noviceTicks, int practicedTicks) {
            return experienced ? practicedTicks : Math.ceilDiv(noviceTicks * 1000, 1000 + speedBonus);
        }
    }
    public record Command(int action,int slot,int session) implements CustomPacketPayload {
        public static final Type<Command> TYPE=new Type<>(FieldKit.id("medical"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Command> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Command::action,ByteBufCodecs.VAR_INT,Command::slot,ByteBufCodecs.VAR_INT,Command::session,Command::new);
        @Override public Type<Command> type(){return TYPE;}
    }
    public static CompoundTag tag(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    private static void put(ItemStack s,String name,int value){CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putInt(name,value));}
    public static int doses(ItemStack stack){
        if(!(stack.getItem() instanceof MedicalItem m) || m.kit) return 0;
        var n=tag(stack);return n.contains("med_doses")?Math.clamp(n.getInt("med_doses"),0,m.medicine.doses):m.medicine.doses;
    }
    public static NonNullList<ItemStack> contents(ItemStack kit){
        var slots=NonNullList.withSize(4,ItemStack.EMPTY);
        kit.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(slots);
        return slots;
    }
    private static void save(ItemStack kit,NonNullList<ItemStack> slots){
        kit.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(slots));
        CustomData.update(DataComponents.CUSTOM_DATA,kit,t->{for(int i=0;i<4;i++){var dose=slots.get(i);t.putInt("med_count"+i,doses(dose));t.putString("med_kind"+i,dose.getItem() instanceof MedicalItem item && !item.kit ? item.medicine.id : "");}});
    }
    public static int total(ItemStack stack){
        return stack.getItem() instanceof MedicalItem m && m.kit ? contents(stack).stream().mapToInt(MedicalActions::doses).sum():doses(stack);
    }
    public static int occupied(ItemStack kit) {
        return (int) contents(kit).stream().filter(stack -> !stack.isEmpty()).count();
    }
    public static boolean isBench(net.minecraft.world.level.block.Block block) {
        return block instanceof com.tacz.guns.block.AbstractGunSmithTableBlock || block == FieldKit.ARMORY.bench().get();
    }
    public static void atBench(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if(e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND ||
            !(e.getItemStack().getItem() instanceof MedicalItem item) || !item.kit ||
            !isBench(e.getLevel().getBlockState(e.getPos()).getBlock())) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if(e.getEntity() instanceof ServerPlayer p && !sessions.containsKey(p) && !p.isSpectator()
            && p.containerMenu==p.inventoryMenu && p.canInteractWithBlock(e.getPos(),0)) {
            var s=new Session(p,p.getMainHandItem());
            s.bench=e.getPos().immutable();
            sessions.put(p,s);
            put(s.stack,"med_session",s.id);
            phase(p,s,LOAD,Integer.MAX_VALUE);
        }
    }
    private static boolean atBench(ServerPlayer p,Session s) {
        return s.bench!=null && p.canInteractWithBlock(s.bench,0) &&
            isBench(p.level().getBlockState(s.bench).getBlock());
    }
    public static void start(ServerPlayer p){
        var stack=p.getMainHandItem();
        if(!(stack.getItem() instanceof MedicalItem m) || p.isSpectator() || !p.isAlive() || sessions.containsKey(p) || p.containerMenu!=p.inventoryMenu) return;
        if(!m.kit && doses(stack)==0)return;
        var s=new Session(p,stack);sessions.put(p,s);
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.putInt("med_session",s.id);t.putBoolean("med_veteran",s.experienced);t.putInt("med_speed_bonus",s.speedBonus);});
        phase(p,s,m.kit?OPENING:TREAT,m.kit?s.actionTicks(49,25):s.actionTicks(m.medicine.standalone,m.medicine.skilledStandalone));
    }
    private static void phase(ServerPlayer p,Session s,int phase,int ticks){
        s.phase=phase;s.ticks=ticks;put(s.stack,"med_phase",phase);
        switch(phase){
            case OPENING -> FieldSounds.play(p,FieldSounds.IFAK_ZIP_OPEN.get(),0.75f,1f);
            case CLOSING -> FieldSounds.play(p,FieldSounds.IFAK_ZIP_CLOSE.get(),0.75f,1f);
            case GRAB -> FieldSounds.play(p,FieldSounds.MEDICAL_GRAB.get(),0.7f,1f);
            case TREAT -> {
                if(s.stack.getItem() instanceof MedicalItem item) {
                    var med=item.kit ? ((MedicalItem)contents(s.stack).get(s.slot).getItem()).medicine : item.medicine;
                    if(med!=null) FieldSounds.play(p, switch(med) {
                        case PAINKILLERS -> FieldSounds.PILLS_POP.get();
                        case BANDAGE -> FieldSounds.BANDAGE_WRAP.get();
                        case ADRENALINE, MORPHINE, BLOOD -> FieldSounds.INJECTOR_USE.get();
                    }, 0.85f, 1f);
                }
            }
        }
    }
    private static void end(ServerPlayer p){
        var s=sessions.remove(p);
        if(s!=null && s.phase==DISCARD) clearEmpty(s);
        if(s!=null) CustomData.update(DataComponents.CUSTOM_DATA,s.stack,t->{t.remove("med_phase");t.remove("med_session");t.remove("med_slot");t.remove("med_speed_bonus");});
    }
    private static void clearEmpty(Session s) {
        if(((MedicalItem)s.stack.getItem()).kit) {
            var slots=contents(s.stack);
            if(doses(slots.get(s.slot))==0) {slots.set(s.slot,ItemStack.EMPTY);save(s.stack,slots);}
        } else if(doses(s.stack)==0) s.stack.shrink(1);
    }
    public static void clearStale(ServerPlayer p,ItemStack stack){
        if(!stack.has(DataComponents.CUSTOM_DATA))return;
        var s=sessions.get(p);
        if((s==null || s.stack!=stack) && tag(stack).contains("med_phase")) {
            if(tag(stack).getInt("med_phase")==DISCARD && stack.getItem() instanceof MedicalItem item) {
                if(item.kit) {
                    int slot=tag(stack).getInt("med_slot");
                    var slots=contents(stack);
                    if(slot>=0 && slot<4 && doses(slots.get(slot))==0){slots.set(slot,ItemStack.EMPTY);save(stack,slots);}
                } else if(doses(stack)==0)stack.shrink(1);
            }
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.remove("med_phase");t.remove("med_session");t.remove("med_slot");t.remove("med_speed_bonus");});
        }
    }
    public static void command(ServerPlayer p,Command msg){
        var stack=p.getMainHandItem();
        if(!(stack.getItem() instanceof MedicalItem m) || !p.isAlive() || p.isSpectator() || p.containerMenu!=p.inventoryMenu)return;
        var s=sessions.get(p);
        if(msg.action==REFIT){
            if(!m.kit || s!=null || m.hasAttachmentLock(stack))return;
            var refit=new Session(p,stack);
            sessions.put(p,refit);put(stack,"med_session",refit.id);phase(p,refit,LOAD,Integer.MAX_VALUE);
            return;
        }
        if(msg.action==BEGIN){start(p);return;}
        if(msg.action==CANCEL || msg.action==PICK){
            if(s==null || s.stack!=stack || s.id!=msg.session)return;
            if(msg.action==CANCEL){if(s.phase==SELECT)phase(p,s,CLOSING,31);else if(s.phase==LOAD)end(p);return;}
            if(s.phase!=SELECT || msg.slot<0 || msg.slot>=4 || doses(contents(stack).get(msg.slot))==0)return;
            s.slot=msg.slot;put(stack,"med_slot",s.slot);phase(p,s,GRAB,25);return;
        }
        if(!m.kit || s==null || s.stack!=stack || s.id!=msg.session || s.phase!=LOAD || (s.bench!=null && !atBench(p,s)))return;
        var slots=contents(stack);
        if(msg.action==INSTALL || msg.action==REMOVE){
            var inv=p.getInventory();
            int target=msg.action==REMOVE ? msg.slot : msg.slot/ inv.getContainerSize();
            if(msg.slot<0 || target>=slots.size())return;
            var old=slots.get(target);
            if(msg.action==REMOVE){
                if(old.isEmpty())return;
                slots.set(target,ItemStack.EMPTY);save(stack,slots);inv.placeItemBackInInventory(old);
            }else{
                int source=msg.slot % inv.getContainerSize();
                if(doses(inv.getItem(source))<=0)return;
                slots.set(target,inv.removeItem(source,1));save(stack,slots);
                if(!old.isEmpty())inv.placeItemBackInInventory(old);
            }
            return;
        }
        int target=msg.action==REFILL ? slots.indexOf(ItemStack.EMPTY) : msg.slot;
        if(target<0 || target>=4 || (msg.action!=SWAP && msg.action!=REFILL))return;
        var inv=p.getInventory();var old=slots.get(target);
        if(!old.isEmpty()){
            if(msg.action!=SWAP)return;
            slots.set(target,ItemStack.EMPTY);save(stack,slots);
            inv.placeItemBackInInventory(old);return;
        }
        for(int i=0;i<inv.getContainerSize();i++){
            var medicine=inv.getItem(i);
            if(doses(medicine)>0){slots.set(target,inv.removeItem(i,1));save(stack,slots);return;}
        }
    }
    public static void tick(ServerPlayer p){
        Medicine.tick(p);
        var s=sessions.get(p);if(s==null)return;
        if(!p.isAlive() || p.isSpectator() || p.getMainHandItem()!=s.stack || p.getInventory().selected!=s.handSlot || p.containerMenu!=p.inventoryMenu){end(p);return;}
        if(s.phase==LOAD){if(s.bench!=null && !atBench(p,s))end(p);return;}
        if(--s.ticks>0)return;
        var m=(MedicalItem)s.stack.getItem();
        switch(s.phase){
            case OPENING -> phase(p,s,SELECT,1200);
            case GRAB -> {
                var med=((MedicalItem)contents(s.stack).get(s.slot).getItem()).medicine;
                phase(p,s,TREAT,s.actionTicks(med.container,med.skilledContainer));
            }
            case TREAT -> {
                var slots=m.kit?contents(s.stack):null;
                var dose=m.kit?slots.get(s.slot):s.stack;
                int n=doses(dose);
                if(n>0){
                    put(dose,"med_doses",n-1);
                    if(m.kit)save(s.stack,slots);
                    ((MedicalItem)dose.getItem()).medicine.apply(p);
                    Training.completedTreatment(p);
                }
                if(n==1)phase(p,s,DISCARD,23);
                else if(m.kit)phase(p,s,RETURN,21);
                else end(p);
            }
            case DISCARD -> {
                if(m.kit){clearEmpty(s);phase(p,s,CLOSING,31);}
                else end(p);
            }
            case SELECT,RETURN -> phase(p,s,CLOSING,31);
            default -> end(p);
        }
    }
    public static void logout(ServerPlayer p){end(p);}
    private MedicalActions(){}
}
