package dev.ikfe.handmetallurgy;

import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Slim clay pipe (12x12 outside, 8x8 hole). Where clay touches it on the side, it grows
 * arms (and corner fillers) and joins that clay without gaps.
 */
public class ChimneyBlock extends Block {
    public static final BooleanProperty FIRED = BooleanProperty.create("fired");
    /** True: a full block with a hole in the top (first carving). False: the slim pipe. */
    public static final BooleanProperty WIDE = BooleanProperty.create("wide");
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    private static final VoxelShape[] SHAPES = new VoxelShape[16];

    static {
        for (int i = 0; i < 16; i++) {
            boolean n = (i & 1) != 0;
            boolean e = (i & 2) != 0;
            boolean s = (i & 4) != 0;
            boolean w = (i & 8) != 0;
            VoxelShape shape = Shapes.or(Block.box(2, 0, 2, 14, 16, 4), Block.box(2, 0, 12, 14, 16, 14),
                    Block.box(2, 0, 4, 4, 16, 12), Block.box(12, 0, 4, 14, 16, 12));
            if (n) shape = Shapes.or(shape, Block.box(2, 0, 0, 14, 16, 2));
            if (e) shape = Shapes.or(shape, Block.box(14, 0, 2, 16, 16, 14));
            if (s) shape = Shapes.or(shape, Block.box(2, 0, 14, 14, 16, 16));
            if (w) shape = Shapes.or(shape, Block.box(0, 0, 2, 2, 16, 14));
            if (n && w) shape = Shapes.or(shape, Block.box(0, 0, 0, 2, 16, 2));
            if (n && e) shape = Shapes.or(shape, Block.box(14, 0, 0, 16, 16, 2));
            if (s && e) shape = Shapes.or(shape, Block.box(14, 0, 14, 16, 16, 16));
            if (s && w) shape = Shapes.or(shape, Block.box(0, 0, 14, 2, 16, 16));
            SHAPES[i] = shape;
        }
    }

    public ChimneyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FIRED, false).setValue(WIDE, false)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FIRED, WIDE, NORTH, EAST, SOUTH, WEST);
    }

    private static BooleanProperty property(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    private static boolean connects(BlockState state) {
        return state.is(Blocks.CLAY) || state.is(ModBlocks.FIRED_CLAY.get());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withArms(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    /** Sets the arms of the slim pipe towards the clay around it. */
    public static BlockState withArms(BlockState state, LevelAccessor level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(property(direction), connects(level.getBlockState(pos.relative(direction))));
        }
        return state;
    }

    /** A shovel on a side of the wide chimney squeezes it into the slim pipe. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ItemTags.SHOVELS) && state.getValue(WIDE) && !state.getValue(FIRED)
                && hit.getDirection().getAxis().isHorizontal()) {
            if (!level.isClientSide) {
                level.setBlock(pos, withArms(state.setValue(WIDE, false), level, pos), 3);
                Block.popResourceFromFace(level, pos, hit.getDirection(), new ItemStack(Items.CLAY_BALL));
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(property(direction), connects(neighborState));
        }
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(WIDE)) {
            return Shapes.block();
        }
        int index = (state.getValue(NORTH) ? 1 : 0) | (state.getValue(EAST) ? 2 : 0)
                | (state.getValue(SOUTH) ? 4 : 0) | (state.getValue(WEST) ? 8 : 0);
        return SHAPES[index];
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
