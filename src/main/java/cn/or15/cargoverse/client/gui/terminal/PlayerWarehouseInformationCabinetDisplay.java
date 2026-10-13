package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.PlayerWarehouseTerminalViewState;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.worldui.SurfaceRect;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Four-row sale/purchase display for the player information cabinet. */
public final class PlayerWarehouseInformationCabinetDisplay {
    private static final int NAME_SLOTS = 8;
    private static final int CAPACITY_SLOTS = 12;
    private static final int PRICE_SLOTS = 13;
    private static final SplitFlapDisplay NAME = flap(NAME_SLOTS,
        SplitFlapDisplay.Alignment.LEFT, "inventory_cargo_name");
    private static final SplitFlapDisplay CAPACITY = flap(CAPACITY_SLOTS,
        SplitFlapDisplay.Alignment.RIGHT, "inventory_capacity");
    private static final SplitFlapDisplay PRICE = flap(PRICE_SLOTS,
        SplitFlapDisplay.Alignment.RIGHT, "inventory_unit_price");
    private static final SplitFlapDisplay MODE = flap(8,
        SplitFlapDisplay.Alignment.LEFT, "inventory_mode");
    private static final SplitFlapDisplay PAGE = flap(8,
        SplitFlapDisplay.Alignment.LEFT, "inventory_page");
    private static final DeltaIndicator TREND = new DeltaIndicator(5, 2,
        InstrumentInfo.localized("inventory_market_trend"));
    private static final IconMonitor ICON = new IconMonitor(
        InstrumentInfo.localized("inventory_cargo_icon"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       PlayerWarehouseTerminalViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        AnimationState animation = animations.stateFor(state.animationKey());
        SurfaceRect full = context.canvasBounds();
        if ("mode".equals(context.surfaceId())) {
            MODE.renderAnimated(context, state.bound()
                    ? state.saleMode() ? "销售商品" : "收购商品"
                    : TerminalDisplayText.unbound(),
                full, WorldUiRenderLayers.CONTENT, animation.mode);
            return;
        }
        List<PlayerWarehouseRow> rows = visibleRows(state);
        if ("page".equals(context.surfaceId())) {
            PAGE.renderAnimated(context, state.bound()
                    ? pageLabel(rows.size(), state.page()) : "",
                full, WorldUiRenderLayers.CONTENT, animation.page);
            return;
        }
        SurfaceTarget target = SurfaceTarget.parse(context.surfaceId());
        if (target == null) return;
        int index = PlayerWarehousePaging.clampPage(state.page(), rows.size())
            * PlayerWarehousePaging.ROWS_PER_PAGE + target.row;
        PlayerWarehouseRow row = index < rows.size() ? rows.get(index) : null;
        RowAnimation rowAnimation = animation.rows[target.row];
        switch (target.field) {
            case "name" -> NAME.renderAnimated(context,
                row == null ? emptyName(state, target.row)
                    : CargoGoodNames.name(row.cargoGoodId()).getString(),
                full, WorldUiRenderLayers.CONTENT, rowAnimation.name);
            case "capacity" -> CAPACITY.renderAnimated(context,
                row == null ? "" : available(row, state.saleMode()) + "/"
                    + PlayerTradeListing.MAX_CAPACITY,
                full, WorldUiRenderLayers.CONTENT, rowAnimation.capacity);
            case "price" -> PRICE.renderAnimated(context,
                row == null ? "" : TerminalDisplayText.fitWithSuffix(
                    Integer.toString(price(row, state.saleMode())), "VB/t",
                    PRICE_SLOTS), full, WorldUiRenderLayers.CONTENT,
                rowAnimation.price);
            case "trend" -> renderTrend(context, row, state.saleMode(), full,
                rowAnimation.trend);
            case "icon" -> {
                if (row == null) {
                    ICON.renderEmpty(context, full, WorldUiRenderLayers.CONTENT,
                        rowAnimation.icon);
                } else {
                    ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(
                        row.cargoGoodId()), full, WorldUiRenderLayers.CONTENT,
                        rowAnimation.icon);
                }
            }
            default -> { }
        }
    }

    private static void renderTrend(WorldUiRenderContext context,
        PlayerWarehouseRow row, boolean saleMode, SurfaceRect full,
        DeltaIndicator.AnimationState animation) {
        if (row == null) {
            TREND.renderAnimatedMessage(context, 0.0D, "", full,
                WorldUiRenderLayers.CONTENT, animation);
            return;
        }
        int base = basePrice(row.cargoGoodId());
        int delta = price(row, saleMode) - base;
        double pointer = base <= 0 ? 0.0D
            : DeltaIndicator.normalize(delta / (double) base);
        TREND.renderAnimated(context, pointer, delta, "VB", full,
            WorldUiRenderLayers.CONTENT, animation);
    }

    private static int price(PlayerWarehouseRow row, boolean saleMode) {
        return saleMode ? row.salePrice() : row.purchasePrice();
    }

    private static int available(PlayerWarehouseRow row, boolean saleMode) {
        return saleMode ? row.sellableUnits() : row.purchasableUnits();
    }

    private static int basePrice(String cargoGoodId) {
        ResourceLocation id = ResourceLocation.tryParse(cargoGoodId);
        return id == null ? 0 : CargoDataReloadListener.INSTANCE.get().good(id)
            .map(good -> good.baseValue()).orElse(0);
    }

    private static List<PlayerWarehouseRow> visibleRows(
        PlayerWarehouseTerminalViewState state) {
        return state.rows().stream().filter(row -> state.saleMode()
            ? row.salesEnabled() : row.purchasesEnabled()).toList();
    }

    private static String pageLabel(int rows, int requestedPage) {
        int pages = PlayerWarehousePaging.pageCount(rows);
        return (PlayerWarehousePaging.clampPage(requestedPage, rows) + 1)
            + "/" + pages;
    }

    private static String emptyName(PlayerWarehouseTerminalViewState state,
                                    int row) {
        if (row != 0) return "";
        if (!state.bound()) return TerminalDisplayText.unbound();
        return "暂无货物";
    }

    private static SplitFlapDisplay flap(int slots,
        SplitFlapDisplay.Alignment alignment, String purpose) {
        return new SplitFlapDisplay(slots, alignment,
            InstrumentInfo.localized(purpose));
    }

    private record SurfaceTarget(int row, String field) {
        private static SurfaceTarget parse(String id) {
            if (id == null || !id.startsWith("entry_")) return null;
            int separator = id.indexOf('_', 6);
            if (separator < 0) return null;
            try {
                int row = Integer.parseInt(id.substring(6, separator));
                if (row < 0 || row >= PlayerWarehousePaging.ROWS_PER_PAGE) {
                    return null;
                }
                return new SurfaceTarget(row, id.substring(separator + 1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState mode =
            MODE.createAnimationState();
        private final SplitFlapDisplay.AnimationState page =
            PAGE.createAnimationState();
        private final RowAnimation[] rows = {
            new RowAnimation(), new RowAnimation(), new RowAnimation(),
            new RowAnimation()
        };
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
