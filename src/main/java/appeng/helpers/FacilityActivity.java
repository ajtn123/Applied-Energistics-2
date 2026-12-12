package appeng.helpers;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import appeng.api.networking.IFacility.Status;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.hooks.ticking.TickHandler;

/** Ten one-second buckets. An idle node does not need to tick to age out old transfers. */
public final class FacilityActivity {
    private record Bucket(long second, KeyCounter received, KeyCounter sent) {
    }

    private final ArrayDeque<Bucket> history = new ArrayDeque<>();
    private long lastWork = Long.MIN_VALUE;
    private Status status = Status.IDLE;

    private static long second() {
        return TickHandler.instance().getCurrentTick() / 20;
    }

    private void expire(long now) {
        while (!history.isEmpty() && now - history.getFirst().second() >= 10) {
            history.removeFirst();
        }
    }

    public void record(AEKey key, long amount, boolean intoNetwork) {
        if (amount <= 0) {
            return;
        }
        long now = second();
        expire(now);
        if (history.isEmpty() || history.getLast().second() != now) {
            history.addLast(new Bucket(now, new KeyCounter(), new KeyCounter()));
        }
        var bucket = history.getLast();
        var amounts = intoNetwork ? bucket.received() : bucket.sent();
        amounts.add(key, amount);
        if (lastWork != now) {
            working(false);
        }
    }

    public void working(boolean busy) {
        lastWork = second();
        status = busy ? Status.BUSY : Status.WORKING;
    }

    public Status status() {
        return lastWork >= second() - 1 ? status : Status.IDLE;
    }

    public List<GenericStack> transfers(boolean intoNetwork) {
        expire(second());
        if (history.isEmpty()) {
            return List.of();
        }
        var total = new KeyCounter();
        for (var bucket : history) {
            total.addAll(intoNetwork ? bucket.received() : bucket.sent());
        }
        var result = new ArrayList<GenericStack>();
        for (var entry : total) {
            result.add(new GenericStack(entry.getKey(), entry.getLongValue()));
        }
        return result;
    }
}
