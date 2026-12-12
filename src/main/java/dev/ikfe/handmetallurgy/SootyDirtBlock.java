package dev.ikfe.handmetallurgy;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Earth covering a charcoal clamp: soot 1 while burning, soot 2 when the charcoal is ready. */
public class SootyDirtBlock extends Block {
    public static final IntegerProperty SOOT = IntegerProperty.create("soot", 1, 2);

    public SootyDirtBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SOOT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SOOT);
    }
}
