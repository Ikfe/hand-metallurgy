package dev.ikfe.handmetallurgy;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Own creative tab. Every item registered by the mod shows up in it automatically. */
public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HandMetallurgy.MOD_ID);

    public static final Supplier<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.hand_metallurgy"))
            .icon(() -> new ItemStack(ModBlocks.CHARCOAL_HEAP.get()))
            .displayItems((parameters, output) ->
                    ModBlocks.ITEMS.getEntries().forEach(item -> output.accept(item.get())))
            .build());

    private ModTabs() {
    }
}
