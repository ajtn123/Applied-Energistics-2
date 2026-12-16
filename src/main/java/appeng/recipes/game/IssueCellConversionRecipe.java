// SPDX-License-Identifier: LGPL-3.0-or-later
package appeng.recipes.game;

import com.mojang.serialization.MapCodec;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import appeng.core.definitions.AEItems;

/** Trade issued equipment and a pristine matching powered cell for a powered copy of the issued cell. */
public final class IssueCellConversionRecipe extends CustomRecipe {
    private static final IssueCellConversionRecipe INSTANCE = new IssueCellConversionRecipe();
    public static final RecipeSerializer<IssueCellConversionRecipe> SERIALIZER = new RecipeSerializer<>(
            MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        if (input.ingredientCount() != 2) {
            return ItemStack.EMPTY;
        }
        ItemStack issued = ItemStack.EMPTY;
        ItemStack powered = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            var stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getCount() != 1) {
                return ItemStack.EMPTY;
            }
            if (stack.is(AEItems.ISSUE_ITEM_CELL.asItem()) || stack.is(AEItems.ISSUE_FLUID_CELL.asItem())) {
                issued = stack;
            } else {
                powered = stack;
            }
        }
        var target = issued.is(AEItems.ISSUE_ITEM_CELL.asItem())
                ? AEItems.PORTABLE_ITEM_CELL1K
                : AEItems.PORTABLE_FLUID_CELL1K;
        // Reject even a charged, named or filtered target. No destination data can be overwritten.
        if (issued.isEmpty() || !ItemStack.isSameItemSameComponents(powered, new ItemStack(target.asItem()))) {
            return ItemStack.EMPTY;
        }
        return issued.transmuteCopy(target.asItem(), 1);
    }

    @Override
    public RecipeSerializer<IssueCellConversionRecipe> getSerializer() {
        return SERIALIZER;
    }
}
