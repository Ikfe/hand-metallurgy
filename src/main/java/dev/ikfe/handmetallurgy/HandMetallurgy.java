package dev.ikfe.handmetallurgy;

import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(HandMetallurgy.MOD_ID)
public class HandMetallurgy {
    public static final String MOD_ID = "hand_metallurgy";

    public HandMetallurgy(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.ITEMS.register(modBus);
        modBus.addListener(this::fillTabs);
        NeoForge.EVENT_BUS.addListener(ClampEvents::onRightClick);
        NeoForge.EVENT_BUS.addListener(ClampEvents::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Fuel::onBurnTime);
    }

    private void fillTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModBlocks.SOOTY_DIRT.get());
            event.accept(ModBlocks.CHARCOAL_HEAP.get());
        }
    }
}
