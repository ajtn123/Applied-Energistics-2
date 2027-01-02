/*
 * This file is part of Applied Energistics 2.
 * Copyright (c) 2013 - 2014, AlgorithmX2, All rights reserved.
 *
 * Applied Energistics 2 is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Applied Energistics 2 is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Applied Energistics 2.  If not, see <http://www.gnu.org/licenses/lgpl>.
 */

package appeng.debug;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import appeng.blockentity.AEBaseBlockEntity;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;

public class ItemGenBlockEntity extends AEBaseBlockEntity implements InternalInventoryHost {

    // Delay registry access until an unfiltered generator first needs a stack.
    private static final class AllItems {
        static final ItemCycle CYCLE = new ItemCycle(BuiltInRegistries.ITEM.stream()
                .filter(item -> item != Items.AIR)
                .map(Item::getDefaultInstance)
                .filter(stack -> !stack.isEmpty())
                .toList());
    }

    private final AppEngInternalInventory inv = new AppEngInternalInventory(this, 16, 64);

    private Item filter = Items.AIR;

    private @Nullable ItemCycle filteredItems;

    public ItemGenBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState blockState) {
        super(blockEntityType, pos, blockState);
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        scheduleInit();
    }

    @Override
    public void onReady() {
        super.onReady();
        refillInv();
    }

    @Override
    public void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.store("filter", BuiltInRegistries.ITEM.byNameCodec(), filter);
    }

    @Override
    public void loadTag(ValueInput data) {
        setItem(data.read("filter", BuiltInRegistries.ITEM.byNameCodec()).orElse(Items.AIR));
        super.loadTag(data);
    }

    public ResourceHandler<ItemResource> getItemHandler() {
        return inv.toResourceHandler();
    }

    public void setItem(Item item) {
        filter = item;
        filteredItems = item == Items.AIR ? null : new ItemCycle(List.of(item.getDefaultInstance()));
        refillInv();
    }

    // Some tools have millions of durability values. Keep one template per item and
    // visit the same damage values in order without materializing all of them.
    static final class ItemCycle {
        private final List<ItemStack> templates;
        private int index;
        private int damage;

        ItemCycle(List<ItemStack> templates) {
            this.templates = templates;
        }

        synchronized ItemStack next() {
            var template = templates.get(index);
            var result = template.copyWithCount(template.getMaxStackSize());
            if (result.isDamageableItem()) {
                result.setDamageValue(damage);
                if (++damage < template.getMaxDamage()) {
                    return result;
                }
                damage = 0;
            }
            index = (index + 1) % templates.size();
            return result;
        }
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inv) {
        saveChanges();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        if (inv.getStackInSlot(slot).isEmpty()) {
            refillSlot(slot);
        }
    }

    private void refillInv() {
        for (int slot = 0; slot < inv.size(); slot++) {
            refillSlot(slot);
        }
    }

    private void refillSlot(int slot) {
        var cycle = filteredItems != null ? filteredItems : AllItems.CYCLE;
        var stack = cycle.next();
        if (!stack.isEmpty()) {
            inv.setItemDirect(slot, stack);
        }
    }
}
