package appeng.client.gui.me.search;

import java.util.Locale;
import java.util.function.BiPredicate;

import net.minecraft.ChatFormatting;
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
        return plain(name).toLowerCase(Locale.ROOT).contains(term) || matchesExtra(name, term);
    }

    /** The name as players read it. Names from language files can contain color codes, also inside words. */
    public static String plain(Component name) {
        String text = name.getString();
        return text.indexOf(ChatFormatting.PREFIX_CODE) < 0 ? text : ChatFormatting.stripFormatting(text);
    }

    static boolean matchesExtra(Component name, String term) {
        return matcher.test(name, term);
    }
}
