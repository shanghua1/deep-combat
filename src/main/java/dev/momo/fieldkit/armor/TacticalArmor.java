package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.layout.SlotGroup;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

public final class TacticalArmor extends ArmorItem implements GearStorage {
    private final Type piece;
    private final List<SlotGroup> storage;
    private final List<ArmorRefit.Slot> refitSlots;

    public TacticalArmor(Type piece, int armor, int toughness, List<SlotGroup> storage, List<ArmorRefit.Slot> refitSlots) {
        super(Holder.direct(new ArmorMaterial(java.util.Map.of(piece, armor), net.minecraft.world.item.ArmorMaterials.NETHERITE.value().enchantmentValue(),
            SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.EMPTY, List.of(), toughness, 0)),
            piece, new Properties().durability(piece.getDurability(37)));
        this.piece = piece;
        this.storage = List.copyOf(storage);
        this.refitSlots = List.copyOf(refitSlots);
        if (piece != Type.CHESTPLATE && !storage.isEmpty()) throw new IllegalArgumentException("Chest storage requires chest armor");
    }

    public int wornSpeed() {
        return switch(piece) {case HELMET -> -2; case CHESTPLATE -> -6; case LEGGINGS -> -2; default -> 0;};
    }
    public int defaultGrams() {
        return switch(piece) {case HELMET -> 1450; case CHESTPLATE -> 4200; case LEGGINGS -> 1600; case BOOTS -> 1150; default -> 0;};
    }
    public static boolean broken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }
    @Override public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return broken(stack) ? net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY : super.getDefaultAttributeModifiers(stack);
    }
    @Override public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(FieldKit.AS_SUPPLY.get());
    }
    public static void anvilRepair(net.neoforged.neoforge.event.AnvilUpdateEvent event) {
        ItemStack left = event.getLeft(), right = event.getRight();
        if (left.isEmpty() || right.isEmpty() || !left.isDamaged()) return;
        boolean matches = (left.getItem() instanceof TacticalArmor && right.is(FieldKit.AS_SUPPLY.get()))
            || (left.getItem() instanceof PlateItem plate && plate.isValidRepairItem(left, right));
        if (!matches) return;
        int damaged = left.getDamageValue();
        int step = Math.max(1, Math.ceilDiv(left.getMaxDamage(), 3));
        int needed = Math.min(3, Math.ceilDiv(damaged, step));
        int used = Math.min(needed, right.getCount());
        if (used <= 0) return;
        ItemStack out = left.copy();
        out.setDamageValue(Math.max(0, damaged - used * step));
        event.setOutput(out);
        event.setMaterialCost(used);
        event.setCost(used * 2);
    }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId()).withColor(dev.momo.fieldkit.GearQuality.GOLD.text);
    }
    public List<ArmorRefit.Slot> refitSlots() { return refitSlots; }
    public boolean hasStorage() { return !storage.isEmpty(); }
    public static boolean hasStorage(ItemStack stack) {
        return stack.getItem() instanceof TacticalArmor armor && armor.hasStorage();
    }
    @Override public List<SlotGroup> compartments() { return storage; }
    @Override public int gridWidth() { return storage.stream().flatMapToInt(group -> group.shape().cells().stream().mapToInt(cell -> group.left(cell) + group.pitch())).max().orElse(0); }
    @Override public int gridHeight() { return storage.stream().flatMapToInt(group -> group.shape().cells().stream().mapToInt(cell -> group.top(cell) + group.pitch())).max().orElse(0); }
    @Override public int capacity() { return storage.stream().mapToInt(group -> group.shape().cells().size()).sum(); }

    @Override public boolean canEquip(ItemStack stack, EquipmentSlot slot, LivingEntity entity) {
        return slot == piece.getSlot() && (!(entity instanceof Player player) || !hasStorage() || !rigEquipped(player));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hasStorage() && rigEquipped(player)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("refit.fieldkit.remove_rig"), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return super.use(level, player, hand);
    }
    public static boolean rigEquipped(Player player) {
        return !player.getData(FieldKit.EQUIPMENT).getStackInSlot(0).isEmpty();
    }
}
