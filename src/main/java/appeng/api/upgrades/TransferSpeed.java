// SPDX-License-Identifier: LGPL-3.0-or-later
package appeng.api.upgrades;

import java.util.function.IntToLongFunction;

import net.minecraft.world.item.Item;

import appeng.core.definitions.AEItems;

/** A transfer device's speed cards share a single limit. The host still chooses its own base rate. */
public record TransferSpeed(int count, int weight) {
    public interface TieredCard {
        /** A positive tier above the ordinary card, up to four. */
        int transferTier();
    }

    public static int tier(Item item) {
        if (item == AEItems.SPEED_CARD.asItem())
            return 0;
        return item instanceof TieredCard card ? card.transferTier() : -1;
    }

    public static int multiplier(int tier) {
        if (tier < 0 || tier > 4)
            throw new IllegalArgumentException("Unknown transfer tier " + tier);
        return 1 << (3 * tier);
    }

    static TransferSpeed calculate(IUpgradeInventory upgrades) {
        int limit = upgrades.getMaxInstalled(AEItems.SPEED_CARD);
        if (limit == 0)
            return new TransferSpeed(0, 0);
        int[] counts = new int[5];
        for (var stack : upgrades) {
            int tier = tier(stack.getItem());
            if (tier >= 0 && tier < counts.length && upgrades.getMaxInstalled(stack.getItem()) > 0)
                counts[tier]++;
        }
        int count = 0, weight = 0;
        // A third-party inventory or direct insertion may bypass the regular slot filter.
        for (int i = counts.length - 1; i >= 0 && count < limit; i--) {
            int used = Math.min(limit - count, counts[i]);
            count += used;
            weight += used * multiplier(i);
        }
        return new TransferSpeed(count, weight);
    }

    public static TransferSpeed of(IUpgradeInventory upgrades) {
        return upgrades instanceof UpgradeInventory inv ? inv.transferSpeed() : calculate(upgrades);
    }

    public long operations(IntToLongFunction baseRate) {
        long base = baseRate.applyAsLong(count);
        return count == 0 ? base : base * weight / count;
    }
}
