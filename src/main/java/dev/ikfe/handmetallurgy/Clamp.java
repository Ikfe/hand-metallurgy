package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** One burning (or finished) charcoal clamp. */
public class Clamp {
    public static final int MAX_LOGS = 64;
    public static final TagKey<Block> COVER = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(HandMetallurgy.MOD_ID, "clamp_cover"));

    final Set<BlockPos> logs;
    /** Cover and pile positions that get hot while they still hold earth, wood or charcoal. */
    final Set<BlockPos> heat;
    final int size;
    int age;
    double loss;

    Clamp(Set<BlockPos> logs, Set<BlockPos> heat, int size, int age, double loss) {
        this.logs = logs;
        this.heat = heat;
        this.size = size;
        this.age = age;
        this.loss = loss;
    }

    /** 2 minutes for one log, 15 minutes for 64. */
    int burnTime() {
        return scale(2 * 60 * 20, 15 * 60 * 20);
    }

    /** Stays hot when ready: 1 minute for one log, 5 minutes for 64. */
    int coolTime() {
        return scale(60 * 20, 5 * 60 * 20);
    }

    private int scale(int one, int full) {
        return one + (int) Math.round((full - one) * (size - 1) / (double) (MAX_LOGS - 1));
    }

    /** Remembers the pile and the earth touching it (the ground below is not heated). */
    void collectHeat(Level level) {
        for (BlockPos pos : logs) {
            heat.add(pos);
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (dir != Direction.DOWN && level.getBlockState(next).is(COVER)) {
                    heat.add(next.immutable());
                }
            }
        }
    }

    public static boolean isWood(BlockState state) {
        return state.is(BlockTags.LOGS_THAT_BURN);
    }

    /** All connected logs, or an empty set when the pile is bigger than allowed. */
    public static Set<BlockPos> findPile(Level level, BlockPos start) {
        Set<BlockPos> found = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        found.add(start.immutable());
        queue.add(start.immutable());
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (isWood(level.getBlockState(next)) && found.add(next)) {
                    if (found.size() > MAX_LOGS) {
                        return new HashSet<>();
                    }
                    queue.add(next);
                }
            }
        }
        return found;
    }

    /** Number of log faces that let air in. The ground below may be any solid block. */
    public static int openFaces(Level level, Set<BlockPos> pile) {
        int open = 0;
        for (BlockPos pos : pile) {
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (pile.contains(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                boolean sealed = state.is(COVER)
                        || dir == Direction.DOWN && state.isFaceSturdy(level, next, Direction.UP);
                if (!sealed) {
                    open++;
                }
            }
        }
        return open;
    }
}
