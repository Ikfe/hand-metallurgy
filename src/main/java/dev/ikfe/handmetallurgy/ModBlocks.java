package dev.ikfe.handmetallurgy;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HandMetallurgy.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HandMetallurgy.MOD_ID);

    public static final DeferredBlock<SootyDirtBlock> SOOTY_DIRT = BLOCKS.registerBlock(
            "sooty_dirt", SootyDirtBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT));

    public static final DeferredBlock<Block> CHARCOAL_HEAP = BLOCKS.registerSimpleBlock(
            "charcoal_heap", BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(0.6F).sound(SoundType.WOOD));

    static {
        ITEMS.registerSimpleBlockItem(SOOTY_DIRT);
        ITEMS.registerSimpleBlockItem(CHARCOAL_HEAP);
    }

    private ModBlocks() {
    }
}
