package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.WarehouseInformationCabinetViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationEntry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Instrument-composed priced inventory display for the warehouse cabinet. */
public final class WarehouseInformationCabinetDisplay {
    static final int ENTRIES_PER_PAGE = 4;
    static final int NAME_SLOTS = 8;
    static final int CAPACITY_SLOTS = 12;
    static final int PRICE_SLOTS = 13;
    static final int PAGE_SLOTS = 8;
    static final int MODE_SLOTS = 8;

    private static final SplitFlapDisplay NAME = flap(NAME_SLOTS,
        SplitFlapDisplay.Alignment.LEFT, "inventory_cargo_name");
    private static final SplitFlapDisplay CAPACITY = flap(CAPACITY_SLOTS,
        SplitFlapDisplay.Alignment.RIGHT, "inventory_capacity");
    private static final SplitFlapDisplay PRICE = flap(PRICE_SLOTS,
        SplitFlapDisplay.Alignment.RIGHT, "inventory_unit_price");
    private static final SplitFlapDisplay PAGE = flap(PAGE_SLOTS,
        SplitFlapDisplay.Alignment.CENTER, "inventory_page");
    private static final SplitFlapDisplay MODE = flap(MODE_SLOTS,
        SplitFlapDisplay.Alignment.LEFT, "inventory_mode");
    private static final IconMonitor ICON = new IconMonitor(
        InstrumentInfo.localized("inventory_cargo_icon"));
    private static final DeltaIndicator TREND = new DeltaIndicator(5, 2,
        InstrumentInfo.localized("inventory_market_trend"));

    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       WarehouseInformationCabinetViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        AnimationState animation = this.animations.stateFor(state.animationKey());
        SurfaceRect full = new SurfaceRect(0, 0, context.canvasWidth(),
            context.canvasHeight());
        switch (context.surfaceId()) {
            case "mode" -> MODE.renderAnimated(context,
                state.bound() ? state.selectedModeLabel() : TerminalDisplayText.unbound(),
                full, WorldUiRenderLayers.CONTENT, animation.mode);
            case "page" -> PAGE.renderAnimated(context,
                state.bound() ? pageLabel(state.selectedPage(),
                    state.selectedEntryCount()) : "",
                full, WorldUiRenderLayers.CONTENT, animation.page);
            default -> renderEntrySurface(context, state, animation, full);
        }
    }

    private static void renderEntrySurface(
        WorldUiRenderContext context,
        WarehouseInformationCabinetViewState state,
        AnimationState animation,
        SurfaceRect full
    ) {
        SurfaceTarget target = SurfaceTarget.parse(context.surfaceId());
        if (target == null) return;
        int entryIndex = page(state.selectedEntryCount(), state.selectedPage())
            * ENTRIES_PER_PAGE + target.row();
        WarehouseInformationEntry entry = state.bound()
            && entryIndex < state.entries().size()
            ? state.entries().get(entryIndex) : null;
        RowAnimation row = animation.rows[target.row()];
        switch (target.field()) {
            case "name" -> NAME.renderAnimated(context,
                entry == null
                    ? emptyName(state, target.row())
                    : TerminalDisplayText.fitWithSuffix(
                        ItemCargoNames.name(entry.cargoGood()).getString(), "",
                        NAME_SLOTS),
                full, WorldUiRenderLayers.CONTENT, row.name);
            case "capacity" -> CAPACITY.renderAnimated(context,
                entry == null ? "" : capacityValue(entry, state.inputMode()),
                full, WorldUiRenderLayers.CONTENT, row.capacity);
            case "price" -> PRICE.renderAnimated(context,
                entry == null ? "" : priceValue(entry), full,
                WorldUiRenderLayers.CONTENT, row.price);
            case "trend" -> {
                if (entry == null) {
                    TREND.renderAnimatedMessage(context, 0.0D, "", full,
                        WorldUiRenderLayers.CONTENT, row.trend);
                } else {
                    TREND.renderAnimated(context,
                        trendPointer(entry), entry.priceDelta(),
                        entry.currencyName(), full,
                        WorldUiRenderLayers.CONTENT, row.trend);
                }
            }
            case "icon" -> {
                if (entry == null) {
                    ICON.renderEmpty(context, full, WorldUiRenderLayers.CONTENT,
                        row.icon);
                } else {
                    ICON.renderAnimated(context,
                        ItemCargoIcon.monitorIcon(entry.cargoGood()), full,
                        WorldUiRenderLayers.CONTENT, row.icon);
                }
            }
            default -> { }
        }
    }

    private static String emptyName(WarehouseInformationCabinetViewState state,
                                    int row) {
        if (row != 0) return "";
        if (!state.bound()) return TerminalDisplayText.unbound();
        return state.entries().isEmpty() ? "暂无货物" : "";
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

    static String capacityValue(WarehouseInformationEntry entry,
                                boolean acquisition) {
        if (entry == null) return "";
        if (acquisition) return "长期收购";
        if (entry.unlimited()) return "无限供应";
        return TerminalDisplayText.fitWithSuffix(compactAmount(entry.supply()),
            "/" + compactAmount(entry.maxSupply()), CAPACITY_SLOTS);
    }

    static String priceValue(WarehouseInformationEntry entry) {
        if (entry == null) return "";
        String suffix = entry.currencyName().isBlank()
            ? "/U" : entry.currencyName() + "/U";
        return TerminalDisplayText.fitWithSuffix(
            Integer.toString(entry.unitPrice()), suffix, PRICE_SLOTS);
    }

    static double trendPointer(WarehouseInformationEntry entry) {
        if (entry == null) return 0.0D;
        int basePrice = entry.unitPrice() - entry.priceDelta();
        return basePrice <= 0 ? 0.0D : DeltaIndicator.normalize(
            entry.priceDelta() / (double) basePrice);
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

    private static SplitFlapDisplay flap(int slots,
                                         SplitFlapDisplay.Alignment alignment,
                                         String purpose) {
        return new SplitFlapDisplay(slots, alignment,
            InstrumentInfo.localized(purpose));
    }

    private record SurfaceTarget(int row, String field) {
        private static SurfaceTarget parse(String id) {
            if (id == null || !id.startsWith("entry_") || id.length() < 9) {
                return null;
            }
            int separator = id.indexOf('_', 6);
            if (separator < 0) return null;
            try {
                int row = Integer.parseInt(id.substring(6, separator));
                if (row < 0 || row >= ENTRIES_PER_PAGE) return null;
                return new SurfaceTarget(row, id.substring(separator + 1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }

    private static final class AnimationState {
        private final RowAnimation[] rows = {
            new RowAnimation(), new RowAnimation(),
            new RowAnimation(), new RowAnimation()
        };
        private final SplitFlapDisplay.AnimationState mode =
            MODE.createAnimationState();
        private final SplitFlapDisplay.AnimationState page =
            PAGE.createAnimationState();
    }

    private static final class RowAnimation {
        private final SplitFlapDisplay.AnimationState name =
            NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState capacity =
            CAPACITY.createAnimationState();
        private final SplitFlapDisplay.AnimationState price =
            PRICE.createAnimationState();
        private final DeltaIndicator.AnimationState trend =
            TREND.createAnimationState();
        private final IconMonitor.AnimationState icon =
            ICON.createAnimationState();
    }
}
