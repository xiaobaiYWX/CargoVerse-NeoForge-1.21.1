package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.PercentageMeter;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.PlayerWarehouseManagementViewState;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTransferSnapshot;
import net.minecraft.network.chat.Component;

/** Instruments for the owner warehouse loading/unloading console. */
public final class PlayerWarehouseTerminalDisplay {
    private static final SplitFlapDisplay CONTAINER_NAME = flap(38,
        SplitFlapDisplay.Alignment.LEFT, "container_name");
    private static final SplitFlapDisplay CARGO_NAME = flap(17,
        SplitFlapDisplay.Alignment.LEFT, "selected_cargo");
    private static final SplitFlapDisplay PAGE = flap(5,
        SplitFlapDisplay.Alignment.LEFT, "inventory_page");
    private static final SplitFlapDisplay CONTAINER_QUANTITY = flap(13,
        SplitFlapDisplay.Alignment.RIGHT, "container_capacity");
    private static final SplitFlapDisplay INVENTORY = flap(19,
        SplitFlapDisplay.Alignment.RIGHT, "trade_point_stock");
    private static final SplitFlapDisplay SALE_RESERVE = flap(10,
        SplitFlapDisplay.Alignment.RIGHT, "sale_reserve");
    private static final SplitFlapDisplay PURCHASE_TARGET = flap(10,
        SplitFlapDisplay.Alignment.RIGHT, "purchase_target");
    private static final PercentageMeter INTEGRITY = new PercentageMeter(
        InstrumentInfo.localized("cargo_integrity"));
    private static final DeltaIndicator CHANGE = new DeltaIndicator(5, 0,
        InstrumentInfo.localized("loading_amount"));
    private static final IconMonitor ICON = new IconMonitor(
        InstrumentInfo.localized("selected_cargo_icon"));
    private static final StatusLight MODE = new StatusLight(
        InstrumentInfo.localized("inventory_mode"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       PlayerWarehouseManagementViewState state) {
        String surface = context.surfaceId();
        PlayerWarehouseTransferSnapshot snapshot = state.snapshot();
        AnimationState animation = animations.stateFor(state.animationKey());
        if (PlayerWarehouseTerminalWorldUi.CONTAINER_NAME.equals(surface)) {
            CONTAINER_NAME.renderAnimated(context, state.bound()
                    ? snapshot.containerPresent() ? snapshot.containerName()
                        : TerminalDisplayText.noContainer()
                    : TerminalDisplayText.unbound(), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.containerName);
            return;
        }
        boolean noUnloadCargo = snapshot.unloading()
            && snapshot.cargoGoodId().isBlank();
        if (PlayerWarehouseTerminalWorldUi.CARGO_NAME.equals(surface)) {
            CARGO_NAME.renderAnimated(context, noUnloadCargo ? ""
                    : cargoName(snapshot), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.cargoName);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.CARGO_INTEGRITY.equals(surface)) {
            double integrity = snapshot.unloading()
                ? snapshot.containerIntegrity()
                : snapshot.warehouseIntegrity();
            if (!state.bound() || snapshot.cargoGoodId().isBlank()) {
                INTEGRITY.renderEmpty(context, context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT);
            } else {
                INTEGRITY.renderAnimated(context, integrity,
                    context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                    animation.integrity);
            }
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.CARGO_ICON.equals(surface)) {
            if (!state.bound() || snapshot.cargoGoodId().isBlank()) {
                ICON.renderEmpty(context, context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT, animation.icon);
            } else {
                ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(
                    snapshot.cargoGoodId()), context.canvasBounds(),
                    WorldUiRenderLayers.CONTENT, animation.icon);
            }
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.PAGE.equals(surface)) {
            PAGE.renderAnimated(context, noUnloadCargo ? "" : page(snapshot),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.page);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.CONTAINER_QUANTITY.equals(surface)) {
            CONTAINER_QUANTITY.renderAnimated(context,
                noUnloadCargo ? "" : snapshot.containerPresent()
                    ? snapshot.containerUnits() + "/"
                        + snapshot.containerCapacity() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.containerQuantity);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.CHANGE.equals(surface)) {
            if (noUnloadCargo) {
                CHANGE.renderAnimatedMessage(context, 0.0D, "",
                    context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                    animation.change);
                return;
            }
            long signed = snapshot.unloading() ? snapshot.requestedUnits()
                : -snapshot.requestedUnits();
            CHANGE.renderAnimated(context, DeltaIndicator.normalize(
                    signed / 100.0D), signed, "", context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.change);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.INVENTORY.equals(surface)) {
            INVENTORY.renderAnimated(context, noUnloadCargo ? ""
                    : snapshot.warehouseUnits() + "/"
                        + snapshot.warehouseCapacity(), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.inventory);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.TRANSFER_STATUS.equals(surface)) {
            SALE_RESERVE.renderAnimated(context,
                noUnloadCargo ? ""
                    : Integer.toString(snapshot.saleReserveUnits()),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.saleReserve);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.TRANSFER_AMOUNT.equals(surface)) {
            PURCHASE_TARGET.renderAnimated(context,
                noUnloadCargo ? ""
                    : Integer.toString(snapshot.purchaseTargetUnits()),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.purchaseTarget);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.LOAD_STATUS.equals(surface)) {
            MODE.render(context, Component.translatable(
                    "instrument.cargoverse.player_warehouse.mode.load"),
                !snapshot.unloading() ? StatusLight.State.GREEN
                    : StatusLight.State.OFF, context.canvasBounds(),
                WorldUiRenderLayers.CONTENT);
            return;
        }
        if (PlayerWarehouseTerminalWorldUi.UNLOAD_STATUS.equals(surface)) {
            MODE.render(context, Component.translatable(
                    "instrument.cargoverse.player_warehouse.mode.unload"),
                snapshot.unloading() ? StatusLight.State.GREEN
                    : StatusLight.State.OFF, context.canvasBounds(),
                WorldUiRenderLayers.CONTENT);
        }
    }

    private static SplitFlapDisplay flap(int slots,
        SplitFlapDisplay.Alignment alignment, String info) {
        return new SplitFlapDisplay(slots, alignment,
            InstrumentInfo.localized(info));
    }

    private static String page(PlayerWarehouseTransferSnapshot snapshot) {
        int count = Math.max(1, snapshot.selectionCount());
        int index = Math.min(snapshot.selectionIndex(), count - 1) + 1;
        return index + "/" + count;
    }

    private static String cargoName(PlayerWarehouseTransferSnapshot snapshot) {
        return snapshot.cargoGoodId().isBlank() ? ""
            : CargoGoodNames.name(snapshot.cargoGoodId()).getString();
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState containerName =
            CONTAINER_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState cargoName =
            CARGO_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState page =
            PAGE.createAnimationState();
        private final SplitFlapDisplay.AnimationState containerQuantity =
            CONTAINER_QUANTITY.createAnimationState();
        private final SplitFlapDisplay.AnimationState inventory =
            INVENTORY.createAnimationState();
        private final SplitFlapDisplay.AnimationState saleReserve =
            SALE_RESERVE.createAnimationState();
        private final SplitFlapDisplay.AnimationState purchaseTarget =
            PURCHASE_TARGET.createAnimationState();
        private final PercentageMeter.AnimationState integrity =
            INTEGRITY.createAnimationState();
        private final DeltaIndicator.AnimationState change =
            CHANGE.createAnimationState();
        private final IconMonitor.AnimationState icon =
            ICON.createAnimationState();
    }
}
