package appeng.client.gui.me.crafting;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.config.Settings;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.StackWithBounds;
import appeng.client.gui.me.search.ExtraNameSearch;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.core.localization.GuiText;
import appeng.menu.AEBaseMenu;

/** Common controls for the crafting plan and running job. Filtering never changes the job itself. */
abstract class CraftingTableScreen<M extends AEBaseMenu, E> extends AEBaseScreen<M> {
    private final AbstractTableRenderer<E> table;
    private final Scrollbar scrollbar;
    protected final AETextField search;
    private final int baseHeight;
    private final int baseRows;
    private List<E> source;
    private List<E> visible = List.of();
    private String query = "";

    CraftingTableScreen(M menu, Inventory inventory, Component title, ScreenStyle style,
            Function<AEBaseScreen<?>, AbstractTableRenderer<E>> factory) {
        super(menu, inventory, title, style);
        table = factory.apply(this);
        baseHeight = imageHeight;
        baseRows = table.rows;
        scrollbar = widgets.addScrollBar("scrollbar", Scrollbar.BIG);
        search = widgets.addTextField("search");
        search.setPlaceholder(GuiText.SearchPlaceholder.text());
        search.setResponder(value -> {
            query = value.strip().toLowerCase(Locale.ROOT);
            source = null;
            scrollbar.setCurrentScroll(0);
        });
        addToLeftToolbar(
                new SettingToggleButton<>(Settings.TERMINAL_STYLE, config.getTerminalStyle(), (button, back) -> {
                    var next = button.getNextValue(back);
                    config.setTerminalStyle(next);
                    button.set(next);
                    rebuildWidgets();
                }));
    }

    @Override
    public void init() {
        int maxRows = baseRows + (height - baseHeight - 32) / AbstractTableRenderer.ROW_HEIGHT;
        table.rows = style.getBackground() == null ? baseRows
                : Math.max(baseRows, config.getTerminalStyle().getRows(maxRows));
        imageHeight = baseHeight + (table.rows - baseRows) * AbstractTableRenderer.ROW_HEIGHT;
        super.init();
        scrollbar.setHeight(table.rows * AbstractTableRenderer.ROW_HEIGHT - 1);
    }

    protected final void showEntries(List<E> entries) {
        // The plan and each merged status update supply a fresh list. Avoid looking up names on every frame.
        if (entries != source) {
            source = entries;
            visible = query.isEmpty() ? entries : entries.stream().filter(entry -> {
                var key = table.getEntryStack(entry);
                return ExtraNameSearch.matches(key.getDisplayName(), query)
                        || key.getId().toString().contains(query);
            }).toList();
        }
        scrollbar.setRange(0, Math.max(0, table.getScrollableRows(visible.size())), 1);
    }

    @Override
    public void drawBG(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTicks) {
        if (imageHeight == baseHeight) {
            super.drawBG(graphics, x, y, mouseX, mouseY, partialTicks);
            return;
        }
        graphics.nextStratum();
        // Repeat an interior row, keeping the stock header, bottom border and controls intact.
        var background = style.getBackground().copy();
        int u = background.getSrcX();
        int v = background.getSrcY();
        int step = AbstractTableRenderer.ROW_HEIGHT;
        int split = 19 + step;
        int extra = imageHeight - baseHeight;
        background.src(u, v, imageWidth, split).dest(x, y).blit(graphics);
        for (int offset = 0; offset < extra; offset += step) {
            background.src(u, v + split, imageWidth, step).dest(x, y + split + offset).blit(graphics);
        }
        background.src(u, v + split, imageWidth, baseHeight - split).dest(x, y + split + extra).blit(graphics);
    }

    @Override
    public void drawFG(GuiGraphicsExtractor graphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(graphics, offsetX, offsetY, mouseX, mouseY);
        table.render(graphics, mouseX, mouseY, visible, scrollbar.getCurrentScroll());
    }

    @Override
    public StackWithBounds getStackUnderMouse(double mouseX, double mouseY) {
        var hovered = table.getHoveredStack();
        return hovered != null ? hovered : super.getStackUnderMouse(mouseX, mouseY);
    }
}
