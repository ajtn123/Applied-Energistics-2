package appeng.me.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

class NetworkStorageTest {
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
    }
}
