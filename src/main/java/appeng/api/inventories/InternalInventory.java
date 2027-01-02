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

import java.util.Iterator;

import com.google.common.base.Preconditions;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

public interface InternalInventory extends Iterable<ItemStack>, SlottedItemTransfer {

    @Nullable
    static ItemTransfer wrapExternal(Level level, BlockPos pos, Direction side) {
        var handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (handler != null) {
            return new PlatformItemTransfer(handler);
        }
        return null;
    }

    static InternalInventory empty() {
        return EmptyInternalInventory.INSTANCE;
    }

    default void clear() {
        for (int i = 0; i < size(); i++) {
            setItemDirect(i, ItemStack.EMPTY);
        }
    }

    default boolean isEmpty() {
        return !iterator().hasNext();
    }

    ResourceHandler<ItemResource> toResourceHandler();

    default Container toContainer() {
        return new ContainerAdapter(this);
    }

    default int getSlotLimit(int slot) {
        return Item.ABSOLUTE_MAX_STACK_SIZE;
    }

    /**
     * Puts the given stack in the given slot and circumvents any potential filters.
     */
    void setItemDirect(int slotIndex, ItemStack stack);

    default boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    default InternalInventory getSubInventory(int fromSlotInclusive, int toSlotExclusive) {
        return new SubInventoryProxy(this, fromSlotInclusive, toSlotExclusive);
    }

    default InternalInventory getSlotInv(int slotIndex) {
        Preconditions.checkArgument(slotIndex >= 0 && slotIndex < size(), "slot out of range");
        return new SubInventoryProxy(this, slotIndex, slotIndex + 1);
    }

    /**
     * @return The redstone signal indicating how full this container is in the [0-15] range.
     */
    default int getRedstoneSignal() {
        var adapter = new ContainerAdapter(this);
        return AbstractContainerMenu.getRedstoneSignalFromContainer(adapter);
    }

    @Override
    default Iterator<ItemStack> iterator() {
        return new InternalInventoryIterator(this);
    }

    /**
     * @return The overflow
     */
    @Override
    default ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        Preconditions.checkArgument(slot >= 0 && slot < size(), "slot out of range");

        if (stack.isEmpty() || !isItemValid(slot, stack)) {
            return stack;
        }

        var inSlot = getStackInSlot(slot);

        // Calculate how much free space there is in the targeted slot, considering
        // an item-dependent maximum stack size, as well as a potential slot-based limit
        int maxSpace = Math.min(getSlotLimit(slot), stack.getMaxStackSize());
        int freeSpace = maxSpace - inSlot.getCount();
        if (freeSpace <= 0) {
            return stack;
        }

        // Check merging stacks after checking if the slot is full, as NBT comparisons are expensive and cap comparisons
        // even more so.
        if (!inSlot.isEmpty() && !ItemStack.isSameItemSameComponents(inSlot, stack)) {
            return stack;
        }

        var insertAmount = Math.min(stack.getCount(), freeSpace);
        if (!simulate) {
            var newItem = inSlot.isEmpty() ? stack.copy() : inSlot.copy();
            newItem.setCount(inSlot.getCount() + insertAmount);
            setItemDirect(slot, newItem);
        }

        if (freeSpace >= stack.getCount()) {
            return ItemStack.EMPTY;
        } else {
            var r = stack.copy();
            r.shrink(insertAmount);
            return r;
        }
    }

    @Override
    default ItemStack extractItem(int slot, int amount, boolean simulate) {
        var item = getStackInSlot(slot);
        if (item.isEmpty()) {
            return ItemStack.EMPTY;
        }

        if (amount >= item.getCount()) {
            if (!simulate) {
                setItemDirect(slot, ItemStack.EMPTY);
                return item;
            } else {
                return item.copy();
            }
        } else {
            var result = item.copy();
            result.setCount(amount);

            if (!simulate) {
                var reduced = item.copy();
                reduced.shrink(amount);
                setItemDirect(slot, reduced);
            }
            return result;
        }
    }

    /**
     * Forces a change notification to any listeners for the given slot. For internal use only. This should also cause
     * the inventory to be saved.
     */
    @ApiStatus.Internal
    default void sendChangeNotification(int slot) {
    }
}
