package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.PlayerWarehouseTerminalViewState;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Instrument renderer for the four-row player warehouse catalog. */
public final class PlayerWarehouseTerminalDisplay {
    private static final SplitFlapDisplay HEADER = new SplitFlapDisplay(14,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("inventory_mode"));
    private static final SplitFlapDisplay PAGE = new SplitFlapDisplay(8,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("inventory_page"));
    private static final SplitFlapDisplay NAME = new SplitFlapDisplay(19,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("inventory_cargo_name"));
    private static final SplitFlapDisplay INVENTORY = new SplitFlapDisplay(13,
        SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("inventory_capacity"));
    private static final StatusLight STATUS = new StatusLight(
        InstrumentInfo.localized("inventory_mode"));
    private static final IconMonitor ICON = new IconMonitor(
        InstrumentInfo.localized("inventory_cargo_icon"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       PlayerWarehouseTerminalViewState state) {
        String surface = context.surfaceId();
        AnimationState animation = this.animations.stateFor(
            state.animationKey());
        if (PlayerWarehouseTerminalWorldUi.HEADER.equals(surface)) {
            HEADER.renderAnimated(context, modeLabel(state),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.header);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.PAGE.equals(surface)) {
            PAGE.renderAnimated(context,
                pageLabel(visibleRows(state).size(), state.page()),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.page);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.ACQUISITION_STATUS.equals(surface)) {
            STATUS.render(context, Component.literal("BUY"),
                !state.saleMode() ? StatusLight.State.GREEN
                    : StatusLight.State.OFF,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.SALE_STATUS.equals(surface)) {
            STATUS.render(context, Component.literal("SALE"),
                state.saleMode() ? StatusLight.State.GREEN
                    : StatusLight.State.OFF,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT);
            return;
        }
        for (int displayRow = 0;
             displayRow < PlayerWarehousePaging.ROWS_PER_PAGE;
             displayRow++) {
            PlayerWarehouseRow row = row(state, displayRow);
            if (PlayerWarehouseTerminalWorldUi.icon(displayRow).equals(surface)) {
                if (row == null) {
                    ICON.renderEmpty(context, context.canvasBounds(),
                        WorldUiRenderLayers.CONTENT,
                        animation.icons[displayRow]);
                } else {
                    ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(
                        row.cargoGoodId()), context.canvasBounds(),
                        WorldUiRenderLayers.CONTENT,
                        animation.icons[displayRow]);
                }
                return;
            }
            if (PlayerWarehouseTerminalWorldUi.name(displayRow).equals(surface)) {
                String value = row == null ? "" : CargoGoodNames.name(
                    row.cargoGoodId()).getString();
                NAME.renderAnimated(context, value, context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT,
                    animation.names[displayRow]);
                return;
            }
            if (PlayerWarehouseTerminalWorldUi.inventory(displayRow)
                .equals(surface)) {
                INVENTORY.renderAnimated(context,
                    row == null ? "" : row.units() + "/" + row.capacity(),
                    context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                    animation.inventories[displayRow]);
                return;
            }
        }
    }

    private static PlayerWarehouseRow row(
        PlayerWarehouseTerminalViewState state, int displayRow) {
        List<PlayerWarehouseRow> rows = visibleRows(state);
        int index = Math.max(0, state.page())
            * PlayerWarehousePaging.ROWS_PER_PAGE + displayRow;
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    private static String pageLabel(int rows, int requested) {
        int rowsPerPage = PlayerWarehousePaging.ROWS_PER_PAGE;
        int pages = Math.max(1, (Math.max(0, rows) + rowsPerPage - 1)
            / rowsPerPage);
        return (Math.min(Math.max(0, requested), pages - 1) + 1) + "/" + pages;
    }

    private static String modeLabel(PlayerWarehouseTerminalViewState state) {
        if (!state.bound()) return "UNBOUND";
        return state.saleMode() ? "SALE" : "BUY";
    }

    private static List<PlayerWarehouseRow> visibleRows(
        PlayerWarehouseTerminalViewState state) {
        return state.rows().stream().filter(row -> state.saleMode()
            ? row.salesEnabled() : row.purchasesEnabled()).toList();
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState header =
            HEADER.createAnimationState();
        private final SplitFlapDisplay.AnimationState page =
            PAGE.createAnimationState();
        private final SplitFlapDisplay.AnimationState[] names =
            newFlapStates(NAME);
        private final SplitFlapDisplay.AnimationState[] inventories =
            newFlapStates(INVENTORY);
        private final IconMonitor.AnimationState[] icons = {
            ICON.createAnimationState(), ICON.createAnimationState(),
            ICON.createAnimationState(), ICON.createAnimationState()
        };

        private static SplitFlapDisplay.AnimationState[] newFlapStates(
            SplitFlapDisplay display) {
            SplitFlapDisplay.AnimationState[] states =
                new SplitFlapDisplay.AnimationState[
                    PlayerWarehousePaging.ROWS_PER_PAGE];
            java.util.Arrays.setAll(states,
                ignored -> display.createAnimationState());
            return states;
        }
    }
}
