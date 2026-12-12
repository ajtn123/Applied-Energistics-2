package appeng.helpers.patternprovider;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;

import appeng.api.AECapabilities;
import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.implementations.blockentities.PatternProviderTargetSource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.me.storage.CompositeStorage;
import appeng.parts.automation.StackWorldBehaviors;

class PatternProviderTargetCache {
    private final BlockCapabilityCache<MEStorage, Direction> cache;
    private final BlockCapabilityCache<PatternProviderTargetSource, Direction> router;
    private final IActionSource src;
    private final Map<AEKeyType, ExternalStorageStrategy> strategies;

    PatternProviderTargetCache(ServerLevel l, BlockPos pos, Direction direction, IActionSource src) {
        this.cache = BlockCapabilityCache.create(AECapabilities.ME_STORAGE, l, pos, direction);
        this.router = BlockCapabilityCache.create(AECapabilities.PATTERN_PROVIDER_TARGETS, l, pos, direction);
        this.src = src;
        this.strategies = StackWorldBehaviors.createExternalStorageStrategies(l, pos, direction);
    }

    @Nullable
    List<PatternProviderTargetSource.Destination> getDestinations() {
        var source = router.getCapability();
        return source == null ? null : source.getDestinations(src);
    }

    @Nullable
    PatternProviderTarget find(@Nullable MEStorage ownStorage) {
        // our capability first: allows any storage channel
        var meStorage = cache.getCapability();
        if (meStorage != null) {
            return meStorage == ownStorage ? null : new MEPatternProviderTarget(meStorage, src);
        }

        // otherwise fall back to the platform capability
        var externalStorages = new IdentityHashMap<AEKeyType, MEStorage>(2);
        for (var entry : strategies.entrySet()) {
            var wrapper = entry.getValue().createWrapper(false, () -> {
            });
            if (wrapper != null) {
                externalStorages.put(entry.getKey(), wrapper);
            }
        }

        if (!externalStorages.isEmpty()) {
            return new MEPatternProviderTarget(new CompositeStorage(externalStorages), src);
        }

        return null;
    }

}
