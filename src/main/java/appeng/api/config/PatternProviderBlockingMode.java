package appeng.api.config;

/** Controls when a pattern provider may dispatch ingredients to an adjacent inventory. */
public enum PatternProviderBlockingMode {
    /** Use the provider's existing {@link Settings#BLOCKING_MODE} setting. */
    LEGACY,
    OFF,
    PATTERN_INPUTS,
    ANY_CONTENT,
    SAME_PATTERN
}
