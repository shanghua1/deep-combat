package dev.momo.fieldkit.ground;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.RationItem;
import dev.momo.fieldkit.SupplyItem;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.medical.Medicine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Holds 1..6 placed Deep Combat display items (meds, cans, stacked plates, armor, headsets, supply packs)
 * with exact preserved DataComponents and per-item Tarkov hideout poses.
 */
public final class DisplayPropBlockEntity extends BlockEntity {
    public static final int POSE_UPRIGHT = 0;
    public static final int POSE_LYING = 1;
    public static final int POSE_TILTED = 2;

    public enum Category {
        PLATE(6),
        CAN(4),
        SMALL_MED(5),
        MEDKIT(2),
        SUPPLY(4),
        ARMOR(1),
        HEADSET(1),
        DOGTAG(5);

        public final int maxCount;
        Category(int maxCount) { this.maxCount = maxCount; }
    }

    public record Entry(
        ItemStack stack,
        float yaw,
        int pose,
        float offsetX,
        float offsetZ,
        int stackLayer
    ) {}

    private static final float[][] CAN_TRIANGLE = {
        {-0.17f,  0.12f},
        { 0.17f,  0.12f},
        { 0.00f, -0.17f},
        { 0.00f,  0.02f} // 4th can stacks cleanly on top!
    };

    private static final float[][] MED_CLUSTER = {
        {-0.21f, -0.16f},
        { 0.21f, -0.14f},
        {-0.19f,  0.19f},
        { 0.20f,  0.17f},
        { 0.00f,  0.00f}
    };

    private final List<Entry> entries = new ArrayList<>();

    public DisplayPropBlockEntity(BlockPos pos, BlockState state) {
        super(FieldKit.DISPLAY_PROP_ENTITY.get(), pos, state);
    }

    public static Category categoryOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Item item = stack.getItem();
        if (item instanceof PlateItem) return Category.PLATE;
        if (item instanceof RationItem) return Category.CAN;
        if (item instanceof MedicalItem m) return m.kit ? Category.MEDKIT : Category.SMALL_MED;
        if (item instanceof SupplyItem) return Category.SUPPLY;
        if (item instanceof TacticalArmor) return Category.ARMOR;
        if (item instanceof HeadsetItem) return Category.HEADSET;
        if (item instanceof dev.momo.fieldkit.dogtag.DogTagItem) return Category.DOGTAG;
        return null;
    }

    public static boolean isDisplayable(ItemStack stack) {
        return categoryOf(stack) != null;
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int count() {
        return entries.size();
    }

    public Category currentCategory() {
        return entries.isEmpty() ? null : categoryOf(entries.get(0).stack());
    }

    public boolean canAccept(ItemStack incoming) {
        Category inc = categoryOf(incoming);
        if (inc == null) return false;
        if (entries.isEmpty()) return true;
        Category cur = currentCategory();
        return cur == inc && entries.size() < cur.maxCount;
    }

    public boolean addEntry(ItemStack single, float playerYaw, RandomSource rng) {
        if (!canAccept(single)) return false;
        Category cat = categoryOf(single);
        ItemStack copy = single.copyWithCount(1);
        int idx = entries.size();

        // Face player naturally (front of model faces toward player)
        float facingPlayer = wrapAngle(playerYaw + 180f);

        switch (cat) {
            case PLATE -> {
                float yaw = wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 11f);
                float ox = (rng.nextFloat() - 0.5f) * 0.036f;
                float oz = (rng.nextFloat() - 0.5f) * 0.036f;
                entries.add(new Entry(copy, yaw, POSE_LYING, ox, oz, idx));
            }
            case CAN -> {
                // Cans ALWAYS sit strictly upright ("老老实实正着")!
                float yaw = wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 16f);
                if (idx == 0) {
                    entries.add(new Entry(copy, yaw, POSE_UPRIGHT, 0f, 0f, 0));
                } else {
                    // Gently shift single centered first can into neat triangle slot 0 when 2nd can arrives
                    if (idx == 1) {
                        Entry e0 = entries.get(0);
                        entries.set(0, new Entry(e0.stack(), e0.yaw(), POSE_UPRIGHT, CAN_TRIANGLE[0][0], CAN_TRIANGLE[0][1], 0));
                    }
                    float ox = CAN_TRIANGLE[idx][0] + (rng.nextFloat() - 0.5f) * 0.02f;
                    float oz = CAN_TRIANGLE[idx][1] + (rng.nextFloat() - 0.5f) * 0.02f;
                    int layer = (idx == 3) ? 1 : 0; // 4th can crowns the 3-can pyramid!
                    entries.add(new Entry(copy, yaw, POSE_UPRIGHT, ox, oz, layer));
                }
            }
            case SMALL_MED -> {
                int pose = rollSmallMedPose((MedicalItem) copy.getItem(), rng);
                float yaw = pose == POSE_UPRIGHT
                    ? wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 50f)
                    : rng.nextFloat() * 360f;
                if (idx == 0) {
                    entries.add(new Entry(copy, yaw, pose, 0f, 0f, 0));
                } else {
                    if (idx == 1) {
                        Entry e0 = entries.get(0);
                        entries.set(0, new Entry(e0.stack(), e0.yaw(), e0.pose(), MED_CLUSTER[0][0], MED_CLUSTER[0][1], 0));
                    }
                    float ox = MED_CLUSTER[idx][0] + (rng.nextFloat() - 0.5f) * 0.04f;
                    float oz = MED_CLUSTER[idx][1] + (rng.nextFloat() - 0.5f) * 0.04f;
                    entries.add(new Entry(copy, yaw, pose, ox, oz, 0));
                }
            }
            case MEDKIT -> {
                float yaw = wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 18f);
                int pose = rng.nextFloat() < 0.72f ? POSE_UPRIGHT : POSE_LYING;
                if (idx == 0) {
                    entries.add(new Entry(copy, yaw, pose, 0f, 0f, 0));
                } else {
                    Entry e0 = entries.get(0);
                    entries.set(0, new Entry(e0.stack(), e0.yaw(), e0.pose(), -0.22f, 0.02f, 0));
                    entries.add(new Entry(copy, yaw, pose, 0.22f, -0.02f, 0));
                }
            }
            case SUPPLY -> {
                float yaw = wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 14f);
                float ox = (rng.nextFloat() - 0.5f) * 0.04f;
                float oz = (rng.nextFloat() - 0.5f) * 0.04f;
                entries.add(new Entry(copy, yaw, POSE_LYING, ox, oz, idx));
            }
            case ARMOR -> {
                float yaw = wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 8f);
                entries.add(new Entry(copy, yaw, POSE_UPRIGHT, 0f, 0f, 0));
            }
            case DOGTAG -> {
                float yaw = rng.nextFloat() * 360f;
                if (idx == 0) {
                    entries.add(new Entry(copy, yaw, POSE_LYING, 0f, 0f, 0));
                } else {
                    if (idx == 1) {
                        Entry e0 = entries.get(0);
                        entries.set(0, new Entry(e0.stack(), e0.yaw(), POSE_LYING, MED_CLUSTER[0][0], MED_CLUSTER[0][1], 0));
                    }
                    float ox = MED_CLUSTER[idx][0] + (rng.nextFloat() - 0.5f) * 0.04f;
                    float oz = MED_CLUSTER[idx][1] + (rng.nextFloat() - 0.5f) * 0.04f;
                    entries.add(new Entry(copy, yaw, POSE_LYING, ox, oz, 0));
                }
            }
            case HEADSET -> {
                float yaw = wrapAngle(facingPlayer + (rng.nextFloat() - 0.5f) * 24f);
                int pose = rng.nextFloat() < 0.75f ? POSE_LYING : POSE_UPRIGHT;
                entries.add(new Entry(copy, yaw, pose, 0f, 0f, 0));
            }
        }

        sync();
        return true;
    }

    private static int rollSmallMedPose(MedicalItem med, RandomSource rng) {
        float r = rng.nextFloat();
        if (med.medicine == Medicine.BANDAGE) {
            // Upright (hollow core visible), lying flat on side, or angled/tilted!
            if (r < 0.38f) return POSE_UPRIGHT;
            if (r < 0.74f) return POSE_LYING;
            return POSE_TILTED;
        }
        if (med.medicine == Medicine.PAINKILLERS) {
            return r < 0.62f ? POSE_UPRIGHT : POSE_LYING;
        }
        // Injectors (adrenaline / morphine / artificial blood): lying flat, skewed tilted, or occasionally upright
        if (r < 0.48f) return POSE_LYING;
        if (r < 0.82f) return POSE_TILTED;
        return POSE_UPRIGHT;
    }

    public ItemStack popTop() {
        if (entries.isEmpty()) return ItemStack.EMPTY;
        Entry removed = entries.remove(entries.size() - 1);
        // Re-center single remaining item if desired? Keeping existing position feels natural when picking off a table!
        sync();
        return removed.stack().copy();
    }

    public ItemStack peekTop() {
        if (entries.isEmpty()) return ItemStack.EMPTY;
        return entries.get(entries.size() - 1).stack().copy();
    }

    public void clearAll() {
        entries.clear();
        sync();
    }

    private static float wrapAngle(float deg) {
        deg %= 360f;
        if (deg < 0f) deg += 360f;
        return deg;
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Entry e : entries) {
            if (e.stack().isEmpty()) continue;
            CompoundTag n = new CompoundTag();
            n.put("Item", e.stack().save(registries));
            n.putFloat("Yaw", e.yaw());
            n.putInt("Pose", e.pose());
            n.putFloat("Ox", e.offsetX());
            n.putFloat("Oz", e.offsetZ());
            n.putInt("Layer", e.stackLayer());
            list.add(n);
        }
        tag.put("Entries", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        entries.clear();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag n = list.getCompound(i);
            ItemStack st = ItemStack.parseOptional(registries, n.getCompound("Item"));
            if (st.isEmpty()) continue;
            entries.add(new Entry(
                st,
                n.getFloat("Yaw"),
                n.getInt("Pose"),
                n.getFloat("Ox"),
                n.getFloat("Oz"),
                n.getInt("Layer")
            ));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
