package dev.ikfe.handmetallurgy;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(HandMetallurgy.MOD_ID)
public class HandMetallurgy {
    public static final String MOD_ID = "hand_metallurgy";

    public HandMetallurgy(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.ITEMS.register(modBus);
        ModBlockEntities.TYPES.register(modBus);
        ModTabs.TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(ClampEvents::onRightClick);
        NeoForge.EVENT_BUS.addListener(ClampEvents::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Fuel::onBurnTime);
        NeoForge.EVENT_BUS.addListener(TrayEvents::onRightClick);
        NeoForge.EVENT_BUS.addListener(ShapingEvents::onRightClick);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(ClientEvents::onHighlight);
            modBus.addListener(ClientEvents::registerBlockColors);
            modBus.addListener(ClientEvents::registerRenderers);
        }
    }
}
