package appeng.menu.implementations;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.api.networking.IFacility.Address;
import appeng.api.networking.IFacility.Snapshot;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.core.network.clientbound.FacilityUpdatePacket;
import appeng.helpers.NetworkFacility;
import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.guisync.GuiSync;

public class FacilityMenu extends AEBaseMenu {
    public interface Host extends IActionHost {
        Set<Address> getView();

        void saveView(Set<Address> addresses);
    }

    public static final MenuType<FacilityMenu> TYPE = MenuTypeBuilder
            .create((id, inv, host) -> new FacilityMenu(id, inv, host), Host.class)
            .build("facility_terminal");
    private static final ClientActionKey<Integer> OPEN = new ClientActionKey<>("open_facility");
    private static final ClientActionKey<List<Integer>> FREEZE = new ClientActionKey<>("freeze_facilities");
    public static final int MAX_VIEW = 6000;

    private final Host terminal;
    private final Map<IGridNode, Integer> ids = new IdentityHashMap<>();
    private final Map<Integer, Snapshot> rows = new HashMap<>();
    private int nextId;
    private int delay;
    private int revision;

    @GuiSync(1)
    public boolean frozen;

    public FacilityMenu(int id, Inventory inventory, Host host) {
        this(TYPE, id, inventory, host);
    }

    protected FacilityMenu(MenuType<?> type, int id, Inventory inventory, Host host) {
        super(type, id, inventory, host);
        terminal = host;
        createPlayerInventorySlots(inventory);
        registerClientAction(OPEN, ByteBufCodecs.VAR_INT, this::open);
        registerClientAction(FREEZE, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_VIEW)), this::freeze);
    }

    @Nullable
    private IGrid grid() {
        var node = terminal.getActionableNode();
        return node != null && node.isActive() ? node.getGrid() : null;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!isServerSide() || !isValidMenu()) {
            return;
        }
        var view = terminal.getView();
        if (--delay > 0 && frozen == !view.isEmpty()) {
            return;
        }
        delay = 20;
        frozen = !view.isEmpty();
        var grid = grid();
        var seen = new HashSet<Integer>();
        if (grid != null) {
            for (var node : grid.getNodes()) {
                var snapshot = NetworkFacility.snapshot(node);
                if (snapshot == null || frozen && !view.contains(snapshot.address())) {
                    continue;
                }
                int id = ids.computeIfAbsent(node, ignored -> nextId++);
                seen.add(id);
                if (!snapshot.equals(rows.put(id, snapshot))) {
                    sendPacketToClient(new FacilityUpdatePacket(containerId, id, snapshot));
                }
            }
        }
        ids.values().removeIf(id -> {
            if (seen.contains(id)) {
                return false;
            }
            rows.remove(id);
            sendPacketToClient(new FacilityUpdatePacket(containerId, id, null));
            return true;
        });
    }

    public void receive(FacilityUpdatePacket packet) {
        if (packet.menu() != containerId || !isClientSide()) {
            return;
        }
        if (packet.snapshot() == null) {
            rows.remove(packet.id());
        } else {
            rows.put(packet.id(), packet.snapshot());
        }
        revision++;
    }

    public int revision() {
        return revision;
    }

    public Map<Integer, Snapshot> rows() {
        return Map.copyOf(rows);
    }

    public void freeze(List<Integer> selected) {
        if (isClientSide()) {
            sendClientAction(FREEZE, selected);
            return;
        }
        if (!isValidMenu() || grid() == null) {
            return;
        }
        var saved = new HashSet<Address>();
        for (int id : selected) {
            var snapshot = rows.get(id);
            if (snapshot != null) {
                saved.add(snapshot.address());
            }
        }
        if (selected.isEmpty() || !saved.isEmpty()) {
            terminal.saveView(saved);
            delay = 0;
        }
    }

    public void open(int id) {
        if (isClientSide()) {
            sendClientAction(OPEN, id);
            return;
        }
        var grid = grid();
        var row = rows.get(id);
        if (!isValidMenu() || grid == null || row == null || getPlayer().containerMenu != this) {
            return;
        }
        // Resolve the node again. An id from the last update cannot open a removed or disconnected machine.
        for (var node : grid.getNodes()) {
            if (ids.getOrDefault(node, -1) == id) {
                var current = NetworkFacility.snapshot(node);
                if (current != null && current.address().equals(row.address())) {
                    NetworkFacility.open(terminal, node, (ServerPlayer) getPlayer());
                }
                return;
            }
        }
    }
}
