package appeng.helpers.patternprovider;

import java.util.Set;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

record MEPatternProviderTarget(MEStorage storage, IActionSource source) implements PatternProviderTarget {
    @Override
    public long insert(AEKey what, long amount, Actionable type) {
        return storage.insert(what, amount, type, source);
    }

    @Override
    public boolean containsPatternInput(Set<AEKey> patternInputs) {
        for (var stack : storage.getAvailableStacks()) {
            if (patternInputs.contains(stack.getKey().dropSecondary())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isEmpty() {
        return storage.getAvailableStacks().isEmpty();
    }
}
