package dev.ikfe.handmetallurgy;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Clay block with a vertical hole. Stack as many as you like, only the first one is required. */
public class ChimneyBlock extends Block {
    public static final BooleanProperty FIRED = BooleanProperty.create("fired");

    public ChimneyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FIRED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FIRED);
    }
}
