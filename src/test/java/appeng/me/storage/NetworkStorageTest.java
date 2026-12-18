package appeng.me.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

class NetworkStorageTest {
    @org.junit.jupiter.api.Test
    void limitsStorageActivityToThirtyBuckets() {
        var activity = new NetworkStorage.MountActivity();
        long second = 1_000_000_000L;
        activity.record(0);
        activity.record(second - 1);
        activity.record(second);
        assertEquals(3, activity.recent(30 * second - 1));
        assertEquals(1, activity.recent(30 * second));
        assertEquals(0, activity.recent(31 * second));
        activity.record(60 * second);
        assertEquals(0, activity.recent(90 * second));
    }

    @org.junit.jupiter.api.Test
    void detectsInfiniteStorageThroughRecursiveMounts() {
        var network = new NetworkStorage();
        var infinite = mock(MEStorage.class);
        when(infinite.isInfinite()).thenReturn(true);
        network.mount(1, new DelegatingMEInventory(network));
        assertEquals(false, network.isInfinite());
        network.mount(0, infinite);
        assertEquals(true, network.isInfinite());
        network.unmount(infinite);
        assertEquals(false, network.isInfinite());
    }

    @org.junit.jupiter.api.Test
    void neverCountsStaleExternalBalanceAfterAuthorityMoves() {
        var network = new NetworkStorage();
        var key = mock(AEKey.class);
        var type = mock(AEKeyType.class);
        when(key.getPrimaryKey()).thenReturn(key);
        var face = new AtomicInteger(0);
        var west = new CompositeStorage(Map.of(type, sharedView(key, face, 0)));
        var east = new CompositeStorage(Map.of(type, sharedView(key, face, 1)));
        network.mount(0, west);
        network.mount(0, east);
        west.onTick();
        east.onTick();
        assertEquals(731, network.getAvailableStacks().get(key));

        face.set(1);
        east.onTick();
        // West's normal tick cache still holds the old 731 units.
        assertEquals(731, network.getAvailableStacks().get(key));
    }

    private static MEStorage sharedView(AEKey key, AtomicInteger owner, int face) {
        var delegate = mock(MEStorage.class);
        when(delegate.requiresLiveAvailability()).thenReturn(true);
        doAnswer(call -> {
            if (owner.get() == face) {
                call.<KeyCounter>getArgument(0).add(key, 731);
            }
            return null;
        }).when(delegate).getAvailableStacks(any(KeyCounter.class));
        return delegate;
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void appliesChangesQueuedByFailedTransfer(boolean insert) {
        var network = new NetworkStorage();
        var failing = mock(MEStorage.class);
        var replacement = mock(MEStorage.class);
        var key = mock(AEKey.class);
        var source = IActionSource.empty();
        when(failing.getEstimatedStackCount()).thenReturn(1);
        when(replacement.getEstimatedStackCount()).thenReturn(2);
        network.mount(0, failing);

        var transfer = insert ? when(failing.insert(key, 1, Actionable.MODULATE, source))
                : when(failing.extract(key, 1, Actionable.MODULATE, source));
        transfer.thenAnswer(call -> {
            network.unmount(failing);
            network.mount(0, replacement);
            throw new IllegalStateException("Transfer failed");
        });

        assertThrows(IllegalStateException.class, () -> {
            if (insert) {
                network.insert(key, 1, Actionable.MODULATE, source);
            } else {
                network.extract(key, 1, Actionable.MODULATE, source);
            }
        });
        assertEquals(2, network.getEstimatedStackCount());
        assertEquals(1, network.getMountCount());
        assertEquals(3, network.getRecentMountChanges());
        network.unmount(failing);
        assertEquals(3, network.getRecentMountChanges());
        network.unmount(replacement);
        assertEquals(0, network.getMountCount());
        assertEquals(4, network.getRecentMountChanges());
    }
}
