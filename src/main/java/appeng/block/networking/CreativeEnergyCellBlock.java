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

package appeng.block.networking;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;

import appeng.block.AEBaseEntityBlock;
import appeng.blockentity.networking.CreativeEnergyCellBlockEntity;

public class CreativeEnergyCellBlock extends AEBaseEntityBlock<CreativeEnergyCellBlockEntity> {

    public static final BooleanProperty CRAFTED = BooleanProperty.create("gto_crafted");

    public CreativeEnergyCellBlock(Properties p) {
        super(glassProps(p));
        registerDefaultState(defaultBlockState().setValue(CRAFTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CRAFTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Vanilla applies item block-state components after creating the block entity. Resolve this one earlier.
        var properties = context.getItemInHand().getOrDefault(DataComponents.BLOCK_STATE,
                BlockItemStateProperties.EMPTY);
        return super.getStateForPlacement(context).setValue(CRAFTED,
                "true".equals(properties.properties().get(CRAFTED.getName())));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        var drops = super.getDrops(state, builder);
        if (state.getValue(CRAFTED)) {
            for (var item : drops) {
                if (item.is(asItem())) {
                    item.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(CRAFTED, true));
                    item.set(DataComponents.ITEM_NAME, Component.translatable("gtoceum_core.crafted_energy_cell"));
                }
            }
        }
        return drops;
    }
}
