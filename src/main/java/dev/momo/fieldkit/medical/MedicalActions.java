package dev.momo.fieldkit.medical;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.menu.GearContents;
import dev.momo.fieldkit.menu.GearGrid;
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
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

public final class MedicalActions {
    public static final int OPENING=1, SELECT=2, GRAB=3, TREAT=4, CLOSING=5, RETURN=6, DISCARD=7, LOAD=8;
    public static final int BEGIN=0, PICK=1, CANCEL=2, REFILL=3, SWAP=4, REFIT=5, INSTALL=6, REMOVE=7;
    public static final int SOURCE_HOTBAR = 0, SOURCE_POCKET = 1, SOURCE_RIG = 2;

    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final class Session {
        final ItemStack stack;
        final boolean experienced;
        final int id, handSlot, speedBonus;
        int phase, ticks, slot;
        net.minecraft.core.BlockPos bench;
        // Quick-heal return bookkeeping: restores stashed weapon & returns medical item to Pocket/Rig/Hotbar
        int restoreSelected = -1;
        int returnSource = -1;
        int returnSlot = -1;
        ItemStack stashedWeapon = ItemStack.EMPTY;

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
    public record QuickUse(int sourceKind, int slotIndex) implements CustomPacketPayload {
        public static final Type<QuickUse> TYPE = new Type<>(FieldKit.id("quick_medical"));
        public static final StreamCodec<RegistryFriendlyByteBuf, QuickUse> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QuickUse::sourceKind, ByteBufCodecs.VAR_INT, QuickUse::slotIndex, QuickUse::new);
        @Override public Type<QuickUse> type() { return TYPE; }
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
    public static boolean isUsableMedical(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof MedicalItem m)) return false;
        return m.kit ? total(stack) > 0 : doses(stack) > 0;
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
            phase(s,LOAD,Integer.MAX_VALUE);
        }
    }
    private static boolean atBench(ServerPlayer p,Session s) {
        return s.bench!=null && p.canInteractWithBlock(s.bench,0) &&
            isBench(p.level().getBlockState(s.bench).getBlock());
    }

    /** Triggers full first-person medical animation directly from Hotbar, Pockets, or Equipped Chest Rig / Storage Vest. */
    public static void quickUse(ServerPlayer p, QuickUse msg) {
        if (!p.isAlive() || p.isSpectator() || sessions.containsKey(p) || p.containerMenu != p.inventoryMenu) return;
        var inv = p.getInventory();
        int prevSelected = inv.selected;

        if (msg.sourceKind == SOURCE_HOTBAR) {
            int slot = msg.slotIndex;
            if (slot < 0 || slot >= GearGrid.HOTBAR_SIZE) return;
            ItemStack med = inv.getItem(slot);
            if (!isUsableMedical(med)) return;
            if (inv.selected != slot) {
                inv.selected = slot;
                p.connection.send(new ClientboundSetCarriedItemPacket(slot));
            }
            Session s = startInternal(p);
            if (s != null && prevSelected != slot) {
                s.restoreSelected = prevSelected;
            }
            return;
        }

        if (msg.sourceKind == SOURCE_POCKET) {
            int slot = msg.slotIndex;
            if (slot < GearGrid.HOTBAR_SIZE || slot >= GearGrid.PLAYER_SLOTS) return;
            ItemStack med = inv.getItem(slot);
            if (!isUsableMedical(med)) return;
            ItemStack taken = med.split(1);
            inv.setItem(slot, med);
            beginTemporaryHandUse(p, taken, SOURCE_POCKET, slot);
            return;
        }

        if (msg.sourceKind == SOURCE_RIG) {
            ItemStack rigHolder = activeRigHolder(p);
            if (rigHolder.isEmpty() || !(rigHolder.getItem() instanceof GearStorage storage)) return;
            int slot = msg.slotIndex;
            if (slot < 0 || slot >= storage.capacity()) return;
            GearContents contents = new GearContents(() -> rigHolder, storage);
            ItemStack med = contents.getItem(slot);
            if (!isUsableMedical(med)) return;
            ItemStack taken = med.split(1);
            contents.setItem(slot, med);
            saveRigHolder(p, rigHolder);
            beginTemporaryHandUse(p, taken, SOURCE_RIG, slot);
        }
    }

    private static void beginTemporaryHandUse(ServerPlayer p, ItemStack medStack, int originKind, int originSlot) {
        var inv = p.getInventory();
        int handSlot = GearGrid.sanitizeSelected(inv);
        ItemStack stashed = inv.getItem(handSlot).copy();
        inv.setItem(handSlot, medStack);
        Session s = startInternal(p);
        if (s != null) {
            s.stashedWeapon = stashed;
            s.returnSource = originKind;
            s.returnSlot = originSlot;
        } else {
            // Rollback if start failed
            inv.setItem(handSlot, stashed);
            returnItemToOrigin(p, medStack, originKind, originSlot);
        }
    }

    public static ItemStack activeRigHolder(net.minecraft.world.entity.player.Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (TacticalArmor.hasStorage(chest)) return chest;
        return p.getData(FieldKit.EQUIPMENT).getStackInSlot(0);
    }

    private static void saveRigHolder(ServerPlayer p, ItemStack rigHolder) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (TacticalArmor.hasStorage(chest)) {
            p.setItemSlot(EquipmentSlot.CHEST, rigHolder);
        } else {
            p.getData(FieldKit.EQUIPMENT).setStackInSlot(0, rigHolder);
        }
        p.getInventory().setChanged();
    }

    private static void returnItemToOrigin(ServerPlayer p, ItemStack returned, int originKind, int originSlot) {
        if (returned.isEmpty()) return;
        var inv = p.getInventory();
        if (originKind == SOURCE_POCKET && originSlot >= GearGrid.HOTBAR_SIZE && originSlot < GearGrid.PLAYER_SLOTS) {
            ItemStack cur = inv.getItem(originSlot);
            if (cur.isEmpty()) {
                inv.setItem(originSlot, returned);
                return;
            }
            if (ItemStack.isSameItemSameComponents(cur, returned) && cur.getCount() < cur.getMaxStackSize()) {
                cur.grow(returned.getCount());
                inv.setItem(originSlot, cur);
                return;
            }
        } else if (originKind == SOURCE_RIG) {
            ItemStack rigHolder = activeRigHolder(p);
            if (!rigHolder.isEmpty() && rigHolder.getItem() instanceof GearStorage storage && originSlot >= 0 && originSlot < storage.capacity()) {
                GearContents contents = new GearContents(() -> rigHolder, storage);
                ItemStack cur = contents.getItem(originSlot);
                if (cur.isEmpty()) {
                    contents.setItem(originSlot, returned);
                    saveRigHolder(p, rigHolder);
                    return;
                }
                if (ItemStack.isSameItemSameComponents(cur, returned) && cur.getCount() < cur.getMaxStackSize()) {
                    cur.grow(returned.getCount());
                    contents.setItem(originSlot, cur);
                    saveRigHolder(p, rigHolder);
                    return;
                }
            }
        }
        // Fallback: safe return to inventory/equipped gear/ground
        int dest = GearGrid.pickupSlot(inv, returned);
        if (dest >= 0) inv.setItem(dest, returned);
        else if (!GearGrid.storeInEquipped(inv, returned) && !returned.isEmpty()) p.drop(returned, false);
    }

    public static void start(ServerPlayer p){
        startInternal(p);
    }

    private static Session startInternal(ServerPlayer p){
        var stack=p.getMainHandItem();
        if(!(stack.getItem() instanceof MedicalItem m) || p.isSpectator() || !p.isAlive() || sessions.containsKey(p) || p.containerMenu!=p.inventoryMenu) return null;
        if(!m.kit && doses(stack)==0) return null;
        var s=new Session(p,stack);sessions.put(p,s);
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.putInt("med_session",s.id);t.putBoolean("med_veteran",s.experienced);t.putInt("med_speed_bonus",s.speedBonus);});
        phase(s,m.kit?OPENING:TREAT,m.kit?s.actionTicks(49,25):s.actionTicks(m.medicine.standalone,m.medicine.skilledStandalone));
        return s;
    }

    private static void phase(Session s,int phase,int ticks){s.phase=phase;s.ticks=ticks;put(s.stack,"med_phase",phase);}
    private static void end(ServerPlayer p){
        var s=sessions.remove(p);
        if(s==null) return;
        if(s.phase==DISCARD) clearEmpty(s);
        CustomData.update(DataComponents.CUSTOM_DATA,s.stack,t->{t.remove("med_phase");t.remove("med_session");t.remove("med_slot");t.remove("med_speed_bonus");});
        // Restore stashed weapon and return medical item to Pocket/Rig cleanly
        if (s.returnSource >= 0) {
            var inv = p.getInventory();
            ItemStack remainingMed = inv.getItem(s.handSlot) == s.stack ? s.stack.copy() : ItemStack.EMPTY;
            inv.setItem(s.handSlot, ItemStack.EMPTY);
            // If player auto-picked up an item into a shadow cell of a multi-cell stashed weapon mid-heal, relocate it cleanly first
            if (!s.stashedWeapon.isEmpty() && !GearGrid.allows(inv, s.handSlot, s.stashedWeapon)) {
                relocateConflictingHotbarCells(p, s.handSlot, s.stashedWeapon);
            }
            inv.setItem(s.handSlot, s.stashedWeapon);
            if (!remainingMed.isEmpty()) {
                returnItemToOrigin(p, remainingMed, s.returnSource, s.returnSlot);
            }
            inv.setChanged();
        } else if (s.restoreSelected >= 0 && s.restoreSelected < GearGrid.HOTBAR_SIZE && p.getInventory().selected == s.handSlot) {
            p.getInventory().selected = s.restoreSelected;
            p.connection.send(new ClientboundSetCarriedItemPacket(s.restoreSelected));
        }
    }

    private static void relocateConflictingHotbarCells(ServerPlayer p, int anchorSlot, ItemStack incoming) {
        var inv = p.getInventory();
        for (int i = GearGrid.GOLDEN_SLOTS; i < GearGrid.HOTBAR_SIZE; i++) {
            if (i == anchorSlot) continue;
            ItemStack other = inv.getItem(i);
            if (other.isEmpty()) continue;
            inv.setItem(i, ItemStack.EMPTY);
            if (GearGrid.allows(inv, anchorSlot, incoming)) {
                // This cell was blocking; relocate 'other' after placing incoming or into another free slot
                int dest = GearGrid.pickupSlot(inv, other);
                if (dest >= 0 && dest != anchorSlot && dest != i) {
                    inv.setItem(dest, other);
                } else if (!GearGrid.storeInEquipped(inv, other) && !other.isEmpty()) {
                    p.drop(other, false);
                }
                if (GearGrid.allows(inv, anchorSlot, incoming)) return;
            } else {
                // Keep evicting until anchorSlot fits, temporarily holding 'other'
                int dest = GearGrid.pickupSlot(inv, other);
                if (dest >= 0 && dest != anchorSlot && dest != i) {
                    inv.setItem(dest, other);
                } else if (!GearGrid.storeInEquipped(inv, other) && !other.isEmpty()) {
                    p.drop(other, false);
                }
            }
        }
    }
    private static void clearEmpty(Session s) {
        if(((MedicalItem)s.stack.getItem()).kit) {
            var slots=contents(s.stack);
            if(doses(slots.get(s.slot))==0) {slots.set(s.slot,ItemStack.EMPTY);save(s.stack,slots);}
        } else if(doses(s.stack)==0) {
            s.stack.shrink(1);
            if (!s.stack.isEmpty()) put(s.stack, "med_doses", ((MedicalItem)s.stack.getItem()).medicine.doses);
        }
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
            sessions.put(p,refit);put(stack,"med_session",refit.id);phase(refit,LOAD,Integer.MAX_VALUE);
            return;
        }
        if(msg.action==BEGIN){start(p);return;}
        if(msg.action==CANCEL || msg.action==PICK){
            if(s==null || s.stack!=stack || s.id!=msg.session)return;
            if(msg.action==CANCEL){if(s.phase==SELECT)phase(s,CLOSING,31);else if(s.phase==LOAD)end(p);return;}
            if(s.phase!=SELECT || msg.slot<0 || msg.slot>=4 || doses(contents(stack).get(msg.slot))==0)return;
            s.slot=msg.slot;put(stack,"med_slot",s.slot);phase(s,GRAB,25);return;
        }
        if(!m.kit || s==null || s.stack!=stack || s.id!=msg.session || s.phase!=LOAD || (s.bench!=null && !atBench(p,s)))return;
        var slots=contents(stack);
        if(msg.action==INSTALL || msg.action==REMOVE){
            int stride = dev.momo.fieldkit.armor.RefitInventoryPool.TOKEN_STRIDE;
            int target=msg.action==REMOVE ? msg.slot : msg.slot / stride;
            if(msg.slot<0 || target>=slots.size())return;
            var old=slots.get(target);
            if(msg.action==REMOVE){
                if(old.isEmpty())return;
                slots.set(target,ItemStack.EMPTY);save(stack,slots);
                dev.momo.fieldkit.armor.RefitInventoryPool.returnItem(p, old);
            }else{
                int sourceToken=msg.slot % stride;
                if(doses(dev.momo.fieldkit.armor.RefitInventoryPool.peek(p, sourceToken))<=0)return;
                ItemStack taken = dev.momo.fieldkit.armor.RefitInventoryPool.takeOne(p, sourceToken);
                if(taken.isEmpty())return;
                slots.set(target,taken);save(stack,slots);
                if(!old.isEmpty()) dev.momo.fieldkit.armor.RefitInventoryPool.returnItem(p, old);
            }
            return;
        }
        int target=msg.action==REFILL ? slots.indexOf(ItemStack.EMPTY) : msg.slot;
        if(target<0 || target>=4 || (msg.action!=SWAP && msg.action!=REFILL))return;
        var old=slots.get(target);
        if(!old.isEmpty()){
            if(msg.action!=SWAP)return;
            slots.set(target,ItemStack.EMPTY);save(stack,slots);
            dev.momo.fieldkit.armor.RefitInventoryPool.returnItem(p, old);return;
        }
        var pool = dev.momo.fieldkit.armor.RefitInventoryPool.listCandidates(p, item -> doses(item) > 0, true);
        if (!pool.isEmpty()) {
            ItemStack taken = dev.momo.fieldkit.armor.RefitInventoryPool.takeOne(p, pool.get(0).token());
            if (!taken.isEmpty()) {
                slots.set(target, taken);
                save(stack, slots);
            }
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
            case OPENING -> phase(s,SELECT,1200);
            case GRAB -> {
                var med=((MedicalItem)contents(s.stack).get(s.slot).getItem()).medicine;
                phase(s,TREAT,s.actionTicks(med.container,med.skilledContainer));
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
                if(n==1)phase(s,DISCARD,23);
                else if(m.kit)phase(s,RETURN,21);
                else end(p);
            }
            case DISCARD -> {
                if(m.kit){clearEmpty(s);phase(s,CLOSING,31);}
                else end(p);
            }
            case SELECT,RETURN -> phase(s,CLOSING,31);
            default -> end(p);
        }
    }
    public static void logout(ServerPlayer p){end(p);}
    private MedicalActions(){}
}
