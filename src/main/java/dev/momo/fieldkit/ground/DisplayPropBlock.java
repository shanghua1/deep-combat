package dev.momo.fieldkit.ground;

import com.mojang.serialization.MapCodec;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.menu.GearGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Universal ground/tabletop display block for all Deep Combat items:
 * supports randomized medical poses, upright canned ration stacks, flat-stacked armor plates (up to 6),
 * armor/helmet/headset exhibits, and instant right-click pickup preserving all DataComponents.
 */
public final class DisplayPropBlock extends BaseEntityBlock {
    public static final MapCodec<DisplayPropBlock> CODEC = simpleCodec(DisplayPropBlock::new);

    private static final VoxelShape SHAPE_SMALL_MED = Block.box(2, 0, 2, 14, 5.5, 14);
    private static final VoxelShape SHAPE_CAN_LOW = Block.box(2, 0, 2, 14, 4.5, 14);
    private static final VoxelShape SHAPE_CAN_PYRAMID = Block.box(2, 0, 2, 14, 8.5, 14);
    private static final VoxelShape SHAPE_MEDKIT = Block.box(2, 0, 2, 14, 8.5, 14);
    private static final VoxelShape SHAPE_HELMET = Block.box(3, 0, 3, 13, 9.5, 13);
    private static final VoxelShape SHAPE_ARMOR = Block.box(2, 0, 2, 14, 14.5, 14);
    private static final VoxelShape SHAPE_BOOTS = Block.box(2.5, 0, 2.5, 13.5, 6.5, 13.5);
    private static final VoxelShape SHAPE_HEADSET = Block.box(2.5, 0, 2.5, 13.5, 5.5, 13.5);

    public DisplayPropBlock(Properties properties) {
        super(properties);
    }

    public DisplayPropBlock() {
        this(Properties.of().strength(0.25f).noOcclusion().sound(SoundType.WOOL));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DisplayPropBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!(level.getBlockEntity(pos) instanceof DisplayPropBlockEntity be) || be.isEmpty()) {
            return SHAPE_SMALL_MED;
        }
        var cat = be.currentCategory();
        if (cat == null) return SHAPE_SMALL_MED;
        return switch (cat) {
            case PLATE -> {
                double h = Math.min(14.0, 2.0 + be.count() * 1.55);
                yield Block.box(2.5, 0, 2.5, 13.5, h, 13.5);
            }
            case SUPPLY -> {
                double h = Math.min(12.0, 1.5 + be.count() * 1.35);
                yield Block.box(2.5, 0, 2.5, 13.5, h, 13.5);
            }
            case CAN -> be.count() >= 4 ? SHAPE_CAN_PYRAMID : SHAPE_CAN_LOW;
            case SMALL_MED -> SHAPE_SMALL_MED;
            case MEDKIT -> SHAPE_MEDKIT;
            case HEADSET -> SHAPE_HEADSET;
            case DOGTAG -> Block.box(3, 0, 3, 13, 1.5, 13);
            case ARMOR -> {
                ItemStack first = be.entries().get(0).stack();
                if (first.getItem() instanceof TacticalArmor armor) {
                    yield switch (armor.getEquipmentSlot()) {
                        case HEAD -> SHAPE_HELMET;
                        case FEET -> SHAPE_BOOTS;
                        case LEGS -> SHAPE_SMALL_MED;
                        default -> SHAPE_ARMOR;
                    };
                }
                yield SHAPE_ARMOR;
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof DisplayPropBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // Stack/add another compatible item when sneaking (or directly with armor plates!)
        boolean wantsAdd = !stack.isEmpty() && be.canAccept(stack)
            && (player.isShiftKeyDown() || stack.getItem() instanceof PlateItem);
        if (wantsAdd) {
            if (!level.isClientSide) {
                if (be.addEntry(stack, player.getYRot(), level.random)) {
                    DisplayPropPlacement.playPlaceSound(level, pos, stack);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // Otherwise pick up the top item directly (convenient right-click pickup!)
        if (!player.isShiftKeyDown()) {
            return pickupTop(level, pos, player, be)
                ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DisplayPropBlockEntity be)) return InteractionResult.PASS;
        return pickupTop(level, pos, player, be)
            ? InteractionResult.sidedSuccess(level.isClientSide)
            : InteractionResult.PASS;
    }

    private boolean pickupTop(Level level, BlockPos pos, Player player, DisplayPropBlockEntity be) {
        if (be.isEmpty()) return false;
        if (!level.isClientSide) {
            ItemStack taken = be.popTop();
            if (!taken.isEmpty()) {
                giveToPlayerSafely(player, taken);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.45f, 1.05f + level.random.nextFloat() * 0.2f);
            }
            if (be.isEmpty()) {
                level.removeBlock(pos, false);
            }
        }
        return true;
    }

    private static void giveToPlayerSafely(Player player, ItemStack incoming) {
        var inv = player.getInventory();
        // 1. Try stacking with an existing partial stack in hotbar/pockets (0..15)
        if (incoming.isStackable()) {
            for (int i = 0; i < GearGrid.PLAYER_SLOTS && !incoming.isEmpty(); i++) {
                ItemStack existing = inv.getItem(i);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, incoming)) {
                    int max = Math.min(inv.getMaxStackSize(), existing.getMaxStackSize());
                    int add = Math.min(max - existing.getCount(), incoming.getCount());
                    if (add > 0) {
                        existing.grow(add);
                        incoming.shrink(add);
                        inv.setItem(i, existing);
                    }
                }
            }
        }
        // 2. Try free spatial hotbar/pocket slot
        if (!incoming.isEmpty()) {
            int slot = GearGrid.pickupSlot(inv, incoming);
            if (slot >= 0) {
                inv.setItem(slot, incoming);
                inv.setChanged();
                return;
            }
        }
        // 3. Try equipped chest rig / backpack
        if (!incoming.isEmpty() && GearGrid.storeInEquipped(inv, incoming)) {
            inv.setChanged();
        }
        // 4. Safe fallback drop at player's feet (never deletes items!)
        if (!incoming.isEmpty()) {
            player.drop(incoming, false);
        }
        inv.setChanged();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof DisplayPropBlockEntity be) {
            be.clearAll();
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
            && level.getBlockEntity(pos) instanceof DisplayPropBlockEntity be) {
            for (DisplayPropBlockEntity.Entry e : be.entries()) {
                if (!e.stack().isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, e.stack().copy());
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof DisplayPropBlockEntity be) {
            ItemStack top = be.peekTop();
            if (!top.isEmpty()) return top;
        }
        return ItemStack.EMPTY;
    }
}
