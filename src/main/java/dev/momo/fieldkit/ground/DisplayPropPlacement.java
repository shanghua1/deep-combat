package dev.momo.fieldkit.ground;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.RationItem;
import dev.momo.fieldkit.SupplyItem;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.medical.Medicine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Global right-click placement handler for all Deep Combat displayable items:
 *  - Shift + Right-Click on any solid block surface: places meds, cans, armor, headsets, supply packs, or plates.
 *  - Normal Right-Click with ballistic plates (PlateItem): also directly places/stacks into flat DisplayPropBlock piles (up to 6).
 */
public final class DisplayPropPlacement {
    private DisplayPropPlacement() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        if (player == null || player.isSpectator()) return;
        ItemStack stack = event.getItemStack();
        if (!DisplayPropBlockEntity.isDisplayable(stack)) return;

        boolean isPlate = stack.getItem() instanceof PlateItem;
        if (!player.isShiftKeyDown() && !isPlate) return;

        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        Direction face = event.getFace();
        if (face == null) return;

        // 1. If clicking directly on an existing DisplayPropBlock that can stack/cluster this item, add to it!
        if (level.getBlockEntity(clickedPos) instanceof DisplayPropBlockEntity existing && existing.canAccept(stack)) {
            if (!level.isClientSide) {
                if (existing.addEntry(stack, player.getYRot(), level.random)) {
                    playPlaceSound(level, clickedPos, stack);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }

        // 2. Otherwise determine target placement BlockPos
        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPlaceContext placeCtx = new BlockPlaceContext(level, player, event.getHand(), stack, event.getHitVec());
        BlockPos targetPos = clickedState.canBeReplaced(placeCtx) ? clickedPos : clickedPos.relative(face);

        // If targetPos already has a compatible DisplayPropBlock (e.g., clicking side of floor next to it)
        if (level.getBlockEntity(targetPos) instanceof DisplayPropBlockEntity existingTarget && existingTarget.canAccept(stack)) {
            if (!level.isClientSide) {
                if (existingTarget.addEntry(stack, player.getYRot(), level.random)) {
                    playPlaceSound(level, targetPos, stack);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }

        BlockState targetState = level.getBlockState(targetPos);
        if (!targetState.canBeReplaced(placeCtx)) return;
        if (!level.mayInteract(player, targetPos)) return;

        // Require a supportive floor below (so items sit nicely on ground/tables/shelves rather than floating in midair)
        BlockPos belowPos = targetPos.below();
        BlockState belowState = level.getBlockState(belowPos);
        if (belowState.isAir() || belowState.getCollisionShape(level, belowPos).isEmpty()) return;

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
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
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
