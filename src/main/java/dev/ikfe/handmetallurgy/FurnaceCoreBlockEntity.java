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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** State of one clay furnace: fuel, temperature, structure check and baking of every clay part. */
public class FurnaceCoreBlockEntity extends BlockEntity {
    public static final int MAX_CHARCOAL = 8;
    public static final int MAX_ORE = 8;
    private static final double BASE_HEAT = 680;     // degrees above ambient without bellows
    private static final double BELLOWS_HEAT = 450;   // extra degrees with full bellows (1150 at most)
    private static final double COPPER_MELT_TEMP = 1085;
    private static final int COPPER_MELT_TICKS = 30 * 20;   // time above the melting point until the ore has fused
    private static final int CRUCIBLE_BAKE_TICKS = 60 * 20; // raw crucible bakes after a minute at 500+ degrees
    private static final double HOT = 100;                  // above this the crucible cannot be taken by hand
    private static final double CHARCOAL_BURN = 1200;       // ticks per piece without bellows
    private static final double BAKE_TEMP = 500;            // clay only bakes while it is at least this hot
    private static final int BAKE_CORE_TICKS = 30 * 20;     // the firebox itself: 30 seconds
    private static final int BAKE_FAR_TICKS = 300 * 20;     // the farthest corner blocks: 5 minutes
    private static final double FARTHEST = Math.sqrt(3);
    private static final double AMBIENT = 20;

    double temp = AMBIENT;
    double burnLeft;
    double bellows;
    int charcoal;
    int ash;
    /** 0: no crucible, 1: raw clay crucible, 2: fired crucible. */
    int crucible;
    int ore;
    int melt;
    int crucibleBake;
    /** The ore in the crucible has melted into one mass of copper. */
    boolean fused;
    boolean burning;
    boolean lit;
    long lastPump;

    /** Baking progress in ticks for each raw clay part, by block position. */
    private final Map<Long, Integer> baking = new HashMap<>();

    private int age;
    private boolean valid;
    private boolean closed;
    private boolean unfired;
    private Component problem = Component.translatable("message.hand_metallurgy.furnace.unchecked");

    public FurnaceCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FURNACE_CORE.get(), pos, state);
    }

    private static boolean isWall(BlockState state) {
        return state.is(Blocks.CLAY) || state.is(ModBlocks.FIRED_CLAY.get());
    }

    /** The fired version of a raw clay part, or null when the block is not raw clay. */
    private static BlockState bakedVersion(BlockState s) {
        if (s.is(Blocks.CLAY)) {
            return ModBlocks.FIRED_CLAY.get().defaultBlockState();
        }
        if (s.is(ModBlocks.CLAY_TUYERE.get()) && !s.getValue(TuyereBlock.FIRED)) {
            return s.setValue(TuyereBlock.FIRED, true);
        }
        if (s.is(ModBlocks.CLAY_CHIMNEY.get()) && !s.getValue(ChimneyBlock.FIRED)) {
            return s.setValue(ChimneyBlock.FIRED, true);
        }
        if (s.is(ModBlocks.CLAY_PLUG.get()) && !s.getValue(PlugBlock.FIRED)) {
            return s.setValue(PlugBlock.FIRED, true);
        }
        if (s.is(ModBlocks.FURNACE_CORE.get()) && !s.getValue(FurnaceCoreBlock.FIRED)) {
            return s.setValue(FurnaceCoreBlock.FIRED, true);
        }
        return null;
    }

    /** True when no raw clay part is left in the 3x3x3 around the firebox (block states only, works on both sides). */
    static boolean allBaked(net.minecraft.world.level.Level level, BlockPos core) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (bakedVersion(level.getBlockState(core.offset(dx, dy, dz))) != null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** The closer to the fire, the sooner it bakes: 10 s at the firebox, 2 minutes in the far corners. */
    private int bakeTicks(BlockPos p) {
        double dx = p.getX() - worldPosition.getX();
        double dy = p.getY() - worldPosition.getY();
        double dz = p.getZ() - worldPosition.getZ();
        double d = Math.min(FARTHEST, Math.sqrt(dx * dx + dy * dy + dz * dz));
        return (int) Math.round(BAKE_CORE_TICKS + (BAKE_FAR_TICKS - BAKE_CORE_TICKS) * d / FARTHEST);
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
        if (closed && ws.getValue(PlugBlock.AXIS) != window.getAxis()) {
            level.setBlock(wp, ws.setValue(PlugBlock.AXIS, window.getAxis()), 3);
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
                closed = false;
            }
        }
        // The fire does not care about the walls: it burns while there is charcoal.
        if (lit) {
            burnLeft -= 1 + bellows * 0.8;
            if (burnLeft <= 0) {
                if (burning) {
                    ash++;
                    burning = false;
                }
                if (charcoal > 0) {
                    charcoal--;
                    burnLeft += CHARCOAL_BURN;
                    burning = true;
                } else {
                    lit = false;
                }
            }
        }
        bellows = Math.max(0, bellows - 0.003);

        // Open window or damaged walls lose most of the heat. A clay furnace with a simple bellows tops out at
        // about 1150 degrees (copper melts at 1085): it takes steady pumping to get there.
        double target = AMBIENT;
        if (lit) {
            target = AMBIENT + (BASE_HEAT + BELLOWS_HEAT * bellows) * (valid && closed ? 1.0 : 0.4);
        }
        double k = target > temp ? 0.0008 + 0.0002 * bellows : (valid && closed ? 0.0006 : 0.0015);
        temp += (target - temp) * k;

        tickBaking(level);
        tickCrucible(level);
        syncState(level);
        if (lit) {
            effects(level);
        }
        if (age % 20 == 0) {
            setChanged();
        }
    }

    /** Every raw clay part around the fire has its own baking timer, so replaced blocks start over. */
    private void tickBaking(ServerLevel level) {
        if (age % 4 != 0) {
            return;
        }
        List<BlockPos> cells = new ArrayList<>(40);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    cells.add(worldPosition.offset(dx, dy, dz));
                }
            }
        }
        BlockPos up = worldPosition.above(2);
        for (int i = 0; i < 64 && level.getBlockState(up).is(ModBlocks.CLAY_CHIMNEY.get()); i++) {
            cells.add(up);
            up = up.above();
        }
        boolean hot = temp >= BAKE_TEMP;
        for (BlockPos p : cells) {
            long key = p.asLong();
            BlockState baked = bakedVersion(level.getBlockState(p));
            if (baked == null) {
                baking.remove(key);
            } else if (hot) {
                int progress = baking.merge(key, 4, Integer::sum);
                if (progress >= bakeTicks(p)) {
                    level.setBlock(p, baked, 3);
                    baking.remove(key);
                    level.sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                            3, 0.3, 0.3, 0.3, 0.01);
                }
            }
        }
    }

    /** The crucible bakes like the walls, and crushed ore in a fired crucible fuses once it is hot enough. */
    private void tickCrucible(ServerLevel level) {
        if (crucible == 1 && temp >= BAKE_TEMP) {
            if (++crucibleBake >= CRUCIBLE_BAKE_TICKS) {
                crucible = 2;
                crucibleBake = 0;
                level.sendParticles(ParticleTypes.POOF, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                        worldPosition.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.01);
            }
        } else if (crucible == 2 && ore > 0 && !fused) {
            if (temp >= COPPER_MELT_TEMP) {
                if (++melt >= COPPER_MELT_TICKS) {
                    fused = true;
                }
            } else {
                melt = Math.max(0, melt - 2);
            }
        }
    }

    private void message(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.hand_metallurgy.furnace." + key), true);
    }

    /** One crushed ore into the crucible. Returns true if it was accepted. */
    boolean loadOre(Player player) {
        if (crucible == 0) {
            message(player, "no_crucible");
        } else if (crucible == 1) {
            message(player, "crucible_raw");
        } else if (fused) {
            message(player, "fused");
        } else if (ore >= MAX_ORE) {
            message(player, "crucible_full");
        } else {
            ore++;
            setChanged();
            return true;
        }
        return false;
    }

    boolean placeCrucible(Player player, boolean fired) {
        if (crucible != 0) {
            message(player, "has_crucible");
        } else if (temp >= HOT) {
            message(player, "place_hot");
        } else {
            crucible = fired ? 2 : 1;
            crucibleBake = 0;
            ore = 0;
            melt = 0;
            fused = false;
            setChanged();
            return true;
        }
        return false;
    }

    /** True when the crucible can be taken out by hand (cold). Otherwise tells the player why not. */
    boolean canTakeOut(Player player) {
        if (temp >= HOT) {
            message(player, "crucible_hot");
            return false;
        }
        return true;
    }

    /** Empties the tray of the crucible: the crucible itself and what is in it (copper ingots or crushed ore). */
    List<ItemStack> takeOut() {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(crucible == 2 ? ModBlocks.CRUCIBLE.get() : ModBlocks.RAW_CRUCIBLE.get()));
        if (ore > 0) {
            if (fused) {
                if (ore / 2 > 0) {
                    out.add(new ItemStack(Items.COPPER_INGOT, ore / 2));
                }
                if (ore % 2 == 1) {
                    out.add(new ItemStack(ModBlocks.COPPER_MIX.get()));
                }
            } else {
                out.add(new ItemStack(ModBlocks.COPPER_MIX.get(), ore));
            }
        }
        crucible = 0;
        ore = 0;
        melt = 0;
        crucibleBake = 0;
        fused = false;
        setChanged();
        return out;
    }

    /** Pushes fire colour, visible charcoal and flames into the block state. */
    private void syncState(ServerLevel level) {
        BlockState current = level.getBlockState(worldPosition);
        if (!current.is(ModBlocks.FURNACE_CORE.get())) {
            return;
        }
        int oreLevel = (ore + 1) / 2;
        int content = ore == 0 ? 0 : fused ? (temp >= 1000 ? 4 + oreLevel : 8 + oreLevel) : oreLevel;
        int ashLevel = ash == 0 ? 0 : ash <= 3 ? 1 : 2;
        int heat = temp < 100 ? 0 : temp < 600 ? 1 : temp < 1000 ? 2 : temp < 1200 ? 3 : 4;
        int pieces = charcoal + (burning ? 1 : 0);
        int fuel = pieces == 0 ? 0 : pieces <= 2 ? 1 : pieces <= 5 ? 2 : 3;
        BlockState next = current.setValue(FurnaceCoreBlock.HEAT, heat)
                .setValue(FurnaceCoreBlock.FUEL, fuel).setValue(FurnaceCoreBlock.LIT, lit)
                .setValue(FurnaceCoreBlock.ASH, ashLevel)
                .setValue(FurnaceCoreBlock.CRUCIBLE, crucible).setValue(FurnaceCoreBlock.CONTENT, content);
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

    /** Charcoal, the piece that is burning and the ash all share the same eight places in the tray. */
    boolean addCharcoal() {
        if (charcoal + ash + (burning ? 1 : 0) >= MAX_CHARCOAL) {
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

    /** True while there is charcoal in the tray, including the piece that is burning. */
    boolean hasCoal() {
        return charcoal > 0 || burning;
    }

    /** Takes up to max pieces of ash out. Returns how many were taken. */
    int takeAsh(int max) {
        int taken = Math.min(ash, max);
        ash -= taken;
        setChanged();
        return taken;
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
        Component message;
        if (!valid) {
            message = problem;
        } else {
            Component state = Component.translatable(unfired
                    ? "message.hand_metallurgy.furnace.unbaked" : "message.hand_metallurgy.furnace.baked");
            message = Component.translatable("message.hand_metallurgy.furnace.status",
                    state, charcoal, MAX_CHARCOAL, ash);
        }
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
        tag.putInt("ash", ash);
        tag.putInt("crucible", crucible);
        tag.putInt("ore", ore);
        tag.putInt("melt", melt);
        tag.putInt("crucibleBake", crucibleBake);
        tag.putBoolean("fused", fused);
        tag.putBoolean("burning", burning);
        tag.putBoolean("lit", lit);
        long[] keys = new long[baking.size()];
        int[] values = new int[baking.size()];
        int i = 0;
        for (Map.Entry<Long, Integer> entry : baking.entrySet()) {
            keys[i] = entry.getKey();
            values[i++] = entry.getValue();
        }
        tag.putLongArray("bakeKeys", keys);
        tag.putIntArray("bakeValues", values);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        temp = tag.contains("temp") ? tag.getDouble("temp") : AMBIENT;
        burnLeft = tag.getDouble("burnLeft");
        bellows = tag.getDouble("bellows");
        charcoal = tag.getInt("charcoal");
        ash = tag.getInt("ash");
        crucible = tag.getInt("crucible");
        ore = tag.getInt("ore");
        melt = tag.getInt("melt");
        crucibleBake = tag.getInt("crucibleBake");
        fused = tag.getBoolean("fused");
        burning = tag.contains("burning") ? tag.getBoolean("burning") : burnLeft > 0;
        lit = tag.getBoolean("lit");
        baking.clear();
        long[] keys = tag.getLongArray("bakeKeys");
        int[] values = tag.getIntArray("bakeValues");
        for (int i = 0; i < keys.length && i < values.length; i++) {
            baking.put(keys[i], values[i]);
        }
    }
}
