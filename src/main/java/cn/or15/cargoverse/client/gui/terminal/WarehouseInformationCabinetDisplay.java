package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.gui.instrument.CompactPercentageBar;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.WarehouseInformationCabinetViewState;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Instrument-composed single-mode inventory display for the warehouse cabinet. */
public final class WarehouseInformationCabinetDisplay {
    static final int ENTRIES_PER_PAGE = 4;
    static final int ENTRY_SLOTS = 24;
    static final int CAPACITY_SLOTS = 9;
    static final int PAGE_SLOTS = 5;
    static final int MODE_SLOTS = 7;

    private static final SplitFlapDisplay ENTRY = new SplitFlapDisplay(
        ENTRY_SLOTS, SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("inventory_cargo_name"));
    private static final SplitFlapDisplay CAPACITY = new SplitFlapDisplay(
        CAPACITY_SLOTS, SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("inventory_capacity"));
    private static final SplitFlapDisplay PAGE = new SplitFlapDisplay(
        PAGE_SLOTS, SplitFlapDisplay.Alignment.CENTER,
        InstrumentInfo.localized("inventory_page"));
    private static final SplitFlapDisplay MODE = new SplitFlapDisplay(
        MODE_SLOTS, SplitFlapDisplay.Alignment.CENTER,
        InstrumentInfo.localized("inventory_mode"));
    private static final IconMonitor ICON = new IconMonitor(
        InstrumentInfo.localized("inventory_cargo_icon"));
    private static final CompactPercentageBar FILL = new CompactPercentageBar(
        InstrumentInfo.localized("inventory_fill"));
    private static final double[] ROW_Y = {22.0D, 79.0D, 136.0D, 193.0D};

    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       WarehouseInformationCabinetViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        AnimationState animation = this.animations.stateFor(state.animationKey());
        if (!state.bound()) {
            renderUnbound(context, animation);
            return;
        }
        if ("page_status".equals(context.surfaceId())) {
            renderPageStatus(context, state, animation);
            return;
        }
        if (!"inventory".equals(context.surfaceId())) return;
        context.drawText(Component.literal(state.selectedModeLabel() + "目录"),
            5, 7, 0.68D,
            WorldUiRenderLayers.CONTENT, CargoUiPalette.ACCENT);
        renderColumn(context, state, 4.0D, animation.entries);
    }

    private static void renderUnbound(WorldUiRenderContext context,
                                      AnimationState animation) {
        if ("page_status".equals(context.surfaceId())) {
            MODE.renderAnimated(context, TerminalDisplayText.unbound(),
                new SurfaceRect(0, 112, 128, 32),
                WorldUiRenderLayers.CONTENT, animation.mode);
            PAGE.renderAnimated(context, "",
                new SurfaceRect(8, 156, 112, 32),
                WorldUiRenderLayers.CONTENT, animation.page);
            return;
        }
        if (!"inventory".equals(context.surfaceId())) return;
        for (int row = 0; row < ENTRIES_PER_PAGE; row++) {
            renderEntry(context, null, null, false,
                row == 0 ? TerminalDisplayText.unbound() : "", 4.0D,
                ROW_Y[row], animation.entries.names[row],
                animation.entries.capacities[row],
                animation.entries.icons[row]);
        }
    }

    private static void renderColumn(WorldUiRenderContext context,
                                     WarehouseInformationCabinetViewState state,
                                     double x,
                                     ColumnAnimation animation) {
        int count = state.selectedEntryCount();
        int page = page(count, state.selectedPage());
        int first = page * ENTRIES_PER_PAGE;
        for (int row = 0; row < ENTRIES_PER_PAGE; row++) {
            int entryIndex = first + row;
            TradePointSupplyEntry entry = !state.inputMode() && entryIndex < count
                ? state.outputEntries().get(entryIndex) : null;
            String good = entryIndex >= count ? null : state.inputMode()
                ? state.acquisitionGoods().get(entryIndex) : entry.cargoGood();
            String emptyLabel = count == 0 && row == 0 ? "暂无货物" : "";
            renderEntry(context, good, entry, state.inputMode(), emptyLabel, x, ROW_Y[row],
                animation.names[row], animation.capacities[row],
                animation.icons[row]);
        }
    }

    private static void renderPageStatus(WorldUiRenderContext context,
                                         WarehouseInformationCabinetViewState state,
                                         AnimationState animation) {
        MODE.renderAnimated(context, state.selectedModeLabel(),
            new SurfaceRect(0, 112, 128, 32), WorldUiRenderLayers.CONTENT,
            animation.mode);
        PAGE.renderAnimated(context,
            pageLabel(state.selectedPage(), state.selectedEntryCount()),
            new SurfaceRect(8, 156, 112, 32), WorldUiRenderLayers.CONTENT,
            animation.page);
    }

    private static void renderEntry(WorldUiRenderContext context,
                                    String good, TradePointSupplyEntry entry, boolean acquisition,
                                    String emptyLabel, double x, double y,
                                    SplitFlapDisplay.AnimationState nameAnimation,
                                    SplitFlapDisplay.AnimationState capacityAnimation,
                                    IconMonitor.AnimationState iconAnimation) {
        SurfaceRect iconBounds = new SurfaceRect(x, y + 1, 27, 25);
        if (good == null) {
            ICON.renderEmpty(context, iconBounds,
                WorldUiRenderLayers.CONTENT, iconAnimation);
        } else {
            ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(good),
                iconBounds, WorldUiRenderLayers.CONTENT, iconAnimation);
        }
        String value = good == null ? emptyLabel : TerminalDisplayText.fitWithSuffix(
            CargoGoodNames.name(good).getString(), "", ENTRY_SLOTS);
        ENTRY.renderAnimated(context, value,
            new SurfaceRect(x + 29, y, 219, 22),
            WorldUiRenderLayers.CONTENT, nameAnimation);
        if (!acquisition && entry != null && !entry.unlimited()) {
            FILL.render(context, normalized(entry),
                new SurfaceRect(x + 29, y + 24, 96, 27),
                WorldUiRenderLayers.CONTENT);
        }
        CAPACITY.renderAnimated(context, good == null ? ""
            : acquisition ? "长期收购" : capacityValue(entry),
            new SurfaceRect(x + 133, y + 24, 115, 27),
            WorldUiRenderLayers.CONTENT, capacityAnimation);
    }

    static int page(int entryCount, int requestedPage) {
        int pages = pageCount(entryCount);
        return Math.min(Math.max(0, requestedPage), pages - 1);
    }

    static int pageCount(int entryCount) {
        return Math.max(1, (Math.max(0, entryCount) + ENTRIES_PER_PAGE - 1)
            / ENTRIES_PER_PAGE);
    }

    static String pageLabel(int requestedPage, int entryCount) {
        int pages = pageCount(entryCount);
        return (page(entryCount, requestedPage) + 1) + "/" + pages;
    }

    static double normalized(TradePointSupplyEntry entry) {
        if (entry == null || entry.unlimited() || !Double.isFinite(entry.supply())
            || !Double.isFinite(entry.maxSupply()) || entry.maxSupply() <= 0.0D) {
            return 0.0D;
        }
        return Math.clamp(entry.supply() / entry.maxSupply(), 0.0D, 1.0D);
    }

    static String entryValue(TradePointSupplyEntry entry) {
        String name = CargoGoodNames.name(entry.cargoGood()).getString();
        return TerminalDisplayText.fitWithSuffix(name, "", ENTRY_SLOTS);
    }

    static String capacityValue(TradePointSupplyEntry entry) {
        if (entry == null) return "";
        if (entry.unlimited()) return "无限供应";
        String current = compactAmount(entry.supply());
        String maximum = compactAmount(entry.maxSupply());
        return TerminalDisplayText.fitWithSuffix(current,
            "/" + maximum, CAPACITY_SLOTS);
    }

    private static String compactAmount(double value) {
        double safe = Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
        if (safe >= 1_000_000.0D) return scaled(safe / 1_000_000.0D) + "M";
        if (safe >= 1_000.0D) return scaled(safe / 1_000.0D) + "K";
        return BigDecimal.valueOf(safe).setScale(0, RoundingMode.HALF_UP)
            .toPlainString();
    }

    private static String scaled(double value) {
        return BigDecimal.valueOf(value).setScale(value >= 10.0D ? 0 : 1,
            RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static final class AnimationState {
        private final ColumnAnimation entries = new ColumnAnimation();
        private final SplitFlapDisplay.AnimationState mode =
            MODE.createAnimationState();
        private final SplitFlapDisplay.AnimationState page =
            PAGE.createAnimationState();
    }

    private static final class ColumnAnimation {
        private final SplitFlapDisplay.AnimationState[] names = {
            ENTRY.createAnimationState(), ENTRY.createAnimationState(),
            ENTRY.createAnimationState(), ENTRY.createAnimationState()
        };
        private final SplitFlapDisplay.AnimationState[] capacities = {
            CAPACITY.createAnimationState(), CAPACITY.createAnimationState(),
            CAPACITY.createAnimationState(), CAPACITY.createAnimationState()
        };
        private final IconMonitor.AnimationState[] icons = {
            ICON.createAnimationState(), ICON.createAnimationState(),
            ICON.createAnimationState(), ICON.createAnimationState()
        };
    }
}
