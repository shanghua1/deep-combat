package dev.momo.fieldkit.medical;

import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import dev.momo.fieldkit.FieldKit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Keeps TaCZ's renderer, HUD and inspect controller while replacing its firing and reload behavior. */
public final class MedicalItem extends ModernKineticGunItem {
    public final boolean kit;
    private final ResourceLocation model;
    public final Medicine medicine;
    public MedicalItem(Medicine medicine) {
        this.medicine=medicine;
        this.kit=medicine==null;
        this.model=FieldKit.id(kit ? "ifak_medkit" : medicine.id);
    }
    @Override public ResourceLocation getGunId(ItemStack item) { return model; }
    public int defaultGrams() {
        if (kit) return 280;
        return switch (medicine) {
            case PAINKILLERS -> 60;
            case BANDAGE -> 120;
            case ADRENALINE, MORPHINE -> 100;
            case BLOOD -> 140;
        };
    }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId()).withColor(dev.momo.fieldkit.ItemProfile.quality(stack).text);
    }
    @Override public Optional<TooltipComponent> getTooltipImage(ItemStack stack) { return Optional.empty(); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (kit) {
            int occupied = MedicalActions.occupied(stack);
            int pct = occupied * 25;
            int color = occupied == 0 ? 0xff7771 : occupied < 4 ? 0xffcf62 : 0x95d783;
            tooltip.add(Component.translatable("medical.fieldkit.ifak_capacity", occupied, 4, pct).withColor(color));
            for (ItemStack slotItem : MedicalActions.contents(stack)) {
                if (!slotItem.isEmpty() && slotItem.getItem() instanceof MedicalItem m && !m.kit) {
                    tooltip.add(Component.literal("  • ").withColor(0x788078)
                        .append(slotItem.getHoverName())
                        .append(Component.literal(" (" + MedicalActions.doses(slotItem) + "/" + m.medicine.doses + ")").withColor(0xb8c0b8)));
                }
            }
            if (occupied == 0) tooltip.add(Component.translatable("medical.fieldkit.ifak_empty").withColor(0x888d88));
            tooltip.add(Component.translatable("medical.fieldkit.ifak_refit_hint").withColor(0xe6c86e));
            return;
        }
        int doses = MedicalActions.doses(stack), max = medicine.doses;
        int color = doses == 0 ? 0xff7771 : doses < max ? 0xffcf62 : 0x95d783;
        tooltip.add(Component.translatable("medical.fieldkit.doses", doses, max).withColor(color));
        tooltip.add(Component.translatable("medical.fieldkit.effect." + medicine.id).withColor(0x86c5e8));
    }
    @Override public int getCurrentAmmoCount(ItemStack stack) { return kit ? MedicalActions.occupied(stack) : MedicalActions.doses(stack); }
    @Override public boolean hasBulletInBarrel(ItemStack stack) { return false; }
    @Override public void shoot(ShooterDataHolder holder,ItemStack stack,Supplier<Float> pitch,Supplier<Float> yaw,LivingEntity entity) {}
    @Override public void melee(ShooterDataHolder holder,LivingEntity entity,ItemStack stack) {}
    @Override public void unloadAmmo(ShooterDataHolder holder,ItemStack stack,LivingEntity entity) {}
    @Override public boolean startReload(ShooterDataHolder holder,ItemStack stack,LivingEntity entity) { return false; }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if(player instanceof ServerPlayer server) MedicalActions.start(server);
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int index,boolean selected) {
        if(entity instanceof ServerPlayer p) MedicalActions.clearStale(p,stack);
    }
}
