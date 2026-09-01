package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoAffixIcon;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.PercentageMeter;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.ContainerLoaderViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;

/** Instrument-only renderer fitted to the two authored container-loader panels. */
public final class ContainerLoaderDisplay {
    static final int CONTAINER_NAME_SLOTS = 28;
    static final int LOADED_CARGO_NAME_SLOTS = 9;
    static final int CAPACITY_SLOTS = 9;
    static final int MASS_SLOTS = 18;
    static final int CARGO_NAME_SLOTS = 16;
    static final int METRIC_SLOTS = 12;
    static final int TOP_SHORT_VALUE_X = 32;
    static final int TOP_SHORT_VALUE_WIDTH = 160;
    static final int TOP_LONG_VALUE_X = 0;
    static final int TOP_LONG_VALUE_WIDTH = 192;
    static final int LOADED_CARGO_NAME_WIDTH = 88;
    static final int CAPACITY_X = 96;
    static final int CAPACITY_WIDTH = 96;
    static final int TOP_DELTA_X = 200;
    static final int TOP_DELTA_WIDTH = 88;

    private static final SplitFlapDisplay CONTAINER_NAME = new SplitFlapDisplay(
        CONTAINER_NAME_SLOTS, SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay LOADED_CARGO_NAME =
        new SplitFlapDisplay(LOADED_CARGO_NAME_SLOTS,
            SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay CAPACITY = new SplitFlapDisplay(
        CAPACITY_SLOTS, SplitFlapDisplay.Alignment.RIGHT);
    private static final SplitFlapDisplay MASS = new SplitFlapDisplay(
        MASS_SLOTS, SplitFlapDisplay.Alignment.RIGHT);
    private static final SplitFlapDisplay CARGO_NAME = new SplitFlapDisplay(
        CARGO_NAME_SLOTS, SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay METRIC = new SplitFlapDisplay(
        METRIC_SLOTS, SplitFlapDisplay.Alignment.RIGHT);
    private static final PercentageMeter DURABILITY = new PercentageMeter();
    // Seven character slots fit the shortened 11 MCpx delta-meter recess.
    private static final DeltaIndicator UNIT_DELTA = new DeltaIndicator(6, 0);
    private static final DeltaIndicator MASS_DELTA = new DeltaIndicator(3, 3);
    private static final IconMonitor ICON = new IconMonitor();
    private static final double[] AFFIX_X = {0.0D, 40.0D, 80.0D, 120.0D, 160.0D};

    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context, ContainerLoaderViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        AnimationState animation = this.animations.stateFor(state.animationKey());
        if ("top".equals(context.surfaceId())) {
            renderTop(context, state.snapshot(), animation);
        } else if ("console".equals(context.surfaceId())) {
            renderConsole(context, state.snapshot(), animation);
        }
    }

    private static void renderTop(WorldUiRenderContext context,
                                  ContainerLoaderDisplaySnapshot snapshot,
                                  AnimationState animation) {
        CONTAINER_NAME.renderAnimated(context, snapshot.containerName(),
            new SurfaceRect(32, 0, 256, 24), WorldUiRenderLayers.CONTENT,
            animation.containerName);
        MASS.renderAnimated(context, massValue(snapshot.containerMass()),
            new SurfaceRect(TOP_SHORT_VALUE_X, 32, TOP_SHORT_VALUE_WIDTH, 24),
            WorldUiRenderLayers.CONTENT,
            animation.containerMass);
        LOADED_CARGO_NAME.renderAnimated(context, loadedCargoName(snapshot),
            new SurfaceRect(TOP_LONG_VALUE_X, 64,
                LOADED_CARGO_NAME_WIDTH, 24),
            WorldUiRenderLayers.CONTENT,
            animation.loadedCargoName);
        CAPACITY.renderAnimated(context, capacityValue(snapshot),
            new SurfaceRect(CAPACITY_X, 64, CAPACITY_WIDTH, 24),
            WorldUiRenderLayers.CONTENT,
            animation.capacity);
        DURABILITY.renderAnimated(context, snapshot.durabilityRatio(),
            new SurfaceRect(296, 0, 56, 88), WorldUiRenderLayers.CONTENT,
            animation.durability);
        int requestedUnits = snapshot.requestedUnits();
        MASS_DELTA.renderAnimated(context,
            requestedUnits / 100.0D,
            Math.round(snapshot.requestedMass()), "Kpg",
            new SurfaceRect(TOP_DELTA_X, 32, TOP_DELTA_WIDTH, 24),
            WorldUiRenderLayers.CONTENT, animation.massDelta);
        if (snapshot.capacityExceeded()) {
            UNIT_DELTA.renderAnimatedMessage(context, 1.0D, "ERRO",
                new SurfaceRect(TOP_DELTA_X, 64, TOP_DELTA_WIDTH, 24),
                WorldUiRenderLayers.CONTENT, animation.unitDelta);
        } else {
            UNIT_DELTA.renderAnimated(context,
                requestedUnits / 100.0D, requestedUnits, "",
                new SurfaceRect(TOP_DELTA_X, 64, TOP_DELTA_WIDTH, 24),
                WorldUiRenderLayers.CONTENT, animation.unitDelta);
        }
    }

    private static void renderConsole(WorldUiRenderContext context,
                                      ContainerLoaderDisplaySnapshot snapshot,
                                      AnimationState animation) {
        SurfaceRect cargoIcon = new SurfaceRect(0, 0, 32, 32);
        if (snapshot.hasCargo()) {
            ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(snapshot.cargoGood()),
                cargoIcon, WorldUiRenderLayers.CONTENT, animation.cargoIcon);
        } else {
            ICON.renderEmpty(context, cargoIcon, WorldUiRenderLayers.CONTENT,
                animation.cargoIcon);
        }
        CARGO_NAME.renderAnimated(context, cargoName(snapshot),
            new SurfaceRect(40, 0, 152, 24), WorldUiRenderLayers.CONTENT,
            animation.cargoName);

        List<String> affixes = CargoAffixHelper.parseAffixIds(
            snapshot.affixIdsRaw());
        for (int index = 0; index < AFFIX_X.length; index++) {
            SurfaceRect bounds = new SurfaceRect(AFFIX_X[index], 40, 32, 32);
            var icon = index < affixes.size()
                ? CargoAffixIcon.monitorIcon(affixes.get(index)) : java.util.Optional
                    .<IconMonitor.Icon>empty();
            if (icon.isPresent()) {
                ICON.renderAnimated(context, icon.get(), bounds,
                    WorldUiRenderLayers.CONTENT, animation.affixes[index]);
            } else {
                ICON.renderEmpty(context, bounds, WorldUiRenderLayers.CONTENT,
                    animation.affixes[index]);
            }
        }

        METRIC.renderAnimated(context, stockValue(snapshot.tradePointStock(),
                snapshot.tradePointMaximumStock()),
            new SurfaceRect(200, 0, 120, 24), WorldUiRenderLayers.CONTENT,
            animation.stock);
        METRIC.renderAnimated(context, unitMassValue(snapshot.cargoUnitMass()),
            new SurfaceRect(200, 32, 120, 24), WorldUiRenderLayers.CONTENT,
            animation.cargoMass);
        METRIC.renderAnimated(context, priceValue(snapshot.cargoTotalPrice(),
                snapshot.currencyName()),
            new SurfaceRect(200, 64, 120, 24), WorldUiRenderLayers.CONTENT,
            animation.price);
    }

    static String capacityValue(ContainerLoaderDisplaySnapshot snapshot) {
        if (snapshot == null || !snapshot.hasContainer()) return "";
        return TerminalDisplayText.fitWithSuffix(
            Integer.toString(snapshot.currentUnits()),
            "/" + snapshot.maximumUnits(), CAPACITY_SLOTS);
    }

    static String loadedCargoName(ContainerLoaderDisplaySnapshot snapshot) {
        if (snapshot == null || !snapshot.hasContainer()) return "";
        if (!snapshot.hasLoadedCargo()) {
            return Component.translatable(
                "display.cargoverse.container_loader.empty_container")
                .getString();
        }
        return TerminalDisplayText.fitWithSuffix(
            CargoGoodNames.name(snapshot.loadedCargoGood()).getString(), "",
            LOADED_CARGO_NAME_SLOTS);
    }

    static String cargoName(ContainerLoaderDisplaySnapshot snapshot) {
        if (snapshot == null || !snapshot.hasContainer()) return "";
        if (!snapshot.hasCargo()) {
            return TerminalDisplayText.fitWithSuffix(Component.translatable(
                "display.cargoverse.container_loader.no_compatible_cargo")
                .getString(), "", CARGO_NAME_SLOTS);
        }
        String name = snapshot.cargoName().isBlank()
            ? CargoGoodNames.name(snapshot.cargoGood()).getString()
            : snapshot.cargoName();
        return TerminalDisplayText.fitWithSuffix(name, "", CARGO_NAME_SLOTS);
    }

    static String massValue(double value) {
        return TerminalDisplayText.fitWithSuffix(compact(value), "Kpg", MASS_SLOTS);
    }

    static String stockValue(double current, double maximum) {
        return TerminalDisplayText.fitWithSuffix(compact(current),
            "/" + compact(maximum), METRIC_SLOTS);
    }

    static String unitMassValue(double value) {
        double safe = Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
        if (safe >= 1_000.0D) {
            return TerminalDisplayText.fitWithSuffix(compact(safe / 1_000.0D),
                "t", METRIC_SLOTS);
        }
        return TerminalDisplayText.fitWithSuffix(compact(safe), "Kpg",
            METRIC_SLOTS);
    }

    static String priceValue(int value, String currencyName) {
        return TerminalDisplayText.fitWithSuffix(Integer.toString(Math.max(0, value)),
            currencyName, METRIC_SLOTS);
    }

    private static String compact(double value) {
        double safe = Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
        if (safe >= 1_000_000.0D) return scaled(safe / 1_000_000.0D) + "M";
        if (safe >= 1_000.0D) return scaled(safe / 1_000.0D) + "K";
        return BigDecimal.valueOf(safe).setScale(safe < 100.0D ? 1 : 0,
            RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static String scaled(double value) {
        return BigDecimal.valueOf(value).setScale(value >= 10.0D ? 0 : 1,
            RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState containerName =
            CONTAINER_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState capacity =
            CAPACITY.createAnimationState();
        private final SplitFlapDisplay.AnimationState loadedCargoName =
            LOADED_CARGO_NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState containerMass =
            MASS.createAnimationState();
        private final PercentageMeter.AnimationState durability =
            DURABILITY.createAnimationState();
        private final DeltaIndicator.AnimationState unitDelta =
            UNIT_DELTA.createAnimationState();
        private final DeltaIndicator.AnimationState massDelta =
            MASS_DELTA.createAnimationState();
        private final IconMonitor.AnimationState cargoIcon =
            ICON.createAnimationState();
        private final SplitFlapDisplay.AnimationState cargoName =
            CARGO_NAME.createAnimationState();
        private final IconMonitor.AnimationState[] affixes = {
            ICON.createAnimationState(), ICON.createAnimationState(),
            ICON.createAnimationState(), ICON.createAnimationState(),
            ICON.createAnimationState()
        };
        private final SplitFlapDisplay.AnimationState stock =
            METRIC.createAnimationState();
        private final SplitFlapDisplay.AnimationState cargoMass =
            METRIC.createAnimationState();
        private final SplitFlapDisplay.AnimationState price =
            METRIC.createAnimationState();
    }
}
