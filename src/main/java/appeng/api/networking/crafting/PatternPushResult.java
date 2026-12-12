package appeng.api.networking.crafting;

/** The outcome of trying to dispatch a batch to a particular provider. */
public enum PatternPushResult {
    /** At least one craft was accepted, which can be less than the whole batch. */
    SUCCESS,
    GRID_NODE_MISSING,
    PATTERN_DOES_NOT_EXIST,
    PATTERN_PROVIDER_LOCKED,
    NO_CRAFT_AVAILABLE,
    NOWHERE_TO_PUSH,
    REJECTED
}
