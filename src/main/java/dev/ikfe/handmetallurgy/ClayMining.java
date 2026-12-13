package dev.ikfe.handmetallurgy;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Mining speed of our clay parts: raw ones break like clay (shovel), fired ones like terracotta (pickaxe). */
final class ClayMining {
    private ClayMining() {
    }

    static float progress(boolean fired, Player player) {
        BlockState like = fired ? Blocks.TERRACOTTA.defaultBlockState() : Blocks.CLAY.defaultBlockState();
        float hardness = fired ? 1.25F : 0.6F;
        int penalty = player.hasCorrectToolForDrops(like) ? 30 : 100;
        return player.getDestroySpeed(like) / hardness / penalty;
    }
}
