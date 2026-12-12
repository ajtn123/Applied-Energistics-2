package appeng.api.networking.crafting;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.KeyCounter;

/** Supplies one reserved set of pattern inputs at a time during a synchronous provider dispatch. */
public interface CraftingBatch {
    /**
     * Returns the inputs for the next craft, or {@code null} when there is no more work available. The reservation
     * stays the same until the provider accepts it. Providers can inspect the inputs but must leave them unchanged.
     */
    @Nullable
    KeyCounter[] inputs();

    /**
     * Commits the current reservation after the provider has accepted the craft. Call exactly once per accepted craft.
     * The caller keeps any input reservation that the provider leaves unaccepted.
     */
    void accept();
}
