package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers when the bellows animation started (client) and when it may be used again (server). */
public class BellowsBlockEntity extends BlockEntity {
    /** One full squeeze and release takes 1.5 seconds. */
    public static final int ANIMATION_TICKS = 30;

    long animStart = Long.MIN_VALUE / 2;
    long nextUse;
    private boolean inhaled = true;
    /** 0: nothing attached, 1: air flows through an open tuyere into the furnace, 2: the nozzle is blind. */
    private int mode;

    public BellowsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BELLOWS.get(), pos, state);
    }

    /** Block event 1 comes from the server and reaches every nearby client; the server side only relays it. */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != 1) {
            return super.triggerEvent(id, param);
        }
        if (level != null && level.isClientSide) {
            animStart = level.getGameTime();
            mode = param;
            inhaled = false;
            level.playLocalSound(worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.8F, 0.6F, false);
            level.playLocalSound(worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.9F, false);
        }
        return true;
    }

    /** Client tick: the bellows breathe in again when the squeeze is over. */
    void clientTick() {
        if (level != null && mode != 0) {
            long age = level.getGameTime() - animStart;
            if (age >= 1 && age <= ANIMATION_TICKS / 2) {
                emitAir();
            }
        }
        if (!inhaled && level != null && level.getGameTime() - animStart >= ANIMATION_TICKS / 2) {
            inhaled = true;
            level.playLocalSound(worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.5F, 0.9F, false);
            level.playLocalSound(worldPosition, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.4F, 0.7F, false);
        }
    }

    /**
     * Small puffs of air while the bellows are squeezed. With an open tuyere they stream from the bellows through
     * the nozzle into the furnace; with a blind nozzle they hit it and fly apart to the sides.
     */
    private void emitAir() {
        Direction d = getBlockState().getValue(BellowsBlock.FACING);
        double dx = d.getStepX();
        double dz = d.getStepZ();
        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 0.25;
        double cz = worldPosition.getZ() + 0.5;
        RandomSource r = level.random;
        if (mode == 1) {
            for (int i = 0; i < 2; i++) {
                double s = 0.2 + r.nextDouble() * 1.5;
                level.addParticle(ParticleTypes.CLOUD, cx + dx * s, cy + (r.nextDouble() - 0.5) * 0.06, cz + dz * s,
                        dx * 0.1, 0.0, dz * 0.1);
            }
            // the jet leaving the tuyere hole towards the fire
            level.addParticle(ParticleTypes.CLOUD, cx + dx * 1.55, cy, cz + dz * 1.55,
                    dx * 0.12 + (r.nextDouble() - 0.5) * 0.04, (r.nextDouble() - 0.5) * 0.04,
                    dz * 0.12 + (r.nextDouble() - 0.5) * 0.04);
        } else {
            for (int i = 0; i < 3; i++) {
                double angle = r.nextDouble() * 2 * Math.PI;
                double side = Math.cos(angle);
                double up = Math.sin(angle);
                level.addParticle(ParticleTypes.CLOUD, cx + dx * 0.1, cy, cz + dz * 0.1,
                        -dz * side * 0.09 - dx * 0.03, up * 0.09, dx * side * 0.09 - dz * 0.03);
            }
        }
    }
}
