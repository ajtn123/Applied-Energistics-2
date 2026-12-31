/*
 * This file is part of Applied Energistics 2.
 * Copyright (c) 2021, TeamAppliedEnergistics, All rights reserved.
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

package appeng.items.materials;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.parts.IPartHost;
import appeng.api.parts.SelectedPart;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.TransferSpeed;
import appeng.api.upgrades.Upgrades;
import appeng.core.localization.ButtonToolTips;
import appeng.core.localization.PlayerMessages;
import appeng.items.AEBaseItem;
import appeng.util.InteractionUtil;

public class UpgradeCardItem extends AEBaseItem {

    public UpgradeCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay,
            Consumer<Component> lines,
            TooltipFlag tooltipFlags) {
        super.appendHoverText(stack, context, tooltipDisplay, lines, tooltipFlags);

        var supportedBy = Upgrades.getTooltipLinesForCard(this);
        if (!supportedBy.isEmpty()) {
            lines.accept(ButtonToolTips.SupportedBy.text().withStyle(ChatFormatting.GRAY));
            supportedBy.forEach(lines);
        }
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        InteractionHand hand = context.getHand();
        if (player != null && InteractionUtil.isInAlternateUseMode(player)) {
            final BlockEntity te = context.getLevel().getBlockEntity(context.getClickedPos());
            IUpgradeInventory upgrades = null;

            if (te instanceof IPartHost) {
                final SelectedPart sp = ((IPartHost) te).selectPartWorld(context.getClickLocation());
                if (sp.part instanceof IUpgradeableObject) {
                    upgrades = ((IUpgradeableObject) sp.part).getUpgrades();
                }
            } else if (te instanceof IUpgradeableObject) {
                upgrades = ((IUpgradeableObject) te).getUpgrades();
            }

            if (upgrades != null && upgrades.size() > 0) {
                var heldStack = player.getItemInHand(hand);

                boolean isFull = true;
                for (int i = 0; i < upgrades.size(); i++) {
                    if (upgrades.getStackInSlot(i).isEmpty()) {
                        isFull = false;
                        break;
                    }
                }
                int tier = TransferSpeed.tier(heldStack.getItem());
                if (tier >= 0 && upgrades.getMaxInstalled(heldStack.getItem()) > 0
                        && (isFull || TransferSpeed.of(upgrades).count() >= upgrades
                                .getMaxInstalled(heldStack.getItem()))) {
                    int replace = -1;
                    for (int slot = 0; slot < upgrades.size(); slot++) {
                        int current = TransferSpeed.tier(upgrades.getStackInSlot(slot).getItem());
                        if (current >= 0 && current < tier) {
                            tier = current;
                            replace = slot;
                        }
                    }
                    if (replace < 0) {
                        player.sendOverlayMessage(PlayerMessages.MaxUpgradesOfTypeInstalled.text());
                        return InteractionResult.FAIL;
                    }
                    if (!player.level().isClientSide()) {
                        var previous = upgrades.getStackInSlot(replace).copy();
                        upgrades.setItemDirect(replace, heldStack.copyWithCount(1));
                        if (!player.getAbilities().instabuild)
                            heldStack.shrink(1);
                        player.getInventory().placeItemBackInInventory(previous);
                    }
                    return InteractionResult.SUCCESS;
                }
                if (isFull) {
                    player.sendOverlayMessage(PlayerMessages.MaxUpgradesInstalled.text());
                    return InteractionResult.FAIL;
                }

                var maxInstalled = upgrades.getMaxInstalled(heldStack.getItem());
                var installed = upgrades.getInstalledUpgrades(heldStack.getItem());
                if (maxInstalled <= 0) {
                    player.sendOverlayMessage(PlayerMessages.UnsupportedUpgrade.text());
                    return InteractionResult.FAIL;
                } else if (installed >= maxInstalled) {
                    player.sendOverlayMessage(PlayerMessages.MaxUpgradesOfTypeInstalled.text());
                    return InteractionResult.FAIL;
                }

                if (player.level().isClientSide()) {
                    return InteractionResult.PASS;
                }

                player.setItemInHand(hand, upgrades.addItems(heldStack));
                return InteractionResult.SUCCESS;
            }
        }

        return super.onItemUseFirst(stack, context);
    }
}
