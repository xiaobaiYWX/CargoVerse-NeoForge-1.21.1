package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.PercentageMeter;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.CargoUnloaderViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;

import java.util.Objects;

/** Instruments fitted to the model's named cargo-unloader recesses. */
public final class CargoUnloaderDisplay {
    private static final IconMonitor ICON = new IconMonitor();
    private static final SplitFlapDisplay GOOD_NAME = flap(23,
        SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay TOTAL_PRICE = flap(16,
        SplitFlapDisplay.Alignment.RIGHT);
    private static final DeltaIndicator PRICE_DELTA = new DeltaIndicator(4, 1);
    private static final SplitFlapDisplay CONTAINER_NAME = flap(28,
        SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay CARGO_NAME = flap(15,
        SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay CAPACITY = flap(15,
        SplitFlapDisplay.Alignment.RIGHT);
    private static final PercentageMeter INTEGRITY = new PercentageMeter();
    private final InstrumentStateCache<Animation> animations =
        new InstrumentStateCache<>(ignored -> new Animation());

    public void render(WorldUiRenderContext context, CargoUnloaderViewState state) {
        Objects.requireNonNull(context, "context");
        Animation animation = this.animations.stateFor(state.animationKey());
        SurfaceRect full = new SurfaceRect(0, 0, context.canvasWidth(),
            context.canvasHeight());
        switch (context.surfaceId()) {
            case "cargo_icon" -> {
                if (state.snapshot().sellable()) {
                    ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(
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
                state.snapshot().containerName(), full,
                WorldUiRenderLayers.CONTENT, animation.containerName);
            case "cargo_name" -> CARGO_NAME.renderAnimated(context,
                cargoName(state.snapshot()), full, WorldUiRenderLayers.CONTENT,
                animation.cargoName);
            case "capacity" -> CAPACITY.renderAnimated(context,
                state.snapshot().hasContainer()
                    ? TerminalDisplayText.fitWithSuffix(Integer.toString(
                        state.snapshot().currentUnits()),
                        "/" + state.snapshot().maximumUnits(), 15) : "",
                full, WorldUiRenderLayers.CONTENT, animation.capacity);
            case "integrity" -> INTEGRITY.renderAnimated(context,
                state.snapshot().integrityRatio(), full,
                WorldUiRenderLayers.CONTENT, animation.integrity);
            default -> { }
        }
    }

    private static String cargoName(CargoUnloaderDisplaySnapshot snapshot) {
        if (!snapshot.hasCargo()) return "";
        return snapshot.cargoName().isBlank()
            ? CargoGoodNames.name(snapshot.cargoGood()).getString()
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
                                         SplitFlapDisplay.Alignment alignment) {
        return new SplitFlapDisplay(slots, alignment);
    }

    private static final class Animation {
        private final IconMonitor.AnimationState icon = ICON.createAnimationState();
        private final SplitFlapDisplay.AnimationState goodName = GOOD_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState totalPrice = TOTAL_PRICE.createAnimationState();
        private final DeltaIndicator.AnimationState priceDelta = PRICE_DELTA.createAnimationState();
        private final SplitFlapDisplay.AnimationState containerName = CONTAINER_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState cargoName = CARGO_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState capacity = CAPACITY.createAnimationState();
        private final PercentageMeter.AnimationState integrity = INTEGRITY.createAnimationState();
    }
}
