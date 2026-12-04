package dev.momo.fieldkit.storage;

import dev.momo.fieldkit.FieldKit;
import java.util.List;
import dev.momo.fieldkit.ground.GroundGearMenu;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.menu.GearGrid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;

public final class JunkBox extends ChestBlock {
    public final String skin;

    public JunkBox(String skin) {
        super(Properties.of().strength(2.5f).noOcclusion().pushReaction(PushReaction.BLOCK), () -> FieldKit.JUNK_ENTITY.get());
        this.skin = skin;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context).setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(TYPE, ChestType.LEFT);
        var side = getConnectedDirection(state);
        var second = context.getClickedPos().relative(side);
        var level = context.getLevel();
        if (!level.getWorldBorder().isWithinBounds(second) || !level.getBlockState(second).canBeReplaced(context)
                || !level.isUnobstructed(state.setValue(TYPE, ChestType.RIGHT), second,
                    net.minecraft.world.phys.shapes.CollisionContext.empty())) return null;
        return state;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        var second = pos.relative(getConnectedDirection(state));
        level.setBlock(second, state.setValue(TYPE, ChestType.RIGHT)
                .setValue(WATERLOGGED, level.getFluidState(second).getType() == Fluids.WATER), Block.UPDATE_ALL);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        // Both halves belong to the same placed item, even beside another identical case.
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (level.isClientSide || next.is(this) || state.getValue(TYPE) == ChestType.SINGLE) return;
        var second = pos.relative(getConnectedDirection(state));
        var mate = level.getBlockState(second);
        if (mate.is(this) && mate.getValue(TYPE) == state.getValue(TYPE).getOpposite()
                && mate.getValue(FACING) == state.getValue(FACING)) level.removeBlock(second, false);
    }

    @Override protected net.minecraft.world.MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        var anchor = state.getValue(TYPE) == ChestType.RIGHT ? pos.relative(getConnectedDirection(state)) : pos;
        var other = anchor.relative(state.getValue(FACING).getClockWise());
        if (!(level.getBlockEntity(anchor) instanceof Entity box) || !(level.getBlockEntity(other) instanceof Entity)
                || isChestBlockedAt(level, anchor) || isChestBlockedAt(level, other)) return null;
        var name = box.hasCustomName() ? box.getDisplayName() : getName();
        return new net.minecraft.world.SimpleMenuProvider((id, inventory, player) ->
                box.canOpen(player) ? new GroundGearMenu(id, inventory, box) : null, name);
    }

    @Override public Entity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    public static final class Entity extends ChestBlockEntity {
        public boolean opened;
        public long transitionTick = Long.MIN_VALUE;
        private final GearGrid grid;
        private final ContainerOpenersCounter viewers = new ContainerOpenersCounter() {
            @Override protected void onOpen(Level level, BlockPos pos, BlockState state) {
                level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, .5f, 1f);
            }
            @Override protected void onClose(Level level, BlockPos pos, BlockState state) {
                level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, .5f, 1f);
            }
            @Override protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int old, int count) {
                level.blockEvent(pos, state.getBlock(), 1, count);
            }
            @Override protected boolean isOwnContainer(Player player) {
                return player.containerMenu instanceof GroundGearMenu menu && menu.views(Entity.this);
            }
        };
        public Entity(BlockPos pos, BlockState state) {
            super(FieldKit.JUNK_ENTITY.get(), pos, state);
            setItems(net.minecraft.core.NonNullList.withSize(getContainerSize(), ItemStack.EMPTY));
            grid = new GearGrid(this, 0, LoadoutLayout.JUNK_BOX.getFirst().shape());
        }
        @Override public int getContainerSize() { return getBlockState().getValue(TYPE) == ChestType.RIGHT ? 0 : 63; }
        @Override public boolean canPlaceItem(int index, ItemStack stack) {
            return index >= 0 && index < getContainerSize() && !grid.covered(index) && grid.mayPlace(index, stack);
        }
        @Override public void startOpen(Player player) {
            if (!isRemoved() && !player.isSpectator()) viewers.incrementOpeners(player, level, worldPosition, getBlockState());
        }
        @Override public void stopOpen(Player player) {
            if (!isRemoved() && !player.isSpectator()) viewers.decrementOpeners(player, level, worldPosition, getBlockState());
        }
        @Override public void recheckOpen() {
            if (!isRemoved()) viewers.recheckOpeners(level, worldPosition, getBlockState());
        }
        @Override public boolean triggerEvent(int id, int count) {
            if (id == 1 && opened != (count > 0) && level != null) {
                opened = count > 0;
                transitionTick = level.getGameTime();
            }
            return super.triggerEvent(id, count);
        }
    }

    public static final class Item extends BlockItem implements dev.momo.fieldkit.GearStorage {
        public List<dev.momo.fieldkit.layout.SlotGroup> compartments(){return LoadoutLayout.JUNK_BOX;}
        public int capacity(){return 63;}
        public int gridWidth(){return 9*18;}
        public int gridHeight(){return 7*18;}
        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
            return dev.momo.fieldkit.GearStorage.openHeld(level,player,hand);
        }
        @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
            var player=context.getPlayer();
            if (player!=null && !player.isSecondaryUseActive()) return use(context.getLevel(),player,context.getHand()).getResult();
            return super.useOn(context);
        }

        public Item(JunkBox box) { super(box, new Properties().stacksTo(1)); }
        public dev.momo.fieldkit.GearQuality quality() {
            return ((JunkBox)getBlock()).skin.equals("silver_alu")
                ? dev.momo.fieldkit.GearQuality.PURPLE : dev.momo.fieldkit.GearQuality.GOLD;
        }
        public int defaultGrams() {
            return ((JunkBox)getBlock()).skin.equals("silver_alu") ? 6500 : 6800;
        }
        @Override public Component getName(ItemStack stack) {
            return Component.translatable(getDescriptionId()).withColor(quality().text);
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            lines.add(Component.translatable("color.fieldkit.junk_box_" + ((JunkBox)getBlock()).skin).withColor(0xaaaaaa));
        }
    }
}
