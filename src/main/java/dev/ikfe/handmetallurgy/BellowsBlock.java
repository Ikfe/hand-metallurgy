package dev.ikfe.handmetallurgy;

import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Bellows: stand it against the tuyere nozzle and right-click to blow air into the fire. */
public class BellowsBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BellowsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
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
        if (!level.isClientSide) {
            Direction facing = state.getValue(FACING);
            BlockPos tuyere = pos.relative(facing);
            BlockState nozzle = level.getBlockState(tuyere);
            if (nozzle.is(ModBlocks.CLAY_TUYERE.get())
                    && level.getBlockEntity(tuyere.relative(facing)) instanceof FurnaceCoreBlockEntity core) {
                if (!FurnaceCoreBlockEntity.allBaked(level, core.getBlockPos())) {
                    player.displayClientMessage(Component.translatable("message.hand_metallurgy.bellows.unbaked"), true);
                } else if (!nozzle.getValue(TuyereBlock.OPEN)) {
                    player.displayClientMessage(Component.translatable("message.hand_metallurgy.bellows.blind"), true);
                } else {
                    core.pump(level.getGameTime());
                }
            }
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
