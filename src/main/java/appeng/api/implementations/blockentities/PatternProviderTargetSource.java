package appeng.api.implementations.blockentities;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.AECapabilities;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;

/** Sided router for processing patterns, exposed through {@link AECapabilities#PATTERN_PROVIDER_TARGETS}. */
@FunctionalInterface
public interface PatternProviderTargetSource {
    /**
     * Return authorized, loaded destinations in round-robin order. Return an empty list to pause dispatch, or
     * {@code null} to use the adjacent block's ordinary storage. Called again before retrying buffered inputs.
     * Implementations must avoid loading chunks and provide a stable order while the routing configuration is
     * unchanged.
     */
    @Nullable
    List<Destination> getDestinations(IActionSource source);

    /**
     * The actual receiving block and face identify a route across reloads. Expose at most one storage per such pair.
     * The storage must support insertion simulation and expose its contents for provider blocking checks.
     */
    record Destination(BlockEntity blockEntity, Direction face, MEStorage storage) {
    }
}
