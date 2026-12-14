package dev.ikfe.handmetallurgy;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HandMetallurgy.MOD_ID);

    public static final Supplier<BlockEntityType<FurnaceCoreBlockEntity>> FURNACE_CORE = TYPES.register(
            "furnace_core", () -> BlockEntityType.Builder.of(
                    FurnaceCoreBlockEntity::new, ModBlocks.FURNACE_CORE.get()).build(null));

    public static final Supplier<BlockEntityType<BellowsBlockEntity>> BELLOWS = TYPES.register(
            "bellows", () -> BlockEntityType.Builder.of(
                    BellowsBlockEntity::new, ModBlocks.BELLOWS.get()).build(null));

    public static final Supplier<BlockEntityType<CrucibleBlockEntity>> CRUCIBLE = TYPES.register(
            "crucible", () -> BlockEntityType.Builder.of(
                    CrucibleBlockEntity::new, ModBlocks.RAW_CRUCIBLE.get(), ModBlocks.CRUCIBLE.get()).build(null));

    private ModBlockEntities() {
    }
}
