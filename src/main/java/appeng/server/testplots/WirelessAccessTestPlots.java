package appeng.server.testplots;

import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.networking.GridHelper;
import appeng.api.networking.InterdimensionalLinkEvent;
import appeng.api.networking.WirelessTerminalAccessEvent;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.GridConnection;
import appeng.menu.locator.MenuLocators;
import appeng.server.testworld.PlotBuilder;

@TestPlotClass
public final class WirelessAccessTestPlots {
    private WirelessAccessTestPlots() {
    }

    @TestPlot("interdimensional_link_suspension")
    public static void linkSuspension(PlotBuilder plot) {
        plot.creativeEnergyCell(BlockPos.ZERO);
        plot.test(helper -> helper.startSequence()
                .thenExecute(() -> {
                    var level = helper.getLevel();
                    var remote = level.getServer().getLevel(Level.NETHER);
                    var local = helper.getGridNode(BlockPos.ZERO);
                    var endpoint = GridHelper.createManagedNode(new Object(), (owner, node) -> {
                    }).setInWorldNode(false);
                    endpoint.create(remote, null);
                    var other = endpoint.getNode();
                    var link = GridHelper.createConnection(local, other);
                    helper.check(local.getGrid() == other.getGrid(), "Initial connection failed");
                    Consumer<InterdimensionalLinkEvent> storm = event -> {
                        if (event.first() == remote || event.second() == remote)
                            event.block();
                    };
                    NeoForge.EVENT_BUS.addListener(storm);
                    try {
                        GridConnection.refreshRemoteLinks();
                        helper.check(local.getGrid() != other.getGrid(), "Blocked link did not split");
                        helper.check(link == GridHelper.createConnection(local, other), "Suspended handle changed");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(storm);
                    }
                    GridConnection.refreshRemoteLinks();
                    helper.check(local.getGrid() == other.getGrid(), "Lost connection after storm");
                    link.destroy();
                    NeoForge.EVENT_BUS.addListener(storm);
                    try {
                        var blocked = GridHelper.createConnection(local, other);
                        helper.check(local.getGrid() != other.getGrid(), "New link bypassed block");
                        blocked.destroy();
                        GridHelper.createConnection(local, other);
                        endpoint.destroy();
                    } finally {
                        NeoForge.EVENT_BUS.unregister(storm);
                    }
                    GridConnection.refreshRemoteLinks();
                    helper.check(local.getConnections().isEmpty(), "Removed endpoint reconnected");
                })
                .thenSucceed());
    }

    @TestPlot("wireless_terminal_rechecks_access_policy")
    public static void rechecksAccessPolicy(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        var key = AEItemKey.of(Items.IRON_INGOT);
        plot.blockState(pos, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        plot.cable(pos.below());
        plot.creativeEnergyCell(pos.below().below());
        plot.drive(pos.below().east()).addItemCell64k().add(key, 4);

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.check(helper.getGridNode(pos).isActive(), "Access point must be online"))
                .thenExecute(() -> {
                    var grid = helper.getGrid(pos);
                    var abs = helper.absolutePos(pos);
                    var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-wireless"));
                    player.setPos(abs.getX() + 1.5, abs.getY(), abs.getZ() + 0.5);
                    var terminal = AEItems.WIRELESS_TERMINAL;
                    var stack = terminal.stack();
                    terminal.get().injectAEPower(stack, Double.MAX_VALUE, Actionable.MODULATE);
                    GridLinkables.get(terminal).link(stack, GlobalPos.of(helper.getLevel().dimension(), abs));
                    player.getInventory().setItem(0, stack);
                    var host = terminal.get().getMenuHost(player, MenuLocators.forInventorySlot(0), null);
                    helper.check(host != null && host.getLinkStatus().connected(), "Terminal must start connected");

                    var inventory = host.getInventory();
                    helper.assertEquals(pos, 4L, inventory.getAvailableStacks().get(key));
                    var reason = Component.literal("Test signal block");
                    Consumer<WirelessTerminalAccessEvent> deny = event -> {
                        if (event.getPlayer() == player && event.getGrid() == grid) {
                            event.deny(reason);
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(deny);
                    try {
                        host.tick();
                        helper.check(!host.getLinkStatus().connected(), "Terminal must disconnect");
                        helper.assertEquals(pos, reason, host.getLinkStatus().statusDescription());
                        helper.assertEquals(pos, 0L, inventory.getAvailableStacks().get(key));
                    } finally {
                        NeoForge.EVENT_BUS.unregister(deny);
                    }

                    host.tick();
                    helper.check(host.getLinkStatus().connected(), "Terminal must reconnect");
                    helper.assertEquals(pos, 4L, inventory.getAvailableStacks().get(key));
                })
                .thenSucceed());
    }
}
