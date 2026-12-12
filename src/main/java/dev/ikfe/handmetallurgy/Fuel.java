package dev.ikfe.handmetallurgy;

import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;

/** Charcoal is light and porous, so it burns out faster than coal (coal: 1600 ticks). */
public final class Fuel {
    private static final int CHARCOAL = 1200;              // 6 items instead of 8
    private static final int CHARCOAL_BLOCK = 4800;        // 24 items, same as the 4 charcoal it is made of

    private Fuel() {
    }

    public static void onBurnTime(FurnaceFuelBurnTimeEvent event) {
        if (event.getItemStack().is(Items.CHARCOAL)) {
            event.setBurnTime(CHARCOAL);
        } else if (event.getItemStack().is(ModBlocks.CHARCOAL_HEAP.get().asItem())) {
            event.setBurnTime(CHARCOAL_BLOCK);
        }
    }
}
