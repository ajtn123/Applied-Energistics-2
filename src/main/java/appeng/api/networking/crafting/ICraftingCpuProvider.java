package appeng.api.networking.crafting;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import appeng.api.networking.IGridNodeService;
import appeng.api.networking.events.GridCraftingCpuChange;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.IConfigManager;
import appeng.me.cluster.implementations.CraftingCPUCluster;

/**
 * A machine may register this service on its actionable grid node to host one or more independent crafting CPUs. AE2
 * handles planning, selection, job execution, returns and links. The machine owns each CPU's lifetime and saves its
 * state in a separate child tag. Restore it after the host has a server level and before connecting the node.
 */
public interface ICraftingCpuProvider extends IGridNodeService, IActionHost {
    BlockEntity getCpuHost();

    /**
     * Return a stable collection of CPUs created by this provider. Keep busy CPUs available until their jobs and
     * buffered returns have drained, or save them for restoration. Call {@link #requestCpuUpdate()} on changes.
     */
    Set<ManagedCpu> getCraftingCpus();

    /**
     * Whether automatic selection can provision a CPU for this source. The confirmation menu polls this without
     * reserving capacity. Only allocate a CPU when {@link #offerCpu} is called at submission.
     */
    default boolean canOfferCpu(long bytes, IActionSource source) {
        return false;
    }

    /**
     * Called when the network has no suitable existing CPU. A machine with spare capacity can provision a CPU for the
     * request and add it to {@link #getCraftingCpus()} before returning it. AE2 rechecks eligibility and schedules a
     * refresh. Returning a CPU does not guarantee that the ingredients will be available.
     */
    @Nullable
    default ManagedCpu offerCpu(ICraftingPlan plan, IActionSource source) {
        return null;
    }

    /**
     * The co-processors of the CPU that {@link #offerCpu} would provision. Automatic selection asks the provider with
     * the most of them first, or the one with the fewest if the request does not prefer speed.
     */
    default int getOfferedCoProcessors() {
        return 0;
    }

    default ManagedCpu createCpu(long storageBytes, int coProcessors, @Nullable Component name) {
        return new CraftingCPUCluster(this, storageBytes, coProcessors, name);
    }

    default void saveCpuChanges() {
        getCpuHost().setChanged();
    }

    default void requestCpuUpdate() {
        var node = getActionableNode();
        if (node != null) {
            node.getGrid().postEvent(new GridCraftingCpuChange(node));
        }
    }

    interface ManagedCpu extends ICraftingCPU {
        /** A finished CPU can still be holding resources when network storage is full. */
        boolean hasBufferedReturns();

        /** Stop the job and hand any resources the network cannot receive back to the dismantled host. */
        void dismantle(KeyCounter returns);

        IConfigManager getConfigManager();

        void writeToNBT(ValueOutput output);

        void readFromNBT(ValueInput input);
    }
}
