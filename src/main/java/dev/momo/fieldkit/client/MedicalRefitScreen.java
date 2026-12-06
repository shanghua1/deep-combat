package dev.momo.fieldkit.client;

import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class MedicalRefitScreen extends TacticalRefitScreen {
    private final int session;
    MedicalRefitScreen(int session) { this.session = session; }
    @Override protected ItemStack equipment() { return minecraft.player.getMainHandItem(); }
    @Override protected int slotCount() { return 4; }
    @Override protected Component label(int index) { return Component.translatable("medical.fieldkit.slot"); }
    @Override protected ItemStack part(int index) { return MedicalActions.contents(equipment()).get(index); }
    @Override protected boolean accepts(int index, ItemStack stack) { return MedicalActions.doses(stack) > 0; }
    @Override protected void change(int target, int source) {
        if (source < 0) send(MedicalActions.REMOVE, target);
        else send(MedicalActions.INSTALL, target * dev.momo.fieldkit.armor.RefitInventoryPool.TOKEN_STRIDE + source);
    }
    private void send(int action, int slot) {
        PacketDistributor.sendToServer(new MedicalActions.Command(action, slot, session));
    }
    @Override public void tick() {
        var tag = MedicalActions.tag(equipment());
        if (!(equipment().getItem() instanceof MedicalItem item) || !item.kit
            || tag.getInt("med_phase") != MedicalActions.LOAD || tag.getInt("med_session") != session) {
            minecraft.setScreen(null);
            return;
        }
        super.tick();
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (com.tacz.guns.client.input.ReloadKey.RELOAD_KEY.matches(key, scan)) {
            send(MedicalActions.REFILL, -1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public void onClose() {
        MedicalScreen.dismissRefit(session);
        send(MedicalActions.CANCEL, -1);
        minecraft.setScreen(null);
    }
}
