package dev.ikfe.handmetallurgy;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.core.Direction;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Low clay tray (a quarter of a block) that sits on a clay block. Charcoal lies in it and the crucible
 * stands in the middle. heat = fire colour, fuel = how much charcoal is visible, lit = flames shown,
 * fired = unfired or baked clay.
 */
public class FurnaceCoreBlock extends Block implements EntityBlock {
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 4);
    public static final IntegerProperty FUEL = IntegerProperty.create("fuel", 0, 3);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final IntegerProperty ASH = IntegerProperty.create("ash", 0, 2);
    /** 0: none, 1: raw crucible, 2: fired crucible. */
    public static final IntegerProperty CRUCIBLE = IntegerProperty.create("crucible", 0, 2);
    /** 0: empty, 1-4: crushed ore, 5-8: molten, 9-12: cooled copper (the number is the fill level). */
    public static final IntegerProperty CONTENT = IntegerProperty.create("content", 0, 12);
    public static final BooleanProperty FIRED = BooleanProperty.create("fired");
    private static final int[] LIT_LIGHT = {8, 15, 15, 15, 15};
    private static final int[] EMBER_LIGHT = {0, 4, 7, 10, 12};

    /** A burning fire is as bright as it gets (15, like lava or vanilla fire); embers are dimmer. */
    public static int light(BlockState state) {
        int heat = state.getValue(HEAT);
        return state.getValue(LIT) ? LIT_LIGHT[heat] : EMBER_LIGHT[heat];
    }

    private static final VoxelShape TRAY = Block.box(0, 0, 0, 16, 4, 16);

    public FurnaceCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HEAT, 0).setValue(FUEL, 0)
                .setValue(LIT, false).setValue(FIRED, false).setValue(ASH, 0)
                .setValue(CRUCIBLE, 0).setValue(CONTENT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEAT, FUEL, LIT, FIRED, ASH, CRUCIBLE, CONTENT);
    }

    /** The whole cell can be aimed at (to reach the tray through the window), but you can walk over the tray. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        return TRAY;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FurnaceCoreBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.FURNACE_CORE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((FurnaceCoreBlockEntity) be).serverTick((ServerLevel) lvl);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FurnaceCoreBlockEntity core)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(ModBlocks.CRUSHED_COPPER_ORE.get())) {
            // Ore alone is not smelted: it has to be mixed with crushed charcoal first.
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace.needs_mix"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(ModBlocks.COPPER_MIX.get())) {
            if (!level.isClientSide && core.loadOre(player)) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.6F, 1.3F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean rawCrucible = stack.is(ModBlocks.RAW_CRUCIBLE.asItem());
        if (rawCrucible || stack.is(ModBlocks.CRUCIBLE.asItem())) {
            if (!level.isClientSide && core.placeCrucible(player, !rawCrucible)) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean poker = stack.is(ModBlocks.POKER.get());
        if (poker || stack.is(ItemTags.SHOVELS)) {
            if (!level.isClientSide) {
                if (core.ash == 0) {
                    player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace.no_ash"), true);
                } else if (!poker && core.hasCoal()) {
                    // A shovel would scoop the charcoal out with the ash.
                    player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace.wait_coal"), true);
                } else {
                    // The poker takes one piece per click, the shovel all of it. Ash is thrown towards the player.
                    int taken = core.takeAsh(poker ? 1 : Integer.MAX_VALUE);
                    Direction toPlayer = hit.getDirection().getAxis().isHorizontal()
                            ? hit.getDirection() : player.getDirection().getOpposite();
                    ejectAsh(level, pos, toPlayer, taken);
                    if (poker) {
                        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                    }
                    level.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.CHARCOAL)) {
            if (!level.isClientSide) {
                if (core.addCharcoal()) {
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
                } else {
                    player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace.full"), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            if (!level.isClientSide && core.ignite(player)) {
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (stack.is(Items.FIRE_CHARGE)) {
                    stack.consume(1, player);
                } else {
                    stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static void ejectAsh(Level level, BlockPos pos, Direction dir, int count) {
        eject(level, pos, dir, new ItemStack(ModBlocks.ASH.get(), count));
    }

    /** Throws an item out of the firebox towards the player. */
    private static void eject(Level level, BlockPos pos, Direction dir, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, pos.getX() + 0.5 + dir.getStepX() * 0.7, pos.getY() + 0.3,
                pos.getZ() + 0.5 + dir.getStepZ() * 0.7, stack,
                dir.getStepX() * 0.15, 0.1, dir.getStepZ() * 0.15);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FurnaceCoreBlockEntity core) {
            if (player.isShiftKeyDown() && core.crucible != 0) {
                // Sneak + empty hand: take the cold crucible out. Hot ones need tongs (coming later).
                if (core.canTakeOut(player)) {
                    Direction toPlayer = hit.getDirection().getAxis().isHorizontal()
                            ? hit.getDirection() : player.getDirection().getOpposite();
                    for (ItemStack out : core.takeOut()) {
                        eject(level, pos, toPlayer, out);
                    }
                    level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.6F, 1.2F);
                }
            } else {
                core.report(player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof FurnaceCoreBlockEntity core) {
            if (core.charcoal > 0) {
                Block.popResource(level, pos, new ItemStack(Items.CHARCOAL, core.charcoal));
            }
            if (core.ash > 0) {
                Block.popResource(level, pos, new ItemStack(ModBlocks.ASH.get(), core.ash));
            }
            if (core.crucible != 0) {
                for (ItemStack out : core.takeOut()) {
                    Block.popResource(level, pos, out);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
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
