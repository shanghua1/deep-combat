package dev.momo.fieldkit.armor;

import com.mojang.serialization.MapCodec;
import dev.momo.fieldkit.FieldKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WorkbenchBlock extends HorizontalDirectionalBlock implements EntityBlock {
    // 0 is a pre-0.5.8 bench, 1/2 are the bottom row, 3/4 the upper row.
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 4);
    private static final MapCodec<WorkbenchBlock> CODEC = simpleCodec(WorkbenchBlock::new);
    private WorkbenchBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, 0));
    }
    public WorkbenchBlock() { this(BlockBehaviour.Properties.of().strength(2.5F).noOcclusion().pushReaction(PushReaction.BLOCK)); }
    @Override protected MapCodec<WorkbenchBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) { states.add(FACING, PART); }

    private static BlockPos location(BlockPos anchor, Direction facing, int part) {
        return anchor.relative(facing.getClockWise(), (part - 1) % 2).above((part - 1) / 2);
    }

    private boolean hasRoom(Level level, BlockPos anchor, BlockState base, BlockPlaceContext context) {
        for (int part = 2; part <= 4; part++) {
            var pos = location(anchor, base.getValue(FACING), part);
            var existing = level.getBlockState(pos);
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !(context == null ? existing.isAir() : existing.canBeReplaced(context))
                    || !level.isUnobstructed(base.setValue(PART, part), pos, CollisionContext.empty())) return false;
        }
        return true;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(PART, 1);
        return hasRoom(context.getLevel(), context.getClickedPos(), state, context) ? state : null;
    }
    private void complete(Level level, BlockPos pos, BlockState state) {
        for (int part = 2; part <= 4; part++)
            level.setBlock(location(pos, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && state.getValue(PART) == 1) complete(level, pos, state);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (state.getValue(PART) != 0) return;
        if (hasRoom(level, pos, state, null)) {
            var base = state.setValue(PART, 1);
            level.setBlock(pos, base, Block.UPDATE_ALL);
            complete(level, pos, base);
        } else level.scheduleTick(pos, this, 100);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        int part = state.getValue(PART);
        if (level.isClientSide || next.is(this) || part == 0) return;
        Direction facing = state.getValue(FACING);
        var anchor = pos.relative(facing.getCounterClockWise(), (part - 1) % 2).below((part - 1) / 2);
        for (int i = 1; i <= 4; i++) {
            var at = location(anchor, facing, i);
            if (i != part && level.getBlockState(at) == state.setValue(PART, i)) level.removeBlock(at, false);
        }
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        if (part == 0) return strip(state.getValue(FACING), 0, 15.26, 4, 12);
        if (part <= 2) return strip(state.getValue(FACING), 0, 16, .2, 15.8);
        Direction facing = state.getValue(FACING);
        return Shapes.or(strip(facing, 0, 5.9, 2.2, 11.9), strip(facing, 0, 11.6, 12.8, 15.2),
                strip(facing, 12.1, 14.52, 5.6, 15.4));
    }
    private static VoxelShape strip(Direction facing, double bottom, double top, double front, double back) {
        return switch (facing) {
            case SOUTH -> Block.box(0, bottom, 16-back, 16, top, 16-front);
            case WEST -> Block.box(front, bottom, 0, back, top, 16);
            case EAST -> Block.box(16-back, bottom, 0, 16-front, top, 16);
            default -> Block.box(0, bottom, front, 16, top, back);
        };
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) <= 1 ? new Entity(pos, state) : null;
    }

    @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            var station = FieldKit.id("deep_combat_workbench");
            var provider = new net.minecraft.world.SimpleMenuProvider((id, inventory, owner) ->
                    new com.tacz.guns.inventory.GunSmithTableMenu(id, inventory, station), getName());
            server.openMenu(provider, buf -> buf.writeResourceLocation(station));
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || ArmorRefit.slots(stack).isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer server) ArmorRefit.open(server, pos);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    public static final class Entity extends BlockEntity {
        @Override public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel server && getBlockState().getValue(PART) == 0)
                server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
        public Entity(BlockPos pos, BlockState state) { super(FieldKit.WORKBENCH_ENTITY.get(), pos, state); }
    }
    public static final class Item extends net.minecraft.world.item.BlockItem {
        public Item(WorkbenchBlock block) { super(block, new Properties()); }
        @Override public net.minecraft.network.chat.Component getName(ItemStack stack) {
            return net.minecraft.network.chat.Component.translatable(getDescriptionId()).withColor(dev.momo.fieldkit.GearQuality.GOLD.text);
        }
    }
}
