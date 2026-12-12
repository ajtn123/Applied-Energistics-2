package appeng.server.testplots;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.config.Actionable;
import appeng.api.networking.IFacility.Status;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.core.network.clientbound.FacilityUpdatePacket;
import appeng.helpers.NetworkFacility;
import appeng.menu.implementations.FacilityMenu;
import appeng.menu.locator.FacilityLocator;
import appeng.menu.locator.MenuLocators;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.ImportBusPart;
import appeng.parts.reporting.FacilityTerminalPart;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.SavedBlockEntity;

@TestPlotClass
public final class FacilityTestPlots {
    private FacilityTestPlots() {
    }

    @TestPlot(value = "facility_terminal_counts_transfers_and_saves_view", maxTicks = 400)
    public static void facilityView(PlotBuilder plot) {
        var cable = BlockPos.ZERO;
        var iron = AEItemKey.of(Items.IRON_INGOT);
        plot.cable(cable)
                .part(Direction.NORTH, AEParts.FACILITY_TERMINAL)
                .part(Direction.EAST, AEParts.IMPORT_BUS)
                .part(Direction.WEST, AEParts.EXPORT_BUS, bus -> bus.getConfig().setStack(0, new GenericStack(iron, 1)))
                .part(Direction.UP, AEParts.LEVEL_EMITTER);
        plot.creativeEnergyCell(cable.below());
        plot.storageDrive(cable.south(), Direction.SOUTH);
        plot.chest(cable.east(), new ItemStack(Items.IRON_INGOT, 3));
        plot.chest(cable.west());
        plot.test(helper -> {
            var saved = new SavedBlockEntity(helper);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        helper.assertGridOnline(cable);
                        helper.check(helper.getGrid(cable) == helper.getGrid(cable.south()), "Drive disconnected");
                        helper.assertContainerEmpty(cable.east());
                        helper.assertEquals(cable, 3L, helper.countContainerContentAt(cable.west()).get(iron));
                    })
                    .thenExecute(() -> {
                        var terminal = helper.getPart(cable, Direction.NORTH, FacilityTerminalPart.class);
                        var player = new FakePlayer(helper.getLevel(),
                                new GameProfile(UUID.randomUUID(), "test-facility"));
                        var menu = new FacilityMenu(1, player.getInventory(), terminal);
                        menu.setLocator(MenuLocators.forPart(terminal));
                        player.containerMenu = menu;
                        try {
                            menu.broadcastChanges();
                            helper.assertEquals(cable, 3, menu.rows().size());
                            var importer = helper.getPart(cable, Direction.EAST, ImportBusPart.class);
                            var exporter = helper.getPart(cable, Direction.WEST, ExportBusPart.class);
                            var received = NetworkFacility.snapshot(importer.getGridNode());
                            var sent = NetworkFacility.snapshot(exporter.getGridNode());
                            helper.assertEquals(cable, List.of(new GenericStack(iron, 3)), received.received());
                            helper.assertEquals(cable, List.of(new GenericStack(iron, 3)), sent.sent());
                            helper.check(sent.status() != Status.IDLE, "Recent export should be visible");
                            helper.check(!sent.configured().isEmpty(), "Expected the configured export key");
                            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                                    helper.getLevel().registryAccess(),
                                    ConnectionType.NEOFORGE);
                            try {
                                var packet = new FacilityUpdatePacket(1, 2, sent);
                                FacilityUpdatePacket.STREAM_CODEC.encode(buffer, packet);
                                helper.assertEquals(cable, packet, FacilityUpdatePacket.STREAM_CODEC.decode(buffer));
                            } finally {
                                buffer.release();
                            }
                            int id = menu.rows().entrySet().stream().filter(entry -> entry.getValue().equals(sent))
                                    .findFirst().orElseThrow().getKey();
                            menu.freeze(List.of(id, -1));
                            menu.broadcastChanges();
                            helper.assertEquals(cable, Set.of(sent.address()), terminal.getView());
                            helper.assertEquals(cable, 1, menu.rows().size());
                            helper.check(menu.frozen, "Filtered view must stay frozen");
                        } finally {
                            player.closeContainer();
                        }
                        saved.saveAndRemove(cable);
                    })
                    .thenExecuteAfter(1, saved::restore)
                    .thenWaitUntil(() -> {
                        helper.assertGridOnline(cable);
                        var terminal = helper.getPart(cable, Direction.NORTH, FacilityTerminalPart.class);
                        var exporter = helper.getPart(cable, Direction.WEST, ExportBusPart.class);
                        helper.assertEquals(cable, Set.of(NetworkFacility.snapshot(exporter.getGridNode()).address()),
                                terminal.getView());
                    })
                    .thenSucceed();
        });
    }

    @TestPlot(value = "facility_interface_simulation_expiry_and_disconnect", maxTicks = 400)
    public static void interfaceActivity(PlotBuilder plot) {
        var origin = BlockPos.ZERO;
        var target = origin.east();
        var key = AEItemKey.of(Items.DIAMOND);
        plot.cable(origin).part(Direction.WEST, AEParts.FACILITY_TERMINAL);
        plot.creativeEnergyCell(origin.below());
        plot.drive(origin.north()).addItemCell64k();
        plot.block(target, AEBlocks.INTERFACE);
        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertGridOnline(origin))
                .thenExecute(() -> {
                    var device = helper.getBlockEntity(target, InterfaceBlockEntity.class);
                    var inventory = device.getInterfaceLogic().getInsertInventory();
                    helper.assertEquals(target, 5L,
                            inventory.insert(key, 5, Actionable.SIMULATE, IActionSource.empty()));
                    helper.check(NetworkFacility.snapshot(device.getActionableNode()).received().isEmpty(),
                            "Simulation must not count as throughput");
                    helper.assertEquals(target, 5L,
                            inventory.insert(key, 5, Actionable.MODULATE, IActionSource.empty()));
                    helper.assertEquals(target, List.of(new GenericStack(key, 5)),
                            NetworkFacility.snapshot(device.getActionableNode()).received());
                })
                .thenIdle(210)
                .thenExecute(() -> {
                    var terminal = helper.getPart(origin, Direction.WEST, FacilityTerminalPart.class);
                    var device = helper.getBlockEntity(target, InterfaceBlockEntity.class);
                    var snapshot = NetworkFacility.snapshot(device.getActionableNode());
                    helper.assertEquals(target, Status.IDLE, snapshot.status());
                    helper.check(snapshot.received().isEmpty(), "Old transfers must expire while asleep");
                    var locator = new FacilityLocator(terminal, device);
                    helper.check(locator.connected(), "The terminal and device share a live grid");
                    helper.destroyBlock(target);
                    helper.check(!locator.connected(), "A removed device must lose remote access");
                })
                .thenSucceed());
    }
}
