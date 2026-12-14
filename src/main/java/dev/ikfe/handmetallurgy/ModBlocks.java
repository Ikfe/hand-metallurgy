package dev.ikfe.handmetallurgy;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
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

    /** Crucibles are blocks: they can stand anywhere, like a pot, and can be filled there. */
    public static final DeferredBlock<CrucibleBlock> RAW_CRUCIBLE = BLOCKS.registerBlock(
            "raw_crucible", props -> new CrucibleBlock(props, false),
            BlockBehaviour.Properties.ofFullCopy(Blocks.CLAY).noOcclusion());

    public static final DeferredBlock<CrucibleBlock> CRUCIBLE = BLOCKS.registerBlock(
            "crucible", props -> new CrucibleBlock(props, true),
            BlockBehaviour.Properties.ofFullCopy(Blocks.TERRACOTTA).noOcclusion());

    /** A raw copper ore laid on stone, waiting for the hammer. */
    public static final DeferredBlock<LaidOreBlock> LAID_ORE = BLOCKS.registerBlock(
            "laid_ore", LaidOreBlock::new, BlockBehaviour.Properties.of().noCollission().instabreak()
                    .noOcclusion().sound(SoundType.STONE).pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<BellowsBlock> BELLOWS = BLOCKS.registerBlock(
            "bellows", BellowsBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredItem<AshItem> ASH = ITEMS.registerItem("ash", AshItem::new, new Item.Properties());

    public static final DeferredItem<Item> POKER = ITEMS.registerSimpleItem("poker",
            new Item.Properties().stacksTo(1).durability(250));

    public static final DeferredItem<Item> HAMMER = ITEMS.registerSimpleItem("hammer",
            new Item.Properties().stacksTo(1).durability(120));
    public static final DeferredItem<Item> CRUSHED_COPPER_ORE = ITEMS.registerSimpleItem("crushed_copper_ore");

    public static final DeferredItem<MortarItem> WOODEN_MORTAR = ITEMS.registerItem("wooden_mortar", MortarItem::new,
            new Item.Properties().stacksTo(1).durability(8));
    public static final DeferredItem<MortarItem> STONE_MORTAR = ITEMS.registerItem("stone_mortar", MortarItem::new,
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
        ITEMS.registerSimpleBlockItem(RAW_CRUCIBLE);
        ITEMS.registerSimpleBlockItem(CRUCIBLE);
    }

    private ModBlocks() {
    }
}
