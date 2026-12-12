package appeng.parts.automation;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;

import appeng.api.AECapabilities;
import appeng.api.behaviors.StackExportStrategy;
import appeng.api.behaviors.StackTransferContext;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;

public class StorageExportStrategy<T, S> implements StackExportStrategy {
    private static final Logger LOG = LoggerFactory.getLogger(StorageExportStrategy.class);
    private final BlockCapabilityCache<T, Direction> cache;
    private final BlockCapabilityCache<MEStorage, Direction> insertCache;
    private final HandlerStrategy<T, S> handlerStrategy;

    public StorageExportStrategy(BlockCapability<T, Direction> capability,
            HandlerStrategy<T, S> handlerStrategy,
            ServerLevel level,
            BlockPos fromPos,
            Direction fromSide) {
        this.handlerStrategy = handlerStrategy;
        this.cache = BlockCapabilityCache.create(capability, level, fromPos, fromSide);
        this.insertCache = BlockCapabilityCache.create(AECapabilities.ME_STORAGE_INSERT, level, fromPos, fromSide);
    }

    @Override
    public long transfer(StackTransferContext context, AEKey what, long amount) {
        if (!handlerStrategy.isSupported(what)) {
            return 0;
        }

        var adjacentStorage = findTarget();
        if (adjacentStorage == null) {
            return 0;
        }

        var inv = context.getInternalStorage();
        var source = context.getActionSource();

        var extracted = StorageHelper.poweredExtraction(
                context.getEnergySource(),
                inv.getInventory(),
                what,
                amount,
                source,
                Actionable.SIMULATE);

        long wasInserted = adjacentStorage.insert(what, extracted, Actionable.SIMULATE, source);

        if (wasInserted > 0) {
            extracted = StorageHelper.poweredExtraction(
                    context.getEnergySource(),
                    inv.getInventory(),
                    what,
                    wasInserted,
                    source,
                    Actionable.MODULATE);

            wasInserted = adjacentStorage.insert(what, extracted, Actionable.MODULATE, source);

            if (wasInserted < extracted) {
                // Be nice and try to give the overflow back
                long leftover = extracted - wasInserted;
                leftover -= inv.getInventory().insert(what, leftover, Actionable.MODULATE, source);
                if (leftover > 0) {
                    LOG.error("Storage export: adjacent block unexpectedly refused insert, voided {}x{}", leftover,
                            what);
                }
            }
        }

        return wasInserted;
    }

    @Override
    public long push(AEKey what, long amount, Actionable mode) {
        if (!handlerStrategy.isSupported(what)) {
            return 0;
        }

        var adjacentStorage = findTarget();
        if (adjacentStorage == null) {
            return 0;
        }

        return adjacentStorage.insert(what, amount, mode, IActionSource.empty());
    }

    @Nullable
    private InsertTarget findTarget() {
        var meStorage = insertCache.getCapability();
        if (meStorage != null) {
            return meStorage::insert;
        }

        var handler = cache.getCapability();
        if (handler == null) {
            return null;
        }
        return (what, amount, mode, source) -> handlerStrategy.insert(handler, what, amount, mode);
    }

    @FunctionalInterface
    private interface InsertTarget {
        long insert(AEKey what, long amount, Actionable mode, IActionSource source);
    }

    public static StackExportStrategy createItem(ServerLevel level, BlockPos fromPos, Direction fromSide) {
        return new StorageExportStrategy<>(
                Capabilities.Item.BLOCK,
                HandlerStrategy.ITEMS,
                level,
                fromPos,
                fromSide);
    }

    public static StackExportStrategy createFluid(ServerLevel level, BlockPos fromPos, Direction fromSide) {
        return new StorageExportStrategy<>(
                Capabilities.Fluid.BLOCK,
                HandlerStrategy.FLUIDS,
                level,
                fromPos,
                fromSide);
    }
}
