package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ClampEvents {
    private static final int STEP = 10;                    // ticks between updates
    private static final int GRACE = 30 * 20;              // time to close the lighting hole
    private static final int WARM_AFTER = 10 * 20;         // earth starts to hurt a little
    private static final int HOT_AFTER = 60 * 20;          // earth hurts like fire
    private static final double OPEN_FACE_LOSS = 0.5;      // share lost if one face stays open all along
    private static final ParticleOptions BLUE_HAZE =
            new DustParticleOptions(new Vector3f(0.55F, 0.68F, 0.9F), 2.0F);

    private ClampEvents() {
    }

    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.FLINT_AND_STEEL) && !stack.is(Items.FIRE_CHARGE)) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!Clamp.isWood(level.getBlockState(pos))) {
            return;
        }
        Set<BlockPos> pile = Clamp.findPile(level, pos);
        // Logs that are not mostly covered burn as usual.
        if (pile.isEmpty() || Clamp.openFaces(level, pile) * 2 > outerFaces(pile)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        Player player = event.getEntity();
        ClampData data = ClampData.get(server);
        if (data.clamps.stream().anyMatch(c -> c.logs.stream().anyMatch(pile::contains))) {
            player.displayClientMessage(Component.translatable("message.hand_metallurgy.already_lit"), true);
            return;
        }
        Clamp lit = new Clamp(pile, new LinkedHashSet<>(), pile.size(), 0, 0);
        lit.collectHeat(server);
        data.clamps.add(lit);
        data.setDirty();
        server.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (stack.is(Items.FIRE_CHARGE)) {
            stack.consume(1, player);
        } else {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
        }
        player.displayClientMessage(Component.translatable("message.hand_metallurgy.lit"), true);
    }

    private static int outerFaces(Set<BlockPos> pile) {
        int faces = 0;
        for (BlockPos pos : pile) {
            for (Direction dir : Direction.values()) {
                if (!pile.contains(pos.relative(dir))) {
                    faces++;
                }
            }
        }
        return faces;
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % STEP != 0) {
            return;
        }
        ClampData data = ClampData.get(level);
        Iterator<Clamp> iterator = data.clamps.iterator();
        while (iterator.hasNext()) {
            Clamp clamp = iterator.next();
            // Paused while any part of the clamp is unloaded.
            if (!clamp.logs.stream().allMatch(level::isLoaded) || !clamp.heat.stream().allMatch(level::isLoaded)) {
                continue;
            }
            int burnTime = clamp.burnTime();
            boolean ready = clamp.age >= burnTime;
            clamp.logs.removeIf(p -> ready
                    ? !level.getBlockState(p).is(ModBlocks.CHARCOAL_HEAP.get())
                    : !Clamp.isWood(level.getBlockState(p)));
            clamp.age += STEP;
            data.setDirty();
            if (!ready && clamp.logs.isEmpty() || clamp.age >= burnTime + clamp.coolTime()) {
                iterator.remove();
                continue;
            }
            if (!ready) {
                clamp.collectHeat(level);
                if (clamp.age > GRACE) {
                    double perStep = OPEN_FACE_LOSS * STEP / (burnTime - GRACE);
                    clamp.loss = Math.min(1.0, clamp.loss + Clamp.openFaces(level, clamp.logs) * perStep);
                }
                if (clamp.age >= burnTime) {
                    soot(level, clamp, 2, 1.0F);
                    finish(level, clamp);
                } else if (clamp.age % 200 == 0 && clamp.age >= burnTime / 3) {
                    soot(level, clamp, 1, clamp.age >= burnTime * 2 / 3 ? 0.6F : 0.2F);
                }
            }
            burnTouching(level, clamp);
            smoke(level, clamp);
        }
    }

    /** Contact damage from hot earth and charcoal. Fire damage without setting anyone alight. */
    private static void burnTouching(ServerLevel level, Clamp clamp) {
        if (clamp.age < WARM_AFTER) {
            return;
        }
        boolean cooling = clamp.age >= clamp.burnTime();
        boolean hot = clamp.age >= HOT_AFTER;
        if (!hot && clamp.age % 40 != 0) {
            return;
        }
        Set<LivingEntity> touching = new LinkedHashSet<>();
        for (BlockPos pos : clamp.heat) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Clamp.COVER) || Clamp.isWood(state) || state.is(ModBlocks.CHARCOAL_HEAP.get())) {
                touching.addAll(level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.05)));
            }
        }
        for (LivingEntity entity : touching) {
            // While cooling down the heat does half the damage of fire.
            entity.hurt(level.damageSources().inFire(), cooling ? 0.5F : 1.0F);
        }
    }

    /** Stains the earth around and above the pile. */
    private static void soot(ServerLevel level, Clamp clamp, int stage, float chance) {
        RandomSource random = level.getRandom();
        for (BlockPos pos : clamp.logs) {
            for (Direction dir : Direction.values()) {
                if (dir == Direction.DOWN) {
                    continue;
                }
                BlockPos next = pos.relative(dir);
                BlockState state = level.getBlockState(next);
                if (state.is(Clamp.COVER) && random.nextFloat() < chance) {
                    level.setBlockAndUpdate(next, ModBlocks.SOOTY_DIRT.get().defaultBlockState()
                            .setValue(SootyDirtBlock.SOOT, stage));
                }
            }
        }
    }

    private static void finish(ServerLevel level, Clamp clamp) {
        List<BlockPos> order = new ArrayList<>(clamp.logs);
        // The random part keeps small piles fair: half a log lost means a 50% chance.
        int burnt = Math.min(order.size(), (int) (order.size() * clamp.loss + level.getRandom().nextDouble()));
        for (int i = 0; i < burnt; i++) {
            BlockPos gone = order.remove(level.getRandom().nextInt(order.size()));
            level.setBlockAndUpdate(gone, Blocks.AIR.defaultBlockState());
            clamp.logs.remove(gone);
        }
        for (BlockPos pos : order) {
            level.setBlockAndUpdate(pos, ModBlocks.CHARCOAL_HEAP.get().defaultBlockState());
        }
    }

    /** White and thick at first, then dark grey, then a thin bluish haze when ready. */
    private static void smoke(ServerLevel level, Clamp clamp) {
        List<BlockPos> tops = clamp.logs.stream().filter(p -> !clamp.logs.contains(p.above())).toList();
        if (tops.isEmpty()) {
            return;
        }
        ParticleOptions type;
        int puffs;
        if (clamp.age >= clamp.burnTime()) {
            type = BLUE_HAZE;
            puffs = 2;
        } else if (clamp.age >= clamp.burnTime() / 3) {
            type = ParticleTypes.LARGE_SMOKE;
            puffs = 4;
        } else {
            type = ParticleTypes.CAMPFIRE_COSY_SMOKE;
            puffs = 3;
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < puffs; i++) {
            BlockPos.MutableBlockPos out = tops.get(random.nextInt(tops.size())).mutable().move(Direction.UP);
            for (int up = 0; up < 3 && !level.getBlockState(out).isAir(); up++) {
                out.move(Direction.UP);
            }
            double x = out.getX() + random.nextDouble();
            double y = out.getY() + 0.1 + (type == BLUE_HAZE ? random.nextDouble() * 1.5 : 0);
            double z = out.getZ() + random.nextDouble();
            for (ServerPlayer player : level.players()) {
                level.sendParticles(player, type, true, x, y, z, 0, 0.0, 1.0, 0.0, 0.05);
            }
        }
    }
}
