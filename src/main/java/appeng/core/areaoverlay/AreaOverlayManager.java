package appeng.core.areaoverlay;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import appeng.api.util.DimensionalBlockPos;

/**
 * Knows which areas the client shows in the level. The block entities that own the areas add and remove them.
 */
public final class AreaOverlayManager {

    private static final AreaOverlayManager INSTANCE = new AreaOverlayManager();

    // In singleplayer, block entities also remove their areas on the server's thread
    private final Map<DimensionalBlockPos, IAreaOverlayDataSource> areas = new ConcurrentHashMap<>();

    private AreaOverlayManager() {
    }

    public static AreaOverlayManager getInstance() {
        return INSTANCE;
    }

    public void showArea(IAreaOverlayDataSource area) {
        areas.put(area.getOverlaySourceLocation(), area);
    }

    public void removeArea(IAreaOverlayDataSource area) {
        areas.remove(area.getOverlaySourceLocation());
    }

    public Collection<IAreaOverlayDataSource> getVisible() {
        return Collections.unmodifiableCollection(areas.values());
    }
}
