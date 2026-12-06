package dev.momo.fieldkit.ground;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.RationItem;
import dev.momo.fieldkit.SupplyItem;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.medical.Medicine;
import dev.momo.fieldkit.storage.JunkBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Unified backpack-style right-click placement & stacking handler for all Deep Combat displayable items:
 *  - Right-click directly on a solid block surface (or existing compatible DisplayPropBlock):
 *    places / stacks meds, cans, armor, headsets, supply packs, or plates (matching GearItem backpack UX).
 *  - Right-click in air (or Left-click for meds/rations): uses / eats / equips the item.
 *  - Clicking an interactive block (chest, door, workbench, etc.) without sneaking preserves normal block interaction;
 *    Shift + Right-click still places items onto interactive blocks (e.g. putting a can on a chest/table).
 */
public final class DisplayPropPlacement {
    private DisplayPropPlacement() {}

    /** Sent by client when right-clicking a block with a TaCZ IGun-based item (MedicalItem / RationItem). */
    public record PlacePacket(BlockPos pos, Direction face, Vec3 location) implements CustomPacketPayload {
        public static final Type<PlacePacket> TYPE = new Type<>(FieldKit.id("place_prop"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlacePacket> CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeBlockPos(msg.pos);
                buf.writeEnum(msg.face);
                buf.writeDouble(msg.location.x);
                buf.writeDouble(msg.location.y);
                buf.writeDouble(msg.location.z);
            },
            buf -> new PlacePacket(
                buf.readBlockPos(),
                buf.readEnum(Direction.class),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble())
            )
        );
        @Override public Type<PlacePacket> type() { return TYPE; }
    }

    /** Returns true if the clicked block has its own primary right-click UI/toggle that shouldn't be hijacked unless sneaking. */
    public static boolean isInteractiveBlock(Level level, BlockPos pos, BlockState state) {
        Block b = state.getBlock();
        if (b instanceof DisplayPropBlock) return false;
        if (b instanceof WorkbenchBlock || b instanceof GearBlock || b instanceof JunkBox
            || MedicalActions.isBench(b)
            || b instanceof BaseEntityBlock
            || b instanceof CraftingTableBlock
            || b instanceof AnvilBlock
            || b instanceof DoorBlock
            || b instanceof TrapDoorBlock
            || b instanceof FenceGateBlock
            || b instanceof ButtonBlock
            || b instanceof LeverBlock) {
            return true;
        }
        return level.getBlockEntity(pos) != null;
    }

    /** Pure validation shared by client (mouse pre-check) and server placement. */
    public static boolean canPlaceAt(Level level, Player player, BlockHitResult hit, ItemStack stack) {
        if (level == null || player == null || player.isSpectator()) return false;
        if (!DisplayPropBlockEntity.isDisplayable(stack)) return false;
        BlockPos clickedPos = hit.getBlockPos();
        Direction face = hit.getDirection();
        if (face == null) return false;

        // 1. Clicking directly on an existing compatible DisplayPropBlock stacks/clusters onto it!
        if (level.getBlockEntity(clickedPos) instanceof DisplayPropBlockEntity existing) {
            return existing.canAccept(stack);
        }

        // Preserve chests/doors/workbenches unless sneaking
        BlockState clickedState = level.getBlockState(clickedPos);
        if (!player.isShiftKeyDown() && isInteractiveBlock(level, clickedPos, clickedState)) {
            return false;
        }

        BlockPlaceContext placeCtx = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
        BlockPos targetPos = clickedState.canBeReplaced(placeCtx) ? clickedPos : clickedPos.relative(face);

        if (level.getBlockEntity(targetPos) instanceof DisplayPropBlockEntity existingTarget) {
            return existingTarget.canAccept(stack);
        }

        BlockState targetState = level.getBlockState(targetPos);
        if (!targetState.canBeReplaced(placeCtx)) return false;
        if (!level.mayInteract(player, targetPos)) return false;

        BlockPos belowPos = targetPos.below();
        BlockState belowState = level.getBlockState(belowPos);
        return !belowState.isAir() && !belowState.getCollisionShape(level, belowPos).isEmpty();
    }

    /** Executes server-side placement (called from both RightClickBlock and PlacePacket). */
    public static boolean tryPlace(Level level, Player player, InteractionHand hand, BlockHitResult hit, ItemStack stack) {
        if (!canPlaceAt(level, player, hit, stack)) return false;

        BlockPos clickedPos = hit.getBlockPos();
        Direction face = hit.getDirection();

        if (level.getBlockEntity(clickedPos) instanceof DisplayPropBlockEntity existing && existing.canAccept(stack)) {
            if (!level.isClientSide) {
                if (existing.addEntry(stack, player.getYRot(), level.random)) {
                    playPlaceSound(level, clickedPos, stack);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                }
            }
            return true;
        }

        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPlaceContext placeCtx = new BlockPlaceContext(level, player, hand, stack, hit);
        BlockPos targetPos = clickedState.canBeReplaced(placeCtx) ? clickedPos : clickedPos.relative(face);

        if (level.getBlockEntity(targetPos) instanceof DisplayPropBlockEntity existingTarget && existingTarget.canAccept(stack)) {
            if (!level.isClientSide) {
                if (existingTarget.addEntry(stack, player.getYRot(), level.random)) {
                    playPlaceSound(level, targetPos, stack);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                }
            }
            return true;
        }

        if (!level.isClientSide) {
            BlockState propState = FieldKit.DISPLAY_PROP_BLOCK.get().defaultBlockState();
            if (level.setBlock(targetPos, propState, Block.UPDATE_ALL)) {
                if (level.getBlockEntity(targetPos) instanceof DisplayPropBlockEntity be) {
                    be.addEntry(stack, player.getYRot(), level.random);
                    playPlaceSound(level, targetPos, stack);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                }
            }
        }
        return true;
    }

    public static void handlePacket(ServerPlayer player, PlacePacket msg) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) return;
        if (!player.canInteractWithBlock(msg.pos(), 1.0)) return;
        ItemStack stack = player.getMainHandItem();
        BlockHitResult hit = new BlockHitResult(msg.location(), msg.face(), msg.pos(), false);
        if (tryPlace(player.level(), player, InteractionHand.MAIN_HAND, hit, stack)) {
            player.swing(InteractionHand.MAIN_HAND, true);
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        if (player == null || player.isSpectator()) return;
        ItemStack stack = event.getItemStack();
        if (!DisplayPropBlockEntity.isDisplayable(stack)) return;

        // IFAK right-clicking a workbench opens IFAK refit (handled by MedicalActions.atBench)
        if (stack.getItem() instanceof MedicalItem m && m.kit
            && !player.isShiftKeyDown()
            && MedicalActions.isBench(event.getLevel().getBlockState(event.getPos()).getBlock())) {
            return;
        }

        if (tryPlace(event.getLevel(), player, event.getHand(), event.getHitVec(), stack)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    public static void playPlaceSound(Level level, BlockPos pos, ItemStack stack) {
        SoundEvent sound = SoundEvents.WOOL_PLACE;
        float pitch = 1.0f + (level.random.nextFloat() - 0.5f) * 0.16f;
        if (stack.getItem() instanceof PlateItem) {
            sound = SoundEvents.ANVIL_STEP;
            pitch = 1.15f + (level.random.nextFloat() - 0.5f) * 0.14f;
        } else if (stack.getItem() instanceof RationItem) {
            sound = SoundEvents.COPPER_PLACE;
            pitch = 1.25f + (level.random.nextFloat() - 0.5f) * 0.12f;
        } else if (stack.getItem() instanceof MedicalItem med) {
            if (!med.kit && (med.medicine == Medicine.ADRENALINE || med.medicine == Medicine.MORPHINE || med.medicine == Medicine.BLOOD)) {
                sound = SoundEvents.GLASS_STEP;
                pitch = 1.35f + (level.random.nextFloat() - 0.5f) * 0.15f;
            } else if (!med.kit && med.medicine == Medicine.PAINKILLERS) {
                sound = SoundEvents.DECORATED_POT_STEP;
                pitch = 1.4f + (level.random.nextFloat() - 0.5f) * 0.15f;
            } else {
                sound = SoundEvents.WOOL_PLACE;
                pitch = 1.05f + (level.random.nextFloat() - 0.5f) * 0.12f;
            }
        } else if (stack.getItem() instanceof TacticalArmor || stack.getItem() instanceof HeadsetItem) {
            sound = SoundEvents.ARMOR_EQUIP_IRON.value();
            pitch = 0.95f + (level.random.nextFloat() - 0.5f) * 0.12f;
        } else if (stack.getItem() instanceof SupplyItem) {
            sound = SoundEvents.WOOD_PLACE;
        }
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.55f, pitch);
    }
}
