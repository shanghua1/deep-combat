package dev.momo.fieldkit.armor;

import com.mojang.serialization.MapCodec;
import dev.momo.fieldkit.FieldKit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PlateBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape NORTH_SOUTH = Block.box(3, 0, 6, 13, 9, 10);
    private static final VoxelShape EAST_WEST = Block.box(6, 0, 3, 10, 9, 13);
    private static final MapCodec<PlateBlock> CODEC = simpleCodec(PlateBlock::new);
    public PlateBlock(Properties properties) { super(properties); }
    public PlateBlock() { this(Properties.of().strength(.5f).noOcclusion()); }
    @Override protected MapCodec<PlateBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) { states.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST, WEST -> EAST_WEST;
            default -> NORTH_SOUTH;
        };
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        var item = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof Entity entity) item.applyComponents(entity.collectComponents());
        return item;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Entity) {
            var plate = getCloneItemStack(level, pos, state);
            if (level.removeBlock(pos, false)) player.getInventory().placeItemBackInInventory(plate);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    public static final class Entity extends BlockEntity {
        public Entity(BlockPos pos, BlockState state) { super(FieldKit.PLATE_ENTITY.get(), pos, state); }
    }
}
