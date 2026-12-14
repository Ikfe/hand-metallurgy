package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Furnace parts are shaped by hand out of raw clay blocks:
 * shovel on top = chimney, shovel on a side = shutter, clay ball on a side = blind tuyere nozzle,
 * stick on that nozzle = pierced nozzle.
 */
public final class ShapingEvents {
    private ShapingEvents() {
    }

    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Direction face = event.getFace();
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();
        if (face == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);

        // Raw copper in hand, right-click the top of plain stone: the ore lies there, ready for the hammer.
        if (stack.is(Items.RAW_COPPER) && face == Direction.UP && state.is(Blocks.STONE)
                && level.getBlockState(pos.above()).canBeReplaced()) {
            if (!level.isClientSide) {
                level.setBlock(pos.above(), ModBlocks.LAID_ORE.get().defaultBlockState(), 3);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
            }
            finish(event, level);
            return;
        }
        // Hammer on the laid ore: it is crushed.
        if (stack.is(ModBlocks.HAMMER.get()) && state.is(ModBlocks.LAID_ORE.get())) {
            if (!level.isClientSide) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                Block.popResource(level, pos, new ItemStack(ModBlocks.CRUSHED_COPPER_ORE.get()));
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
                level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1.0F, 0.8F);
            }
            finish(event, level);
            return;
        }

        if (stack.is(ItemTags.SHOVELS) && state.is(Blocks.CLAY) && face != Direction.DOWN) {
            if (!level.isClientSide) {
                BlockState made;
                if (face == Direction.UP) {
                    // Inside the furnace (directly above the firebox or another chimney) the pipe is slim at once.
                    BlockState below = level.getBlockState(pos.below());
                    boolean inFurnace = below.is(ModBlocks.FURNACE_CORE.get()) || below.is(ModBlocks.CLAY_CHIMNEY.get());
                    made = ChimneyBlock.withArms(ModBlocks.CLAY_CHIMNEY.get().defaultBlockState()
                            .setValue(ChimneyBlock.WIDE, !inFurnace), level, pos);
                } else {
                    made = ModBlocks.CLAY_PLUG.get().defaultBlockState().setValue(PlugBlock.AXIS, face.getAxis());
                }
                level.setBlock(pos, made, 3);
                Block.popResourceFromFace(level, pos, face, new ItemStack(Items.CLAY_BALL));
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
            }
            finish(event, level);
        } else if (stack.is(Items.CLAY_BALL) && state.is(Blocks.CLAY) && face.getAxis().isHorizontal()) {
            if (!level.isClientSide) {
                level.setBlock(pos, ModBlocks.CLAY_TUYERE.get().defaultBlockState()
                        .setValue(TuyereBlock.FACING, face).setValue(TuyereBlock.OPEN, false), 3);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 0.9F);
            }
            finish(event, level);
        } else if (stack.is(Items.STICK) && state.is(ModBlocks.CLAY_TUYERE.get()) && !state.getValue(TuyereBlock.OPEN)) {
            if (!level.isClientSide) {
                if (state.getValue(TuyereBlock.FIRED)) {
                    player.displayClientMessage(Component.translatable("message.hand_metallurgy.tuyere.fired"), true);
                } else {
                    level.setBlock(pos, state.setValue(TuyereBlock.OPEN, true), 3);
                    level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F);
                }
            }
            finish(event, level);
        }
    }

    private static void finish(PlayerInteractEvent.RightClickBlock event, Level level) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
