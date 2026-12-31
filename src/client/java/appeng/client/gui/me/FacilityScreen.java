package appeng.client.gui.me;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;

import appeng.api.config.Settings;
import appeng.api.networking.IFacility.Snapshot;
import appeng.api.networking.IFacility.Status;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.api.stacks.GenericStack;
import appeng.client.api.AEKeyRendering;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.search.ExtraNameSearch;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.core.AppEng;
import appeng.core.localization.GuiText;
import appeng.menu.implementations.FacilityMenu;
import appeng.util.Icon;

public class FacilityScreen extends AEBaseScreen<FacilityMenu> {
    @Nullable
    private static Consumer<Snapshot> waypoint;
    private static Component waypointHint = Component.empty();

    /** An optional client map integration. Only snapshots already visible in this menu are passed to it. */
    public static void setWaypointAction(Consumer<Snapshot> handler, Component hint) {
        waypoint = handler;
        waypointHint = hint;
    }

    private static final int HEADER = 17;
    private static final int FOOTER = 99;
    private static final int ROW = 36;
    private static final int COLUMNS = 8;
    private static final int IN = 0xff237442;
    private static final int OUT = 0xffa34719;
    private static final int CONFIG = 0xff405985;
    private static final List<GuiText> STATES = List.of(GuiText.FacilityAll, GuiText.FacilityIdle,
            GuiText.FacilityWorking, GuiText.FacilityBusy, GuiText.FacilityActive);
    private static final List<GuiText> JOBS = List.of(GuiText.FacilityAll, GuiText.FacilityHasJobs,
            GuiText.FacilityNoJobs);
    private static final List<GuiText> FLOW = List.of(GuiText.FacilityAll, GuiText.FacilityIn, GuiText.FacilityOut,
            GuiText.FacilityBoth);

    private record Resource(GenericStack stack, GuiText label, int color) {
    }

    private record Row(int id, Snapshot snapshot, List<Resource> resources) {
        static Row of(int id, Snapshot device) {
            var resources = new ArrayList<Resource>();
            device.configured().forEach(stack -> resources.add(new Resource(stack, GuiText.FacilityConfig, CONFIG)));
            device.received().forEach(stack -> resources.add(new Resource(stack, GuiText.FacilityIn, IN)));
            device.sent().forEach(stack -> resources.add(new Resource(stack, GuiText.FacilityOut, OUT)));
            return new Row(id, device, resources);
        }
    }

    private final Scrollbar scroll;
    private final AETextField search;
    private final List<Row> rows = new ArrayList<>();
    private final Map<Integer, Integer> offsets = new HashMap<>();
    private int visible;
    private int revision = -1;
    private int status;
    private int jobs;
    private int flow;
    private AEKey type;
    private AEKey resource;
    private boolean frozen;

    public FacilityScreen(FacilityMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        imageWidth = 195;
        scroll = widgets.addScrollBar("scrollbar", Scrollbar.BIG);
        search = widgets.addTextField("search");
        search.setPlaceholder(GuiText.SearchPlaceholder.text());
        search.setResponder(value -> refresh());
        addToLeftToolbar(
                new SettingToggleButton<>(Settings.TERMINAL_STYLE, config.getTerminalStyle(), (button, back) -> {
                    var next = button.getNextValue(back);
                    config.setTerminalStyle(next);
                    button.set(next);
                    rebuildWidgets();
                }));
        button(() -> status == 0 ? Icon.REDSTONE_IGNORE : Icon.REDSTONE_HIGH,
                () -> GuiText.FacilityStatus.text(STATES.get(status).text()),
                () -> status = (status + 1) % STATES.size());
        button(() -> jobs == 0 ? Icon.VIEW_MODE_ALL : Icon.CRAFT_HAMMER,
                () -> GuiText.FacilityJobs.text(JOBS.get(jobs).text()), () -> jobs = (jobs + 1) % JOBS.size());
        button(() -> switch (flow) {
            case 1 -> Icon.ACCESS_WRITE;
            case 2 -> Icon.ACCESS_READ;
            case 3 -> Icon.ACCESS_READ_WRITE;
            default -> Icon.TYPE_FILTER_ALL;
        }, () -> GuiText.FacilityFlow.text(FLOW.get(flow).text()), () -> flow = (flow + 1) % FLOW.size());
        button(() -> menu.frozen ? Icon.LOCKED : Icon.UNLOCKED,
                () -> menu.frozen ? GuiText.FacilityThaw.text() : GuiText.FacilityFreeze.text(), this::toggleFreeze);
        button(() -> Icon.CLEAR, () -> GuiText.FacilityReset.text(), this::clearFilters);
    }

    private void button(Supplier<Icon> icon, Supplier<Component> tooltip, Runnable action) {
        addToLeftToolbar(new IconButton(ignored -> {
            action.run();
            refresh();
        }) {
            @Override
            protected Icon getIcon() {
                return icon.get();
            }

            @Override
            public List<Component> getTooltipMessage() {
                return List.of(tooltip.get());
            }
        });
    }

    private void clearFilters() {
        type = null;
        resource = null;
        flow = jobs = status = 0;
        search.setValue("");
        scroll.setCurrentScroll(0);
    }

    private void toggleFreeze() {
        if (menu.frozen) {
            menu.freeze(List.of());
        } else if (rows.size() > FacilityMenu.MAX_VIEW) {
            getMinecraft().gui.setOverlayMessage(GuiText.FacilityViewLimit.text(FacilityMenu.MAX_VIEW), false);
        } else if (!rows.isEmpty()) {
            menu.freeze(rows.stream().map(Row::id).toList());
        }
    }

    @Override
    public void init() {
        visible = Math.max(1, config.getTerminalStyle().getRows((height - HEADER - FOOTER - 48) / 18) / 2);
        imageHeight = HEADER + visible * ROW + FOOTER;
        super.init();
        setInitialFocus(search);
        scroll.setHeight(visible * ROW - 2);
        refresh();
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        if (frozen != menu.frozen) {
            frozen = menu.frozen;
            clearFilters();
            refresh();
        }
        if (revision != menu.revision()) {
            refresh();
        }
    }

    private boolean matches(Row row, String text) {
        var device = row.snapshot();
        if (type != null && !type.equals(device.icon())) {
            return false;
        }
        if (status == 4 ? device.status() == Status.IDLE : status != 0 && status != device.status().ordinal() + 1) {
            return false;
        }
        if (jobs == 1 && device.jobs() == 0 || jobs == 2 && device.jobs() > 0) {
            return false;
        }
        if ((flow & 1) != 0 && device.received().isEmpty() || (flow & 2) != 0 && device.sent().isEmpty()) {
            return false;
        }
        if (resource != null && row.resources().stream().noneMatch(r -> resource.equals(r.stack().what()))) {
            return false;
        }
        return text.isEmpty() || ExtraNameSearch.matches(device.name(), text)
                || ExtraNameSearch.matches(device.icon().getDisplayName(), text)
                || ExtraNameSearch.matches(location(device), text)
                || row.resources().stream()
                        .anyMatch(r -> ExtraNameSearch.matches(r.stack().what().getDisplayName(), text));
    }

    private void refresh() {
        revision = menu.revision();
        var text = search.getValue().strip().toLowerCase(Locale.ROOT);
        rows.clear();
        var snapshots = menu.rows();
        offsets.keySet().retainAll(snapshots.keySet());
        snapshots.forEach((id, snapshot) -> {
            var row = Row.of(id, snapshot);
            if (matches(row, text)) {
                rows.add(row);
            }
        });
        rows.sort(Comparator.comparing((Row r) -> r.snapshot().name().getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(Row::id));
        scroll.setRange(0, Math.max(0, rows.size() - visible), 1);
    }

    private static Component location(Snapshot device) {
        var address = device.address();
        var world = address.pos().dimension().identifier();
        var place = GuiText.FacilityLocation.text(
                Component.translatableWithFallback(world.toLanguageKey(Level.TRANSLATION_PREFIX), world.toString()),
                address.pos().pos().toShortString());
        return address.side()
                .map(side -> GuiText.FacilitySide.text(place, Component.translatable("gui.ae2.side." + side.getName())))
                .orElse(place);
    }

    private void locate(Snapshot device) {
        var client = getMinecraft();
        var target = device.address().pos();
        client.gui.setOverlayMessage(location(device), false);
        if (client.level != null && client.level.dimension().equals(target.dimension())) {
            try (var ignored = client.collectPerTickGizmos()) {
                Gizmos.cuboid(target.pos(), 0.02f, GizmoStyle.strokeAndFill(0xff62eaff, 3, 0x4051ddff))
                        .setAlwaysOnTop().persistForMillis(15000);
                Gizmos.billboardTextOverBlock(device.name().getString(), target.pos(), 0, 0xff62eaff, 1)
                        .setAlwaysOnTop().persistForMillis(15000);
            }
            onClose();
        }
    }

    @Override
    public void drawBG(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partial) {
        var texture = AppEng.makeId("textures/guis/patternaccessterminal.png");
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, imageWidth, HEADER, 256, 256);
        for (int i = 0; i < visible * 2; i++) {
            int source = i == 0 ? 17 : i == visible * 2 - 1 ? 89 : 53;
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + HEADER + i * 18, 0, source,
                    imageWidth, 18, 256, 256);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + HEADER + visible * ROW,
                0, 125, imageWidth, FOOTER, 256, 256);
        graphics.nextStratum();
    }

    @Override
    public void drawFG(GuiGraphicsExtractor graphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        int color = style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
        if (rows.isEmpty()) {
            graphics.text(font, GuiText.FacilityEmpty.text(), 10, HEADER + 6, color, false);
        }
        for (int i = 0; i < visible && scroll.getCurrentScroll() + i < rows.size(); i++) {
            var row = rows.get(scroll.getCurrentScroll() + i);
            var device = row.snapshot();
            int y = HEADER + i * ROW;
            int statusColor = switch (device.status()) {
                case IDLE -> 0xff686868;
                case WORKING -> IN;
                case BUSY -> OUT;
            };
            graphics.fill(8, y + 2, 10, y + 34, statusColor);
            AEKeyRendering.drawInGui(getMinecraft(), graphics, 12, y + 1, device.icon());
            var state = STATES.get(device.status().ordinal() + 1).getLocal();
            int right = 168 - font.width(state);
            graphics.text(font, font.plainSubstrByWidth(device.name().getString(), Math.max(0, right - 34)),
                    31, y + 5, color, false);
            graphics.text(font, state, right, y + 5, statusColor, false);
            graphics.text(font, Integer.toString(device.jobs()), 13, y + 23, color, false);

            int first = firstResource(row);
            for (int j = 0; j < COLUMNS && j + first < row.resources().size(); j++) {
                var entry = row.resources().get(j + first);
                int x = 30 + j * 18;
                AEKeyRendering.drawInGui(getMinecraft(), graphics, x, y + 18, entry.stack().what());
                graphics.fill(x, y + 34, x + 16, y + 35, entry.color());
            }
            if (isHovering(8, y, 164, ROW, mouseX, mouseY)) {
                var tip = new ArrayList<Component>();
                var selected = resourceAt(row, mouseX - offsetX, mouseY - offsetY - y);
                if (selected != null) {
                    var stack = selected.stack();
                    tip.add(stack.what().getDisplayName());
                    tip.add(selected.label().text());
                    String amount = stack.what().formatAmount(stack.amount(), AmountFormat.FULL);
                    tip.add(selected.color() == CONFIG ? Component.literal(amount) : GuiText.FacilityRate.text(amount));
                    tip.add(GuiText.FacilityFilter.text());
                } else {
                    tip.add(device.name());
                    tip.add(location(device));
                    tip.add(GuiText.FacilityJobs.text(device.jobs()));
                    tip.add(GuiText.FacilityOpen.text());
                    tip.add(GuiText.FacilityLocate.text());
                    if (waypoint != null) {
                        tip.add(waypointHint);
                    }
                    tip.add(GuiText.FacilityByType.text());
                }
                if (row.resources().size() > COLUMNS) {
                    tip.add(GuiText.FacilityScroll.text());
                }
                drawTooltipWithHeader(graphics, mouseX, mouseY, tip);
            }
        }
    }

    private int firstResource(Row row) {
        return Math.clamp(offsets.getOrDefault(row.id(), 0), 0, Math.max(0, row.resources().size() - COLUMNS));
    }

    @Nullable
    private Resource resourceAt(Row row, int x, int y) {
        if (y < 18 || x < 30 || x >= 30 + COLUMNS * 18) {
            return null;
        }
        int index = firstResource(row) + (x - 30) / 18;
        return index < row.resources().size() ? row.resources().get(index) : null;
    }

    @Nullable
    private Row rowAt(double x, double y) {
        if (!isHovering(8, HEADER, 164, visible * ROW, x, y)) {
            return null;
        }
        int index = scroll.getCurrentScroll() + ((int) y - topPos - HEADER) / ROW;
        return index < rows.size() ? rows.get(index) : null;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        var row = rowAt(x, y);
        if (row != null && getMinecraft().hasShiftDown() && dy != 0) {
            int max = Math.max(0, row.resources().size() - COLUMNS);
            offsets.put(row.id(), Math.clamp(firstResource(row) - (int) Math.signum(dy), 0, max));
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 1 && search.isMouseOver(event.x(), event.y())) {
            search.setValue("");
            return true;
        }
        var row = rowAt(event.x(), event.y());
        if (row == null || event.button() > 1) {
            return super.mouseClicked(event, doubleClick);
        }
        int x = (int) event.x() - leftPos;
        int y = ((int) event.y() - topPos - HEADER) % ROW;
        var selected = resourceAt(row, x, y);
        if (event.button() == 1) {
            if (waypoint != null && getMinecraft().hasShiftDown()) {
                waypoint.accept(row.snapshot());
            } else {
                locate(row.snapshot());
            }
        } else if (selected != null) {
            var key = selected.stack().what();
            resource = key.equals(resource) ? null : key;
            refresh();
        } else if (x < 30 && y < 18) {
            var key = row.snapshot().icon();
            type = key.equals(type) ? null : key;
            refresh();
        } else {
            menu.open(row.id());
        }
        return true;
    }
}
