package dev.ikfe.handmetallurgy;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HandMetallurgy.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HandMetallurgy.MOD_ID);

    public static final DeferredBlock<SootyDirtBlock> SOOTY_DIRT = BLOCKS.registerBlock(
            "sooty_dirt", SootyDirtBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT));

    public static final DeferredBlock<Block> CHARCOAL_HEAP = BLOCKS.registerSimpleBlock(
            "charcoal_heap", BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(0.6F).sound(SoundType.WOOD));

    public static final DeferredBlock<Block> FIRED_CLAY = BLOCKS.registerSimpleBlock(
            "fired_clay", BlockBehaviour.Properties.ofFullCopy(Blocks.TERRACOTTA));

    public static final DeferredBlock<PlugBlock> CLAY_PLUG = BLOCKS.registerBlock(
            "clay_plug", PlugBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CLAY).noOcclusion());

    public static final DeferredBlock<ChimneyBlock> CLAY_CHIMNEY = BLOCKS.registerBlock(
            "clay_chimney", ChimneyBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CLAY).noOcclusion());

    public static final DeferredBlock<TuyereBlock> CLAY_TUYERE = BLOCKS.registerBlock(
            "clay_tuyere", TuyereBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CLAY));

    public static final DeferredBlock<FurnaceCoreBlock> FURNACE_CORE = BLOCKS.registerBlock(
            "furnace_core", FurnaceCoreBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CLAY)
                    .lightLevel(FurnaceCoreBlock::light)
                    .noOcclusion());

    public static final DeferredBlock<BellowsBlock> BELLOWS = BLOCKS.registerBlock(
            "bellows", BellowsBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredItem<AshItem> ASH = ITEMS.registerItem("ash", AshItem::new, new Item.Properties());

    public static final DeferredItem<Item> POKER = ITEMS.registerSimpleItem("poker",
            new Item.Properties().stacksTo(1).durability(250));

    public static final DeferredItem<Item> HAMMER = ITEMS.registerSimpleItem("hammer",
            new Item.Properties().stacksTo(1).durability(120));
    public static final DeferredItem<Item> CRUSHED_COPPER_ORE = ITEMS.registerSimpleItem("crushed_copper_ore");
    public static final DeferredItem<Item> RAW_CRUCIBLE = ITEMS.registerSimpleItem("raw_crucible");
    public static final DeferredItem<Item> CRUCIBLE = ITEMS.registerSimpleItem("crucible");

    public static final DeferredItem<MortarItem> MORTAR = ITEMS.registerItem("mortar", MortarItem::new,
            new Item.Properties().stacksTo(1).durability(64));
    public static final DeferredItem<Item> CRUSHED_CHARCOAL = ITEMS.registerSimpleItem("crushed_charcoal");
    public static final DeferredItem<Item> COPPER_MIX = ITEMS.registerSimpleItem("copper_mix");

    static {
        ITEMS.registerSimpleBlockItem(SOOTY_DIRT);
        ITEMS.registerSimpleBlockItem(CHARCOAL_HEAP);
        ITEMS.registerSimpleBlockItem(FIRED_CLAY);
        ITEMS.registerSimpleBlockItem(CLAY_PLUG);
        ITEMS.registerSimpleBlockItem(CLAY_CHIMNEY);
        ITEMS.registerSimpleBlockItem(CLAY_TUYERE);
        ITEMS.registerSimpleBlockItem(FURNACE_CORE);
        ITEMS.registerSimpleBlockItem(BELLOWS);
    }

    private ModBlocks() {
    }
}
