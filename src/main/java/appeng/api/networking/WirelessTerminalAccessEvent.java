package appeng.api.networking;

import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * Fired on the NeoForge game event bus when an AE2 wireless terminal checks its linked grid on the server. Listeners
 * can deny access for the current check. This also applies to a terminal that is already open.
 */
public final class WirelessTerminalAccessEvent extends Event {
    private final ServerPlayer player;
    private final IGrid grid;
    @Nullable
    private Component denialReason;

    public WirelessTerminalAccessEvent(ServerPlayer player, IGrid grid) {
        this.player = player;
        this.grid = grid;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public IGrid getGrid() {
        return grid;
    }

    public void deny(Component reason) {
        denialReason = Objects.requireNonNull(reason);
    }

    @Nullable
    public Component getDenialReason() {
        return denialReason;
    }
}
