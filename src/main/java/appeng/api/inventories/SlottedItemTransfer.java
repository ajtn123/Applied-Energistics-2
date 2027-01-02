/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2021 TeamAppliedEnergistics
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
 * FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
 * COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
 * IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package appeng.api.inventories;

import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;

import appeng.api.config.FuzzyMode;
import appeng.util.helpers.ItemComparisonHelper;

/**
 * Slot-based transfers work with snapshots as well as the mutable stacks of {@link InternalInventory}.
 * Implementations that wrap an external handler must not be used as a menu's backing inventory.
 */
public interface SlottedItemTransfer extends ItemTransfer {
    int size();

    ItemStack getStackInSlot(int slot);

    ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    ItemStack extractItem(int slot, int amount, boolean simulate);

    @Override
    default ItemStack addItems(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }

        // Heuristically use a faster one-pass approach to fill inventories that we consider "large",
        // i.e. external storage drawer inventories that might be exposed as hundreds of slots.
        // 54 is the size of a double chest and will include the player inventory as well as our sky chest
        if (size() <= 54) {
            return addItemSlow(stack, simulate);
        } else {
            return addItemFast(stack, simulate);
        }
    }

    /**
     * This version of {@link #addItems} will try to stack items before adding them to empty slots.
     */
    private ItemStack addItemSlow(ItemStack stack, boolean simulate) {
        var remainder = stack.copy();

        for (int pass = 0; pass < 2; pass++) {
            boolean fillEmptySlots = pass == 1;

            for (int slot = 0; slot < size(); slot++) {
                if (getStackInSlot(slot).isEmpty() == fillEmptySlots) {
                    remainder = insertItem(slot, remainder, simulate);
                }
                if (remainder.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }

        return remainder;
    }

    /**
     * This version of {@link #addItems} will try to add items to the first suitable slots in the inventory.
     */
    private ItemStack addItemFast(ItemStack stack, boolean simulate) {
        var remainder = stack.copy();

        for (int slot = 0; slot < size(); slot++) {
            remainder = insertItem(slot, remainder, simulate);
            if (remainder.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }

        return remainder;
    }

    @Override
    default ItemStack removeItems(int amount, ItemStack filter, @Nullable Predicate<ItemStack> destination) {
        int slots = size();
        ItemStack rv = ItemStack.EMPTY;

        for (int slot = 0; slot < slots && amount > 0; slot++) {
            final ItemStack is = getStackInSlot(slot);
            if (is.isEmpty() || !filter.isEmpty() && !ItemStack.isSameItemSameComponents(is, filter)) {
                continue;
            }

            if (destination != null) {
                ItemStack extracted = extractItem(slot, amount, true);
                if (extracted.isEmpty()) {
                    continue;
                }

                if (!destination.test(extracted)) {
                    continue;
                }
            }

            // Attempt extracting it
            ItemStack extracted = extractItem(slot, amount, false);

            if (extracted.isEmpty()) {
                continue;
            }

            if (rv.isEmpty()) {
                // Use the first stack as a template for the result
                rv = extracted;
                filter = extracted;
            } else {
                // Subsequent stacks will just increase the extracted size
                rv.grow(extracted.getCount());
            }
            amount -= extracted.getCount();
        }

        return rv;
    }

    @Override
    default ItemStack simulateRemove(int amount, ItemStack filter, Predicate<ItemStack> destination) {
        int slots = size();
        ItemStack rv = ItemStack.EMPTY;

        for (int slot = 0; slot < slots && amount > 0; slot++) {
            final ItemStack is = getStackInSlot(slot);
            if (!is.isEmpty() && (filter.isEmpty() || ItemStack.isSameItemSameComponents(is, filter))) {
                ItemStack extracted = extractItem(slot, amount, true);

                if (extracted.isEmpty()) {
                    continue;
                }

                if (destination != null && !destination.test(extracted)) {
                    continue;
                }

                if (rv.isEmpty()) {
                    // Use the first stack as a template for the result
                    rv = extracted.copy();
                    filter = extracted;
                } else {
                    // Subsequent stacks will just increase the extracted size
                    rv.grow(extracted.getCount());
                }
                amount -= extracted.getCount();
            }
        }

        return rv;
    }

    /**
     * For fuzzy extract, we will only ever extract one slot, since we're afraid of merging two item stacks with
     * different damage values.
     */
    @Override
    default ItemStack removeSimilarItems(int amount, ItemStack filter, FuzzyMode fuzzyMode,
            Predicate<ItemStack> destination) {
        int slots = size();
        ItemStack extracted = ItemStack.EMPTY;

        for (int slot = 0; slot < slots && extracted.isEmpty(); slot++) {
            final ItemStack is = getStackInSlot(slot);
            if (is.isEmpty() || !filter.isEmpty() && !ItemComparisonHelper.isFuzzyEqualItem(is, filter, fuzzyMode)) {
                continue;
            }

            if (destination != null) {
                ItemStack simulated = extractItem(slot, amount, true);
                if (simulated.isEmpty()) {
                    continue;
                }

                if (!destination.test(simulated)) {
                    continue;
                }
            }

            // Attempt extracting it
            extracted = extractItem(slot, amount, false);
        }

        return extracted;
    }

    @Override
    default ItemStack simulateSimilarRemove(int amount, ItemStack filter,
            FuzzyMode fuzzyMode,
            Predicate<ItemStack> destination) {
        int slots = size();
        ItemStack extracted = ItemStack.EMPTY;

        for (int slot = 0; slot < slots && extracted.isEmpty(); slot++) {
            final ItemStack is = getStackInSlot(slot);
            if (is.isEmpty() || !filter.isEmpty() && !ItemComparisonHelper.isFuzzyEqualItem(is, filter, fuzzyMode)) {
                continue;
            }

            // Attempt extracting it
            extracted = extractItem(slot, amount, true);

            if (!extracted.isEmpty() && destination != null && !destination.test(extracted)) {
                extracted = ItemStack.EMPTY; // Keep on looking...
            }
        }

        return extracted;
    }
}
