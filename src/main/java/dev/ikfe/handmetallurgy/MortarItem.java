package dev.ikfe.handmetallurgy;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Mortar with a pestle. It stays in the crafting grid after crafting and loses one point of durability. */
public class MortarItem extends Item {
    public MortarItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        if (stack.getDamageValue() + 1 >= stack.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        ItemStack worn = stack.copy();
        worn.setCount(1);
        worn.setDamageValue(stack.getDamageValue() + 1);
        return worn;
    }
}
