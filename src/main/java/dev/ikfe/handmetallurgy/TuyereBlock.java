package dev.ikfe.handmetallurgy;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** Air inlet with a nozzle. The furnace turns it so that the nozzle points away from the fire. */
public class TuyereBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FIRED = BooleanProperty.create("fired");
    /** False: blind nozzle. True: the nozzle has been pierced with a stick and air can pass. */
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    public TuyereBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(FIRED, false).setValue(OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FIRED, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
