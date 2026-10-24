package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.PercentageMeter;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.CargoUnloaderViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;

import java.util.Objects;
import net.minecraft.network.chat.Component;

/** Instruments fitted to the model's named cargo-unloader recesses. */
public final class CargoUnloaderDisplay {
    private static final IconMonitor ICON = new IconMonitor(
        InstrumentInfo.localized("cargo_icon"));
    private static final SplitFlapDisplay GOOD_NAME = flap(23,
        SplitFlapDisplay.Alignment.LEFT, "sale_cargo_name");
    private static final SplitFlapDisplay TOTAL_PRICE = flap(16,
        SplitFlapDisplay.Alignment.RIGHT, "sale_total_price");
    private static final DeltaIndicator PRICE_DELTA = new DeltaIndicator(4, 1,
        InstrumentInfo.localized("sale_price_change"));
    private static final SplitFlapDisplay CONTAINER_NAME = flap(28,
        SplitFlapDisplay.Alignment.LEFT, "container_name");
    private static final SplitFlapDisplay CARGO_NAME = flap(15,
        SplitFlapDisplay.Alignment.LEFT, "container_cargo_name");
    private static final SplitFlapDisplay CAPACITY = flap(15,
        SplitFlapDisplay.Alignment.RIGHT, "container_capacity");
    private static final PercentageMeter INTEGRITY = new PercentageMeter(
        InstrumentInfo.localized("cargo_fill"));
    private static final PercentageMeter WAREHOUSE_INTEGRITY =
        new PercentageMeter(InstrumentInfo.localized(
            "warehouse_cargo_fill"));
    private final PercentageMeter fillMeter;
    private final InstrumentStateCache<Animation> animations;

    public CargoUnloaderDisplay() {
        this(false);
    }

    public CargoUnloaderDisplay(boolean warehouseFillRatio) {
        this.fillMeter = warehouseFillRatio
            ? WAREHOUSE_INTEGRITY : INTEGRITY;
        this.animations = new InstrumentStateCache<>(
            ignored -> new Animation(this.fillMeter));
    }

    public void render(WorldUiRenderContext context, CargoUnloaderViewState state) {
        Objects.requireNonNull(context, "context");
        Animation animation = this.animations.stateFor(state.animationKey());
        SurfaceRect full = new SurfaceRect(0, 0, context.canvasWidth(),
            context.canvasHeight());
        if (!state.bound()) {
            renderUnbound(context, animation, full);
            return;
        }
        switch (context.surfaceId()) {
            case "cargo_icon" -> {
                if (state.snapshot().sellable()) {
                    ICON.renderAnimated(context, ItemCargoIcon.monitorIcon(
                        state.snapshot().cargoGood()), full,
                        WorldUiRenderLayers.CONTENT, animation.icon);
                } else {
                    ICON.renderEmpty(context, full, WorldUiRenderLayers.CONTENT,
                        animation.icon);
                }
            }
            case "good_name" -> GOOD_NAME.renderAnimated(context,
                acquisitionName(state.snapshot()), full,
                WorldUiRenderLayers.CONTENT,
                animation.goodName);
            case "total_price" -> TOTAL_PRICE.renderAnimated(context,
                acquisitionPrice(state.snapshot()), full,
                WorldUiRenderLayers.CONTENT, animation.totalPrice);
            case "price_delta" -> {
                if (state.snapshot().sellable()) {
                    long percent = Math.round((state.snapshot().priceModifier()
                        - 1.0D) * 100.0D);
                    PRICE_DELTA.renderAnimated(context, DeltaIndicator.normalize(
                        state.snapshot().priceModifier() - 1.0D), percent, "%",
                        full, WorldUiRenderLayers.CONTENT, animation.priceDelta);
                } else {
                    PRICE_DELTA.renderAnimatedMessage(context, 0.0D, "", full,
                        WorldUiRenderLayers.CONTENT, animation.priceDelta);
                }
            }
            case "container_name" -> CONTAINER_NAME.renderAnimated(context,
                !state.areaReady() ? Component.translatable("message.cargoverse.player_trade_point.reason.area_incomplete").getString() : state.snapshot().hasContainer()
                    ? state.snapshot().containerName()
                        : TerminalDisplayText.noContainer(), full,
                WorldUiRenderLayers.CONTENT, animation.containerName);
            case "cargo_name" -> CARGO_NAME.renderAnimated(context,
                cargoName(state.snapshot()), full, WorldUiRenderLayers.CONTENT,
                animation.cargoName);
            case "capacity" -> CAPACITY.renderAnimated(context,
                state.snapshot().hasContainer()
                    ? TerminalDisplayText.fitWithSuffix(Integer.toString(
                        state.snapshot().currentUnits()),
                        "/" + state.snapshot().maximumUnits() + state.snapshot().kind().unit(), 15) : "",
                full, WorldUiRenderLayers.CONTENT, animation.capacity);
            case "integrity" -> {
                if (state.snapshot().hasCargo()) {
                    this.fillMeter.renderAnimated(context,
                        state.snapshot().fillRatio(), full,
                        WorldUiRenderLayers.CONTENT, animation.integrity);
                } else {
                    this.fillMeter.renderEmpty(context, full,
                        WorldUiRenderLayers.CONTENT);
                }
            }
            default -> { }
        }
    }

    private void renderUnbound(WorldUiRenderContext context,
                               Animation animation,
                               SurfaceRect full) {
        switch (context.surfaceId()) {
            case "cargo_icon" -> ICON.renderEmpty(context, full,
                WorldUiRenderLayers.CONTENT, animation.icon);
            case "good_name" -> GOOD_NAME.renderAnimated(context,
                TerminalDisplayText.unbound(), full,
                WorldUiRenderLayers.CONTENT, animation.goodName);
            case "total_price" -> TOTAL_PRICE.renderAnimated(context, "", full,
                WorldUiRenderLayers.CONTENT, animation.totalPrice);
            case "price_delta" -> PRICE_DELTA.renderAnimatedMessage(context,
                0.0D, "", full, WorldUiRenderLayers.CONTENT,
                animation.priceDelta);
            case "container_name" -> CONTAINER_NAME.renderAnimated(context,
                "", full, WorldUiRenderLayers.CONTENT,
                animation.containerName);
            case "cargo_name" -> CARGO_NAME.renderAnimated(context, "", full,
                WorldUiRenderLayers.CONTENT, animation.cargoName);
            case "capacity" -> CAPACITY.renderAnimated(context, "", full,
                WorldUiRenderLayers.CONTENT, animation.capacity);
            case "integrity" -> this.fillMeter.renderAnimated(context,
                0.0D, full,
                WorldUiRenderLayers.CONTENT, animation.integrity);
            default -> { }
        }
    }

    private static String cargoName(CargoUnloaderDisplaySnapshot snapshot) {
        if (!snapshot.hasCargo()) return "";
        return snapshot.cargoName().isBlank()
            ? ItemCargoNames.name(snapshot.cargoGood()).getString()
            : snapshot.cargoName();
    }

    static String acquisitionName(CargoUnloaderDisplaySnapshot snapshot) {
        if (snapshot == null || !snapshot.hasContainer()) return "";
        if (!snapshot.sellable()) {
            return net.minecraft.network.chat.Component.translatable(
                "display.cargoverse.cargo_unloader.cannot_sell").getString();
        }
        return cargoName(snapshot);
    }
    static String acquisitionPrice(CargoUnloaderDisplaySnapshot snapshot) {
        if (snapshot == null || !snapshot.sellable()) return "";
        return TerminalDisplayText.fitWithSuffix(Integer.toString(
            snapshot.totalPrice()), snapshot.currencyName(), 16);
    }
    private static SplitFlapDisplay flap(int slots,
                                         SplitFlapDisplay.Alignment alignment,
                                         String purpose) {
        return new SplitFlapDisplay(slots, alignment,
            InstrumentInfo.localized(purpose));
    }

    private static final class Animation {
        private final IconMonitor.AnimationState icon = ICON.createAnimationState();
        private final SplitFlapDisplay.AnimationState goodName = GOOD_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState totalPrice = TOTAL_PRICE.createAnimationState();
        private final DeltaIndicator.AnimationState priceDelta = PRICE_DELTA.createAnimationState();
        private final SplitFlapDisplay.AnimationState containerName = CONTAINER_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState cargoName = CARGO_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState capacity = CAPACITY.createAnimationState();
        private final PercentageMeter.AnimationState integrity;

        private Animation(PercentageMeter fillMeter) {
            this.integrity = fillMeter.createAnimationState();
        }
    }
}
