package appeng.crafting.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import appeng.api.stacks.AEKeyType;
import appeng.util.BootstrapMinecraft;

@BootstrapMinecraft
class ElapsedTimeTrackerTest {
    @Test
    void progressNormalizesItemsAndBuckets() {
        var tracker = new ElapsedTimeTracker();
        assertEquals(1f, tracker.getProgress());
        assertEquals(Integer.MAX_VALUE, tracker.getScaledProgress());

        tracker.addMaxItems(1, AEKeyType.items());
        tracker.addMaxItems(AEKeyType.fluids().getAmountPerUnit(), AEKeyType.fluids());
        assertEquals(0, tracker.getScaledProgress());

        tracker.decrementItems(1, AEKeyType.items());
        assertEquals(0.5f, tracker.getProgress());
        assertEquals(1 << 30, tracker.getScaledProgress());

        tracker.decrementItems(AEKeyType.fluids().getAmountPerUnit(), AEKeyType.fluids());
        assertEquals(Integer.MAX_VALUE, tracker.getScaledProgress());
        tracker.decrementItems(1, AEKeyType.items());
        assertEquals(Integer.MAX_VALUE, tracker.getScaledProgress());
    }
}
