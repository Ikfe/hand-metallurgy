package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** 4+ clay balls in hand, right-click the top of a clay block: a clay firebox tray appears on it. */
public final class TrayEvents {
    private static final int CLAY_COST = 4;

    private TrayEvents() {
    }

    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.CLAY_BALL) || stack.getCount() < CLAY_COST || event.getFace() != Direction.UP) {
            return;
        }
        Level level = event.getLevel();
        BlockPos base = event.getPos();
        BlockState below = level.getBlockState(base);
        if (!below.is(Blocks.CLAY) && !below.is(ModBlocks.FIRED_CLAY.get())) {
            return;
        }
        BlockPos above = base.above();
        if (!level.getBlockState(above).canBeReplaced()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide) {
            return;
        }
        level.setBlock(above, ModBlocks.FURNACE_CORE.get().defaultBlockState(), 3);
        stack.consume(CLAY_COST, event.getEntity());
        level.playSound(null, above, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
    }
}
