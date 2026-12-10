package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import dev.momo.fieldkit.layout.SlotGroup;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

public final class TacticalArmor extends ArmorItem implements GearStorage {
    private final Type piece;
    private final List<SlotGroup> storage;
    private final List<ArmorRefit.Slot> refitSlots;
    @Nullable private final String modelKeyOverride;
    private final String textureKey;
    @Nullable private final String nameKeyOverride;
    @Nullable private final String colorKey;
    @Nullable private final String descriptionKeyOverride;
    private final GearQuality quality;
    private final int weightGrams;
    private final int speedPenalty;
    private final boolean translucent;
    @Nullable private final AcousticProfile builtInAcoustics;
    private final float hearingMultiplier;

    public TacticalArmor(Type piece, int armor, int toughness, List<SlotGroup> storage, List<ArmorRefit.Slot> refitSlots) {
        this(piece, armor, toughness, storage, refitSlots, null, "as_snow_armor", null, null, null, GearQuality.GOLD,
            switch (piece) { case HELMET -> 1450; case CHESTPLATE -> 4200; case LEGGINGS -> 1600; case BOOTS -> 1150; default -> 0; },
            switch (piece) { case HELMET -> -2; case CHESTPLATE -> -6; case LEGGINGS -> -2; default -> 0; },
            false, null, 1.0f);
    }

    public TacticalArmor(Type piece, int armor, int toughness, List<SlotGroup> storage, List<ArmorRefit.Slot> refitSlots,
                         String textureKey, GearQuality quality, int weightGrams, int speedPenalty) {
        this(piece, armor, toughness, storage, refitSlots, null, textureKey, null, null, null,
            quality, weightGrams, speedPenalty, false, null, 1.0f);
    }

    public TacticalArmor(Type piece, int armor, int toughness, List<SlotGroup> storage, List<ArmorRefit.Slot> refitSlots,
                         @Nullable String modelKeyOverride, String textureKey, @Nullable String nameKeyOverride,
                         @Nullable String colorKey, @Nullable String descriptionKeyOverride,
                         GearQuality quality, int weightGrams, int speedPenalty, boolean translucent,
                         @Nullable AcousticProfile builtInAcoustics, float hearingMultiplier) {
        super(Holder.direct(new ArmorMaterial(java.util.Map.of(piece, armor), net.minecraft.world.item.ArmorMaterials.NETHERITE.value().enchantmentValue(),
            SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.EMPTY, List.of(), toughness, 0)),
            piece, new Properties().durability(piece.getDurability(37)));
        this.piece = piece;
        this.storage = List.copyOf(storage);
        this.refitSlots = List.copyOf(refitSlots);
        this.modelKeyOverride = modelKeyOverride;
        this.textureKey = textureKey;
        this.nameKeyOverride = nameKeyOverride;
        this.colorKey = colorKey;
        this.descriptionKeyOverride = descriptionKeyOverride;
        this.quality = quality;
        this.weightGrams = weightGrams;
        this.speedPenalty = speedPenalty;
        this.translucent = translucent;
        this.builtInAcoustics = builtInAcoustics;
        this.hearingMultiplier = hearingMultiplier;
        if (piece != Type.CHESTPLATE && !storage.isEmpty()) throw new IllegalArgumentException("Chest storage requires chest armor");
    }

    public String modelKey() {
        return modelKeyOverride != null ? modelKeyOverride : BuiltInRegistries.ITEM.getKey(this).getPath();
    }
    public String textureKey() { return textureKey; }
    public String descriptionKey() {
        return descriptionKeyOverride != null ? descriptionKeyOverride : "description.fieldkit." + modelKey();
    }
    @Nullable public String colorKey() { return colorKey; }
    public GearQuality quality() { return quality; }
    public int wornSpeed() { return speedPenalty; }
    public int defaultGrams() { return weightGrams; }
    public boolean translucent() { return translucent; }
    @Nullable public AcousticProfile builtInAcoustics() { return builtInAcoustics; }
    public float hearingMultiplier() { return hearingMultiplier; }

    public static boolean broken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }
    @Override public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return broken(stack) ? net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY : super.getDefaultAttributeModifiers(stack);
    }
    @Override public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(FieldKit.AS_SUPPLY.get()) || (quality == GearQuality.BLUE && repair.is(FieldKit.FX_SUPPLY.get()));
    }
    public static void anvilRepair(net.neoforged.neoforge.event.AnvilUpdateEvent event) {
        ItemStack left = event.getLeft(), right = event.getRight();
        if (left.isEmpty() || right.isEmpty() || !left.isDamaged()) return;
        boolean matches = (left.getItem() instanceof TacticalArmor armor && armor.isValidRepairItem(left, right))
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
        return Component.translatable(nameKeyOverride != null ? nameKeyOverride : getDescriptionId()).withColor(quality.text);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (colorKey != null) {
            tooltip.add(Component.translatable("tooltip.fieldkit.color", Component.translatable(colorKey)).withColor(0xaaaaaa));
        }
        if (hasStorage()) {
            tooltip.add(Component.translatable("tooltip.fieldkit.rig_armor_cells", capacity()).withColor(0x88c0d0));
        }
        if (Math.abs(hearingMultiplier - 1.0f) > 0.005f) {
            int deltaPct = Math.round((hearingMultiplier - 1.0f) * 100.0f);
            String signed = (deltaPct > 0 ? "+" : "") + deltaPct + "%";
            int col = deltaPct > 0 ? 0x7fc4d8 : 0xd8886a;
            tooltip.add(Component.translatable("tooltip.fieldkit.hearing_delta", signed).withColor(col));
        }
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
