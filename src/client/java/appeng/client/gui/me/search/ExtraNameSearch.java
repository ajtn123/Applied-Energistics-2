package appeng.client.gui.me.search;

import java.util.Locale;
import java.util.function.BiPredicate;

import net.minecraft.network.chat.Component;

/** Additional localized searches supplied by the pack. Queries are already lowercased. */
public final class ExtraNameSearch {
    private static BiPredicate<Component, String> matcher = (name, term) -> false;

    private ExtraNameSearch() {
    }

    public static void setMatcher(BiPredicate<Component, String> search) {
        matcher = search;
    }

    public static boolean matches(Component name, String term) {
        return name.getString().toLowerCase(Locale.ROOT).contains(term) || matchesExtra(name, term);
    }

    static boolean matchesExtra(Component name, String term) {
        return matcher.test(name, term);
    }
}
