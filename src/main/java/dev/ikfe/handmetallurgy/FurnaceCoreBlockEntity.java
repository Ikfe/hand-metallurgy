package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** State of one clay furnace: fuel, temperature, structure check and baking of the clay. */
public class FurnaceCoreBlockEntity extends BlockEntity {
    public static final int MAX_CHARCOAL = 8;
    private static final double CHARCOAL_BURN = 1200;       // ticks per piece without bellows
    private static final int BAKE_WALLS = 3 * 60 * 20;      // time above BAKE_TEMP to bake the walls
    private static final int BAKE_PLUG = 60 * 20;           // time above BAKE_TEMP to bake the plug
    private static final double BAKE_TEMP = 600;
    private static final double AMBIENT = 20;

    double temp = AMBIENT;
    double burnLeft;
    double bellows;
    int charcoal;
    int wallBake;
    int plugBake;
    boolean lit;
    long lastPump;

    private int age;
    private boolean valid;
    private boolean closed;
    private boolean unfired;
    private boolean plugFired;
    private Component problem = Component.translatable("message.hand_metallurgy.furnace.unchecked");

    public FurnaceCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FURNACE_CORE.get(), pos, state);
    }

    private static boolean isWall(BlockState state) {
        return state.is(Blocks.CLAY) || state.is(ModBlocks.FIRED_CLAY.get());
    }

    /** Checks the 3x3x3 structure. Returns null when it is fine, otherwise the reason. */
    private Component scan(ServerLevel level) {
        BlockPos c = worldPosition;
        BlockState own = level.getBlockState(c);
        boolean unfiredFound = own.is(ModBlocks.FURNACE_CORE.get()) && !own.getValue(FurnaceCoreBlock.FIRED);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0 || dy == 0 && (dx == 0 || dz == 0)) {
                        continue;
                    }
                    BlockPos p = c.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (dy == 1 && dx == 0 && dz == 0) {
                        if (!s.is(ModBlocks.CLAY_CHIMNEY.get())) {
                            return Component.translatable("message.hand_metallurgy.furnace.no_chimney");
                        }
                        unfiredFound |= !s.getValue(ChimneyBlock.FIRED);
                    } else {
                        if (!isWall(s)) {
                            return Component.translatable("message.hand_metallurgy.furnace.bad_wall",
                                    p.getX(), p.getY(), p.getZ());
                        }
                        unfiredFound |= s.is(Blocks.CLAY);
                    }
                }
            }
        }
        int windows = 0;
        int tuyeres = 0;
        Direction window = null;
        Direction tuyere = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(c.relative(d));
            if (s.isAir() || s.is(ModBlocks.CLAY_PLUG.get())) {
                windows++;
                window = d;
            } else if (s.is(ModBlocks.CLAY_TUYERE.get())) {
                tuyeres++;
                tuyere = d;
                unfiredFound |= !s.getValue(TuyereBlock.FIRED);
            } else if (isWall(s)) {
                unfiredFound |= s.is(Blocks.CLAY);
            } else {
                BlockPos p = c.relative(d);
                return Component.translatable("message.hand_metallurgy.furnace.bad_wall",
                        p.getX(), p.getY(), p.getZ());
            }
        }
        if (windows != 1 || tuyeres != 1) {
            return Component.translatable("message.hand_metallurgy.furnace.bad_ring");
        }
        // The structure is fine: turn the tuyere nozzle outwards and the plug hole towards the fire.
        BlockPos tp = c.relative(tuyere);
        BlockState ts = level.getBlockState(tp);
        if (ts.getValue(TuyereBlock.FACING) != tuyere) {
            level.setBlock(tp, ts.setValue(TuyereBlock.FACING, tuyere), 3);
        }
        BlockPos wp = c.relative(window);
        BlockState ws = level.getBlockState(wp);
        closed = ws.is(ModBlocks.CLAY_PLUG.get());
        plugFired = closed && ws.getValue(PlugBlock.FIRED);
        if (closed && ws.getValue(PlugBlock.AXIS) != window.getAxis()) {
            level.setBlock(wp, ws.setValue(PlugBlock.AXIS, window.getAxis()), 3);
        }
        if (!closed) {
            plugBake = 0;
        }
        unfired = unfiredFound;
        return null;
    }

    void serverTick(ServerLevel level) {
        age++;
        if (age % 20 == 1) {
            problem = scan(level);
            valid = problem == null;
            if (!valid) {
                lit = false;
                closed = false;
            }
        }
        if (lit) {
            burnLeft -= 1 + bellows * 0.8;
            if (burnLeft <= 0) {
                if (charcoal > 0) {
                    charcoal--;
                    burnLeft += CHARCOAL_BURN;
                } else {
                    lit = false;
                }
            }
        }
        bellows = Math.max(0, bellows - 0.003);

        // Open window loses most of the heat. Equilibrium: 900 degrees, up to 1400 with full bellows.
        double target = AMBIENT;
        if (lit) {
            target = AMBIENT + (880 + 500 * bellows) * (closed ? 1.0 : 0.4);
        }
        double k = target > temp ? 0.0012 : (valid && closed ? 0.0006 : 0.0015);
        temp += (target - temp) * k;

        if (valid && temp >= BAKE_TEMP) {
            if (unfired && ++wallBake >= BAKE_WALLS) {
                bake(level);
                wallBake = 0;
                unfired = false;
            }
            if (closed && !plugFired && ++plugBake >= BAKE_PLUG) {
                bakePlug(level);
                plugBake = 0;
            }
        }

        syncState(level);
        if (lit && valid) {
            effects(level);
        }
        if (age % 20 == 0) {
            setChanged();
        }
    }

    /** Pushes fire colour, visible charcoal and flames into the block state. */
    private void syncState(ServerLevel level) {
        BlockState current = level.getBlockState(worldPosition);
        if (!current.is(ModBlocks.FURNACE_CORE.get())) {
            return;
        }
        int heat = temp < 100 ? 0 : temp < 600 ? 1 : temp < 1000 ? 2 : temp < 1200 ? 3 : 4;
        int pieces = charcoal + (lit && burnLeft > 0 ? 1 : 0);
        int fuel = pieces == 0 ? 0 : pieces <= 2 ? 1 : pieces <= 5 ? 2 : 3;
        BlockState next = current.setValue(FurnaceCoreBlock.HEAT, heat)
                .setValue(FurnaceCoreBlock.FUEL, fuel).setValue(FurnaceCoreBlock.LIT, lit);
        if (!next.equals(current)) {
            level.setBlock(worldPosition, next, 3);
        }
    }

    private void effects(ServerLevel level) {
        BlockPos top = worldPosition.above();
        for (int i = 0; i < 64 && level.getBlockState(top.above()).is(ModBlocks.CLAY_CHIMNEY.get()); i++) {
            top = top.above();
        }
        if (age % 4 == 0) {
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, top.getX() + 0.5, top.getY() + 1.0,
                    top.getZ() + 0.5, 0, 0.0, 0.07, 0.0, 1.0);
        }
        if (temp > 1000 && age % 10 == 0) {
            level.sendParticles(ParticleTypes.FLAME, top.getX() + 0.5, top.getY() + 1.0,
                    top.getZ() + 0.5, 0, 0.0, 0.03, 0.0, 1.0);
        }
        if (age % 80 == 0) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
    }

    /** Clay turns into fired clay after enough time in the heat. */
    private void bake(ServerLevel level) {
        BlockPos c = worldPosition;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos p = c.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.is(Blocks.CLAY)) {
                        level.setBlock(p, ModBlocks.FIRED_CLAY.get().defaultBlockState(), 3);
                    } else if (s.is(ModBlocks.CLAY_TUYERE.get())) {
                        level.setBlock(p, s.setValue(TuyereBlock.FIRED, true), 3);
                    } else if (s.is(ModBlocks.CLAY_CHIMNEY.get())) {
                        level.setBlock(p, s.setValue(ChimneyBlock.FIRED, true), 3);
                    }
                }
            }
        }
        BlockState own = level.getBlockState(c);
        if (own.is(ModBlocks.FURNACE_CORE.get())) {
            level.setBlock(c, own.setValue(FurnaceCoreBlock.FIRED, true), 3);
        }
        for (BlockPos p = c.above(2); level.getBlockState(p).is(ModBlocks.CLAY_CHIMNEY.get()); p = p.above()) {
            level.setBlock(p, level.getBlockState(p).setValue(ChimneyBlock.FIRED, true), 3);
        }
        level.sendParticles(ParticleTypes.POOF, c.getX() + 0.5, c.getY() + 2.0, c.getZ() + 0.5, 12, 0.6, 0.6, 0.6, 0.02);
    }

    private void bakePlug(ServerLevel level) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = worldPosition.relative(d);
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.CLAY_PLUG.get())) {
                level.setBlock(p, s.setValue(PlugBlock.FIRED, true), 3);
                plugFired = true;
            }
        }
    }

    boolean addCharcoal() {
        if (charcoal >= MAX_CHARCOAL) {
            return false;
        }
        charcoal++;
        setChanged();
        return true;
    }

    boolean ignite(Player player) {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        problem = scan(server);
        valid = problem == null;
        if (!valid) {
            player.displayClientMessage(problem, true);
            return false;
        }
        if (lit) {
            return false;
        }
        if (charcoal == 0) {
            player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace.no_charcoal"), true);
            return false;
        }
        lit = true;
        burnLeft = 0;
        player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace.lit"), true);
        setChanged();
        return true;
    }

    void pump(long time) {
        if (time - lastPump < 8) {
            return;
        }
        lastPump = time;
        bellows = Math.min(1.0, bellows + 0.3);
    }

    void report(Player player) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        problem = scan(server);
        valid = problem == null;
        if (!valid) {
            player.displayClientMessage(problem, true);
            return;
        }
        Component state = Component.translatable(unfired
                ? "message.hand_metallurgy.furnace.unbaked" : "message.hand_metallurgy.furnace.baked");
        Component message = Component.translatable("message.hand_metallurgy.furnace.status",
                state, charcoal, MAX_CHARCOAL);
        if (player.isCreative()) {
            message = Component.empty().append(message).append(" | " + Math.round(temp) + " °C");
        }
        player.displayClientMessage(message, true);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("temp", temp);
        tag.putDouble("burnLeft", burnLeft);
        tag.putDouble("bellows", bellows);
        tag.putInt("charcoal", charcoal);
        tag.putInt("wallBake", wallBake);
        tag.putInt("plugBake", plugBake);
        tag.putBoolean("lit", lit);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        temp = tag.contains("temp") ? tag.getDouble("temp") : AMBIENT;
        burnLeft = tag.getDouble("burnLeft");
        bellows = tag.getDouble("bellows");
        charcoal = tag.getInt("charcoal");
        wallBake = tag.getInt("wallBake");
        plugBake = tag.getInt("plugBake");
        lit = tag.getBoolean("lit");
    }
}
