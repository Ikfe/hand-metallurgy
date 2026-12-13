package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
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
            inhaled = false;
            level.playLocalSound(worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.8F, 0.6F, false);
            level.playLocalSound(worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.9F, false);
        }
        return true;
    }

    /** Client tick: the bellows breathe in again when the squeeze is over. */
    void clientTick() {
        if (!inhaled && level != null && level.getGameTime() - animStart >= ANIMATION_TICKS / 2) {
            inhaled = true;
            level.playLocalSound(worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.5F, 0.9F, false);
            level.playLocalSound(worldPosition, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.4F, 0.7F, false);
        }
    }
}
