package appeng.helpers;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Nameable;

import appeng.api.networking.IFacility;
import appeng.api.networking.IFacility.Address;
import appeng.api.networking.IFacility.Snapshot;
import appeng.api.networking.IFacility.Status;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.GenericStack;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.EnergyLevelEmitterMenu;
import appeng.menu.implementations.StorageLevelEmitterMenu;
import appeng.menu.locator.FacilityLocator;
import appeng.parts.AEBasePart;
import appeng.parts.automation.AbstractLevelEmitterPart;
import appeng.parts.automation.EnergyLevelEmitterPart;
import appeng.parts.automation.IOBusPart;
import appeng.parts.automation.StorageLevelEmitterPart;

public final class NetworkFacility {
    private NetworkFacility() {
    }

    @Nullable
    public static Snapshot snapshot(IGridNode node) {
        if (!node.isActive()) {
            return null;
        }
        var service = node.getService(IFacility.class);
        if (service != null) {
            return service.getFacilitySnapshot();
        }
        var owner = node.getOwner();
        if (!(owner instanceof IActionHost host) || host.getActionableNode() != node) {
            return null;
        }
        FacilityActivity activity;
        Status status;
        switch (owner) {
            case IOBusPart bus -> {
                activity = bus.getFacilityActivity();
                status = activity.status();
            }
            case InterfaceLogicHost iface -> {
                activity = iface.getInterfaceLogic().getFacilityActivity();
                status = activity.status();
            }
            case AbstractLevelEmitterPart emitter -> {
                activity = null;
                status = emitter.isProvidingStrongPower() > 0 ? Status.WORKING : Status.IDLE;
            }
            default -> {
                return null;
            }
        }

        var icon = node.getVisualRepresentation();
        if (icon == null) {
            return null;
        }
        var block = owner instanceof AEBasePart part ? part.getBlockEntity()
                : ((InterfaceLogicHost) owner).getBlockEntity();
        var address = new Address(GlobalPos.of(node.getLevel().dimension(), block.getBlockPos()),
                owner instanceof AEBasePart part ? Optional.ofNullable(part.getSide()) : Optional.empty());
        var title = owner instanceof Nameable named && named.hasCustomName() ? named.getCustomName()
                : icon.getDisplayName();
        var requester = node.getService(ICraftingRequester.class);
        int jobs = requester == null ? 0 : requester.getRequestedJobs().size();
        var configured = new ArrayList<GenericStack>();
        if (owner instanceof IConfigInvHost configHost) {
            var config = configHost.getConfig();
            for (int slot = 0; slot < config.size(); slot++) {
                var stack = config.getStack(slot);
                if (stack != null) {
                    long amount = owner instanceof StorageLevelEmitterPart emitter ? emitter.getReportingValue()
                            : stack.amount();
                    configured.add(new GenericStack(stack.what(), amount));
                }
            }
        }
        return new Snapshot(address, icon, title, status, jobs, configured,
                activity == null ? List.of() : activity.transfers(true),
                activity == null ? List.of() : activity.transfers(false));
    }

    public static void open(IActionHost terminal, IGridNode node, ServerPlayer player) {
        var service = node.getService(IFacility.class);
        if (service != null) {
            service.openFacility(player);
            return;
        }
        if (!(node.getOwner() instanceof IActionHost host)) {
            return;
        }
        var locator = new FacilityLocator(terminal, host);
        switch (host) {
            case IOBusPart bus -> bus.openFacilityMenu(player, locator);
            case InterfaceLogicHost iface -> iface.openMenu(player, locator);
            case StorageLevelEmitterPart emitter -> MenuOpener.open(StorageLevelEmitterMenu.TYPE, player, locator);
            case EnergyLevelEmitterPart emitter -> MenuOpener.open(EnergyLevelEmitterMenu.TYPE, player, locator);
            default -> {
            }
        }
    }
}
