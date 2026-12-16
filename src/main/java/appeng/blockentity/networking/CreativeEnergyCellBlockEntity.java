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

package appeng.blockentity.networking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IAEPowerStorage;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedBlockEntity;

public class CreativeEnergyCellBlockEntity extends AENetworkedBlockEntity implements IAEPowerStorage {

    private final boolean disabled;

    public CreativeEnergyCellBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState blockState) {
        super(blockEntityType, pos, blockState);
        disabled = blockState.getValue(appeng.block.networking.CreativeEnergyCellBlock.CRAFTED);
        this.getMainNode().setIdlePowerUsage(0);
        if (!disabled) {
            this.getMainNode().addService(IAEPowerStorage.class, this);
        }
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.COVERED;
    }

    @Override
    public double injectAEPower(double amt, Actionable mode) {
        return disabled ? amt : 0;
    }

    @Override
    public double getAEMaxPower() {
        return disabled ? 0 : Long.MAX_VALUE / 10000;
    }

    @Override
    public double getAECurrentPower() {
        return disabled ? 0 : Long.MAX_VALUE / 10000;
    }

    @Override
    public boolean isAEPublicPowerStorage() {
        return !disabled;
    }

    @Override
    public AccessRestriction getPowerFlow() {
        return AccessRestriction.READ_WRITE;
    }

    @Override
    public double extractAEPower(double amt, Actionable mode, PowerMultiplier pm) {
        return disabled ? 0 : amt;
    }

    @Override
    public int getPriority() {
        // MAX_VALUE to move creative cells to the front.
        return Integer.MAX_VALUE;
    }
}
