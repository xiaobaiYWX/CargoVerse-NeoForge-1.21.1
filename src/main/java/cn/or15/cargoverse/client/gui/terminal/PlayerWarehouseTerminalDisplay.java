package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.ItemCargoIcon;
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
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;

/** Native inventory and free-transfer information; no prices, integrity or implicit sales settings. */
public final class PlayerWarehouseTerminalDisplay {
    private static final Map<String, SplitFlapDisplay> FLAPS = Map.of(
        "container_name", flap(38, "container_name"),
        "cargo_name", flap(17, "selected_cargo"),
        "page", flap(5, "inventory_page"),
        "container_quantity", flap(19, "container_capacity"),
        "change", flap(11, "loading_amount"),
        "inventory", flap(19, "trade_point_stock"),
        "transfer_status", flap(10, "warehouse_transfer_status"),
        "transfer_amount", flap(10, "loading_amount"));
    private static final PercentageMeter FILL = new PercentageMeter(InstrumentInfo.localized("container_fill"));
    private static final IconMonitor ICON = new IconMonitor(InstrumentInfo.localized("selected_cargo_icon"));
    private static final StatusLight MODE = new StatusLight(InstrumentInfo.localized("inventory_mode"));
    private final InstrumentStateCache<Animations> animations = new InstrumentStateCache<>(ignored -> new Animations());

    public void render(WorldUiRenderContext context, PlayerWarehouseManagementViewState view) {
        var data = view.snapshot();
        var animation = animations.stateFor(view.animationKey());
        String id = context.surfaceId();
        boolean selected = view.bound() && !data.cargoGoodId().isBlank();
        boolean solid = view.warehouseType() == cn.or15.cargoverse.playertrade.PlayerWarehouseType.SOLID;
        boolean supported=solid || view.warehouseType()==cn.or15.cargoverse.playertrade.PlayerWarehouseType.LIQUID;
        var kind=cn.or15.cargoverse.cargo.content.CargoKind.require(view.warehouseType().id());
        String unit=kind.unit();
        var measure=new cn.or15.cargoverse.cargo.content.CargoMeasure(kind.unit(),data.operationStep());
        int requested=measure.transferableAmount(data.requestedUnits(),data.unloading()?data.containerUnits():data.warehouseUnits(),
            data.unloading()?Math.max(0,data.warehouseCapacity()-data.warehouseUnits()):Math.max(0,data.containerCapacity()-data.containerUnits()));
        String text = switch (id) {
            case "container_name" -> !view.bound() ? TerminalDisplayText.unbound()
                : !supported ? Component.translatable(view.warehouseType().translationKey()).getString()
                : data.reason().equals("area_incomplete") ? Component.translatable("message.cargoverse.player_trade_point.reason.area_incomplete").getString()
                : data.containerPresent() ? data.containerName() : TerminalDisplayText.noContainer();
            case "cargo_name" -> selected ? data.cargoName() : "";
            case "page" -> selected ? (data.selectionIndex() + 1) + "/" + data.selectionCount() : "";
            case "container_quantity" -> selected && data.containerPresent() ? data.containerUnits() + "/" + data.containerCapacity() + unit : "";
            case "change" -> selected && supported ? (data.unloading() ? "-" : "+") + requested + unit : "";
            case "inventory" -> selected ? data.warehouseUnits() + "/" + data.warehouseCapacity() + unit : "";
            case "transfer_status" -> view.bound() && !supported ? "---" : selected ? data.transferAllowed() ? "READY" : "BLOCKED" : "";
            case "transfer_amount" -> selected && supported ? data.requestedUnits() + (solid?"stack":"x1000mB") : "";
            default -> null;
        };
        if (text != null) {
            var flap = FLAPS.get(id);
            flap.renderAnimated(context, text, context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.flaps.computeIfAbsent(id, ignored -> flap.createAnimationState()));
        } else if (id.equals(PlayerWarehouseTerminalWorldUi.LOAD_RATIO)) {
            if (!selected || !data.containerPresent() || data.containerCapacity() <= 0)
                FILL.renderEmpty(context, context.canvasBounds(), WorldUiRenderLayers.CONTENT);
            else FILL.renderAnimated(context, data.containerUnits() / (double) data.containerCapacity(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.fill);
        } else if (id.equals(PlayerWarehouseTerminalWorldUi.CARGO_ICON)) {
            if (!selected) ICON.renderEmpty(context, context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.icon);
            else ICON.renderAnimated(context, solid ? ItemCargoIcon.monitorIcon(data.cargoGoodId())
                : cn.or15.cargoverse.client.gui.FluidWarehouseIcon.monitorIcon(data.cargoGoodId()), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.icon);
        } else if (id.equals("load_status") || id.equals("unload_status")) {
            boolean active = view.bound() && supported && (id.equals("unload_status") == data.unloading());
            MODE.render(context, Component.translatable("instrument.cargoverse.player_warehouse.mode."
                + (id.equals("unload_status") ? "unload" : "load")), active ? StatusLight.State.GREEN : StatusLight.State.OFF,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT);
        }
    }
    private static SplitFlapDisplay flap(int count, String info) {
        return new SplitFlapDisplay(count, SplitFlapDisplay.Alignment.LEFT, InstrumentInfo.localized(info));
    }
    private static final class Animations {
        final Map<String, SplitFlapDisplay.AnimationState> flaps = new HashMap<>();
        final PercentageMeter.AnimationState fill = FILL.createAnimationState();
        final IconMonitor.AnimationState icon = ICON.createAnimationState();
    }
}
