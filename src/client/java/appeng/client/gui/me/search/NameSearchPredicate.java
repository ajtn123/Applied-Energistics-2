package appeng.client.gui.me.search;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;

import appeng.api.stacks.AEKey;
import appeng.menu.me.common.GridInventoryEntry;

final class NameSearchPredicate implements Predicate<GridInventoryEntry> {
    private final String term;

    public NameSearchPredicate(String term) {
        this.term = term.toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean test(GridInventoryEntry gridInventoryEntry) {
        AEKey entryInfo = Objects.requireNonNull(gridInventoryEntry.getWhat());
        String displayName = ExtraNameSearch.plain(entryInfo.getDisplayName());
        // Keep the direct contains call targeted by Just Enough Characters.
        return displayName.toLowerCase(Locale.ROOT).contains(term)
                || ExtraNameSearch.matchesExtra(entryInfo.getDisplayName(), term);
    }
}
