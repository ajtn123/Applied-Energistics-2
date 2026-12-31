package appeng.core.localization;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public interface LocalizationEnum {

    String getEnglishText();

    String getTranslationKey();

    default MutableComponent text() {
        return Component.translatable(getTranslationKey());
    }

    /**
     * Whole numbers get thousands separators. Pass an ID as a string.
     */
    default MutableComponent text(Object... args) {
        return Component.translatable(getTranslationKey(), Arrays.stream(args)
                .map(arg -> arg instanceof Integer || arg instanceof Long ? NumberFormat.getInstance(Locale.ROOT).format(arg) : arg)
                .toArray());
    }

    default MutableComponent withSuffix(String text) {
        return text().copy().append(text);
    }

    default MutableComponent withSuffix(Component text) {
        return text().copy().append(text);
    }

}
