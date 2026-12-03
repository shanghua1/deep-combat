package dev.momo.fieldkit.ground;

import dev.momo.fieldkit.GearItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GearBlock extends Block implements EntityBlock {
    private final GearItem.Mount mount;
    private final VoxelShape alongZ;
    private final VoxelShape alongX;
    public GearBlock(GearItem.Mount mount) {
        super(Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.55F).sound(SoundType.WOOL).noOcclusion());
        this.mount = mount;
        boolean rig = mount == GearItem.Mount.RIG;
        alongZ = rig ? box(3, 0, 3, 13, 11.25, 11) : box(2.5, 0, 3.25, 13.5, 13.25, 13.75);
        alongX = rig ? box(3, 0, 3, 11, 11.25, 13) : box(3.25, 0, 2.5, 13.75, 13.25, 13.5);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }
    public GearItem.Mount mount() { return mount; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (facing == Direction.NORTH) return alongZ;
        if (facing == Direction.WEST) return alongX;
        VoxelShape original = facing == Direction.SOUTH ? alongZ : alongX;
        var bounds = original.bounds();
        return net.minecraft.world.phys.shapes.Shapes.box(1-bounds.maxX, 0, 1-bounds.maxZ, 1-bounds.minX, bounds.maxY, 1-bounds.minZ);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new GearBlockEntity(pos, state); }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GearBlockEntity gear) {
            if(asItem()==dev.momo.fieldkit.FieldKit.RIG.get() || asItem()==dev.momo.fieldkit.FieldKit.BAG.get()) player.openMenu(gear);
            else player.openMenu(gear,buf->buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(asItem())));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof GearBlockEntity gear && !gear.isEmpty()) {
            popResource(level, pos, getCloneItemStack(level, pos, state));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof GearBlockEntity gear) stack.applyComponents(gear.collectComponents());
        return stack;
    }
}
