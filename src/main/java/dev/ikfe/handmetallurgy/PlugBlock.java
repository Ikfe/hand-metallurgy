package dev.ikfe.handmetallurgy;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One-use clay shutter with a hole in the middle: closes the loading window and lets you watch the fire. */
public class PlugBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty FIRED = BooleanProperty.create("fired");

    /** The hole really is a hole: aim and click through it at what is behind. */
    private static final VoxelShape SHAPE_Z = Shapes.or(
            Block.box(0, 12, 0, 16, 16, 16), Block.box(0, 0, 0, 16, 4, 16),
            Block.box(0, 4, 0, 4, 12, 16), Block.box(12, 4, 0, 16, 12, 16));
    private static final VoxelShape SHAPE_X = Shapes.or(
            Block.box(0, 12, 0, 16, 16, 16), Block.box(0, 0, 0, 16, 4, 16),
            Block.box(0, 4, 0, 16, 12, 4), Block.box(0, 4, 12, 16, 12, 16));

    public PlugBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(FIRED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, FIRED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? SHAPE_X : SHAPE_Z;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return ClayMining.progress(state.getValue(FIRED), player);
    }

    /** Fired clay sounds like terracotta (stone), raw clay keeps its soft sound. */
    @Override
    public SoundType getSoundType(BlockState state) {
        return state.getValue(FIRED) ? SoundType.STONE : super.getSoundType(state);
    }
}
