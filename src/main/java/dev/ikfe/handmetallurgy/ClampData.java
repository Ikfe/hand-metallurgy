package dev.ikfe.handmetallurgy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Clamps of one dimension, saved with the world. */
public class ClampData extends SavedData {
    final List<Clamp> clamps = new ArrayList<>();

    public static ClampData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ClampData::new, ClampData::load), "hand_metallurgy_clamps");
    }

    private static ClampData load(CompoundTag tag, HolderLookup.Provider registries) {
        ClampData data = new ClampData();
        for (Tag entry : tag.getList("clamps", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            Set<BlockPos> logs = new LinkedHashSet<>();
            for (long packed : saved.getLongArray("logs")) {
                logs.add(BlockPos.of(packed));
            }
            data.clamps.add(new Clamp(logs, saved.getInt("age"), saved.getDouble("loss")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Clamp clamp : clamps) {
            CompoundTag saved = new CompoundTag();
            saved.putLongArray("logs", clamp.logs.stream().mapToLong(BlockPos::asLong).toArray());
            saved.putInt("age", clamp.age);
            saved.putDouble("loss", clamp.loss);
            list.add(saved);
        }
        tag.put("clamps", list);
        return tag;
    }
}
