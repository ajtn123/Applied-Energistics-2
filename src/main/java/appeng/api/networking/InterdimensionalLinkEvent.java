package appeng.api.networking;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Fired on creation and before grid ticks for a connection between two levels. Blocking a link separates the grids
 * until the next successful check, preserving the connection handle held by both endpoints.
 */
public final class InterdimensionalLinkEvent extends Event {
    private final ServerLevel first;
    private final ServerLevel second;
    private boolean blocked;

    public InterdimensionalLinkEvent(ServerLevel first, ServerLevel second) {
        this.first = first;
        this.second = second;
    }

    public ServerLevel first() {
        return first;
    }

    public ServerLevel second() {
        return second;
    }

    public void block() {
        blocked = true;
    }

    public boolean isBlocked() {
        return blocked;
    }
}
