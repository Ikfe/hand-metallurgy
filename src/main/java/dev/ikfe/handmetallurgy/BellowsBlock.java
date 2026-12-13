package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Bellows: stand it against the tuyere nozzle and right-click to blow air into the fire.
 * The squeeze is animated (BellowsRenderer) and takes 1.5 seconds, which is also the cooldown.
 */
public class BellowsBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    // Bounding boxes for the four facings (the back plate sits against the tuyere).
    private static final VoxelShape SHAPE_SOUTH = Block.box(2, 0, 0, 14, 14, 13);
    private static final VoxelShape SHAPE_NORTH = Block.box(2, 0, 3, 14, 14, 16);
    private static final VoxelShape SHAPE_EAST = Block.box(0, 0, 2, 13, 14, 14);
    private static final VoxelShape SHAPE_WEST = Block.box(3, 0, 2, 16, 14, 14);

    public BellowsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    /** The bellows are drawn by the block entity renderer, so that they can move smoothly. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BellowsBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (!level.isClientSide || type != ModBlockEntities.BELLOWS.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((BellowsBlockEntity) be).clientTick();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face.getOpposite() : context.getHorizontalDirection();
        // Against a furnace that is not baked yet the bellows cannot be placed.
        BlockPos tuyere = context.getClickedPos().relative(facing);
        Level level = context.getLevel();
        if (level.getBlockState(tuyere).is(ModBlocks.CLAY_TUYERE.get())
                && level.getBlockState(tuyere.relative(facing)).is(ModBlocks.FURNACE_CORE.get())
                && !FurnaceCoreBlockEntity.allBaked(level, tuyere.relative(facing))) {
            if (level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.hand_metallurgy.bellows.unbaked"), true);
            }
            return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        long now = level.getGameTime();
        BellowsBlockEntity self = level.getBlockEntity(pos) instanceof BellowsBlockEntity b ? b : null;
        if (self != null && now < self.nextUse) {
            return InteractionResult.CONSUME;   // still squeezing: the cooldown is the animation time
        }
        int mode = 0;
        Direction facing = state.getValue(FACING);
        BlockPos tuyere = pos.relative(facing);
        BlockState nozzle = level.getBlockState(tuyere);
        if (nozzle.is(ModBlocks.CLAY_TUYERE.get())
                && level.getBlockEntity(tuyere.relative(facing)) instanceof FurnaceCoreBlockEntity core) {
            if (!FurnaceCoreBlockEntity.allBaked(level, core.getBlockPos())) {
                player.displayClientMessage(Component.translatable("message.hand_metallurgy.bellows.unbaked"), true);
                return InteractionResult.CONSUME;
            }
            if (nozzle.getValue(TuyereBlock.OPEN)) {
                core.pump(now);
                mode = 1;
            } else {
                // Blind nozzle: the bellows still work, but no air reaches the fire.
                player.displayClientMessage(Component.translatable("message.hand_metallurgy.bellows.blind"), true);
                mode = 2;
            }
        }
        if (self != null) {
            self.nextUse = now + BellowsBlockEntity.ANIMATION_TICKS;
        }
        level.blockEvent(pos, this, 1, mode);
        return InteractionResult.CONSUME;
    }

    /** Relays the animation event to the block entity (on the server it makes the event reach the clients). */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        super.triggerEvent(state, level, pos, id, param);
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }
}
