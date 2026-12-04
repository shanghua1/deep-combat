package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.FieldSounds;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.ground.GroundGearMenu;
import dev.momo.fieldkit.storage.JunkBox;
import net.minecraft.world.item.Item;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Each floating compartment owns real slots in the original menu and shares that menu's cursor. */
public final class GearWindows {
    public static final int SLOT_X = 8192, STRIDE = 512;
    public record Update(int menu, int bank, int origin, ResourceLocation gear) implements CustomPacketPayload {
        public static final Type<Update> TYPE = new Type<>(FieldKit.id("gear_window"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Update> CODEC = StreamCodec.of((buf,v) -> {
            buf.writeVarInt(v.menu); buf.writeVarInt(v.bank); buf.writeVarInt(v.origin); buf.writeResourceLocation(v.gear);
        }, buf -> new Update(buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readResourceLocation()));
        @Override public Type<Update> type() { return TYPE; }
    }
    private record Bound(Slot slot, ItemStack original) {}
    public static final class Storage implements Container {
        private final int size;
        private Container contents;
        Storage(int size) { this.size = size; }
        public boolean active() { return contents != null; }
        @Override public int getContainerSize() { return size; }
        @Override public boolean isEmpty() { return contents == null || contents.isEmpty(); }
        @Override public ItemStack getItem(int i) { return contents == null ? ItemStack.EMPTY : contents.getItem(i); }
        @Override public ItemStack removeItem(int i,int count) { return contents == null ? ItemStack.EMPTY : contents.removeItem(i,count); }
        @Override public ItemStack removeItemNoUpdate(int i) { return contents == null ? ItemStack.EMPTY : contents.removeItemNoUpdate(i); }
        @Override public void setItem(int i,ItemStack stack) { if (contents != null) contents.setItem(i,stack); }
        @Override public void setChanged() { if (contents != null) contents.setChanged(); }
        @Override public void clearContent() { if (contents != null) contents.clearContent(); }
        @Override public boolean stillValid(Player player) { return active(); }
    }
    public final class Window {
        public final int id, first;
        public final GearStorage gear;
        public final Storage storage;
        public long order;
        private Slot origin;
        private Window parent;
        private List<Bound> lineage = List.of();
        Window(int id, GearStorage gear) {
            this.id = id; this.gear = gear; this.first = menu.slots.size();
            storage = new Storage(gear.capacity());
            int index = 0;
            for (var format : gear.compartments()) {
                var group = format.moved(SLOT_X+id*STRIDE,0);
                var grid = new GearGrid(storage,index,group.shape());
                for (var cell : group.shape().cells()) menu.addWindowSlot(new GearCell(storage,index++,group,cell,grid));
            }
        }
        public boolean active() { return storage.active(); }
        public ItemStack stack() { return origin == null ? ItemStack.EMPTY : origin.getItem(); }
        public int localX(Slot slot) { return slot.x-SLOT_X-id*STRIDE; }
        public Slot cellAt(int x,int y) {
            for (int i=0;i<gear.capacity();i++) {
                Slot slot=menu.getSlot(first+i);
                if (slot.x==x && slot.y==y) return slot;
            }
            return null;
        }
        private void bind(Slot slot) {
            origin=slot;
            parent=ofSlot(slot);
            List<Bound> chain = new ArrayList<>();
            if (parent != null) chain.addAll(parent.lineage);
            Slot mount = menu.mountOf(unwrap(slot.container));
            if (mount != null) chain.add(new Bound(mount,mount.getItem()));
            chain.add(new Bound(slot,slot.getItem()));
            lineage=List.copyOf(chain);
            if (player instanceof ServerPlayer) {
                Container existing=menu.mountedContents(slot);
                storage.contents = existing != null ? existing : new GearContents(slot::getItem,gear,slot::setChanged);
            } else storage.contents = new SimpleContainer(gear.capacity());
            order=++serial;
        }
        private boolean valid() {
            for (Bound link : lineage) if (link.slot.getItem() != link.original) return false;
            return parent == null || parent.active();
        }
        private void detach() { storage.contents=null; origin=null; parent=null; lineage=List.of(); }
    }
    private final GearMenu menu;
    private final Player player;
    private final List<Window> all = new ArrayList<>();
    private long serial;
    GearWindows(GearMenu menu, Player player) { this.menu=menu; this.player=player; }
    public List<Window> all() { return java.util.Collections.unmodifiableList(all); }
    public int rootSlots() { return all.isEmpty() ? menu.slots.size() : all.getFirst().first; }
    public Window byId(int id) { return id < 0 || id >= all.size() ? null : all.get(id); }
    public Window ofSlot(Slot slot) { return slot.x < SLOT_X ? null : byId((slot.x-SLOT_X)/STRIDE); }
    private static Container unwrap(Container c) { return c instanceof Storage view && view.contents != null ? view.contents : c; }
    private static boolean sameSlot(Slot a, Slot b) {
        return a == b || unwrap(a.container) == unwrap(b.container) && a.getContainerSlot() == b.getContainerSlot();
    }
    public boolean bound(Slot slot) {
        for (Window w:all) if (w.active())
            for (Bound link:w.lineage) if (sameSlot(link.slot,slot)) return true;
        return false;
    }
    boolean bound(Container container,int index) {
        for (Window w:all) if (w.active())
            for (Bound link:w.lineage) if (link.slot.container==container && link.slot.getContainerSlot()==index) return true;
        return false;
    }
    private void announce(Window w,int origin) {
        var update=new Update(menu.containerId,w.id,origin,BuiltInRegistries.ITEM.getKey((Item) w.gear));
        PacketDistributor.sendToPlayer((ServerPlayer)player,update);
    }
    boolean open(Slot origin) {
        GearStorage gear=(GearStorage)origin.getItem().getItem();
        for (Window w:all) if (w.active() && (sameSlot(w.origin,origin) || w.stack()==origin.getItem())) {
            w.order=++serial; announce(w,w.origin.index); return true;
        }
        Window window=null;
        for (Window w:all) if (!w.active() && w.gear==gear) { window=w; break; }
        if (window==null) { window=new Window(all.size(),gear); all.add(window); }
        window.bind(origin);
        announce(window,origin.index);
        menu.sendAllDataToRemote();
        if (!(menu instanceof GroundGearMenu gm && (origin == gm.packSlot() || origin == gm.rigSlot()))) {
            FieldSounds.play(player, gear instanceof JunkBox.Item
                ? FieldSounds.JUNK_BOX_OPEN.get() : FieldSounds.GEAR_OPEN.get(), 0.7f, 1f);
        }
        return true;
    }
    boolean close(int id) {
        Window w=byId(id);
        if (w==null || !w.active()) return false;
        for (Window child:all) if (child.active() && child.parent==w) close(child.id);
        w.detach(); announce(w,-1); return true;
    }
    void prune() {
        for (Window w:all) if (w.active() && !w.valid()) close(w.id);
    }
    public void receive(Update msg) {
        if (msg.bank<0 || msg.bank>all.size()) return;
        Window w=byId(msg.bank);
        if (msg.origin<0) { if (w!=null) w.detach(); return; }
        if (msg.origin>=menu.slots.size() || !(BuiltInRegistries.ITEM.get(msg.gear) instanceof GearStorage gear) || gear.capacity() == 0) return;
        if (w==null) { w=new Window(msg.bank,gear); all.add(w); }
        if (w.active() && w.origin.index==msg.origin) w.order=++serial;
        else w.bind(menu.getSlot(msg.origin));
    }
}
