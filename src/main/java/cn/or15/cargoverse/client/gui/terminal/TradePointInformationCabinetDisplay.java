package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.ClientTerminalClock;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.TradePointInformationCabinetViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Objects;

/** Composes the information cabinet exclusively from reusable surface instruments. */
public final class TradePointInformationCabinetDisplay {
    static final int PROSPERITY_LEVEL_COUNT = 6;
    static final int COUNTDOWN_SLOTS = 5;
    static final int TRADE_VALUE_SLOTS = 6;

    private static final SplitFlapDisplay COUNTDOWN = new SplitFlapDisplay(
        COUNTDOWN_SLOTS, SplitFlapDisplay.Alignment.CENTER,
        InstrumentInfo.localized("trade_day_countdown"));
    private static final DeltaIndicator ACTIVITY_CHANGE = new DeltaIndicator(2, 0,
        InstrumentInfo.localized("trade_activity"));
    private static final SplitFlapDisplay TRADE_VALUE = new SplitFlapDisplay(
        TRADE_VALUE_SLOTS, SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("daily_trade_value"));
    private static final IconMonitor PROSPERITY_MONITOR = new IconMonitor(
        InstrumentInfo.localized("prosperity_level"));
    private static final StatusLight PROSPERITY_LIGHT = new StatusLight(
        InstrumentInfo.localized("prosperity_status"));
    private static final ResourceLocation CLOCK = element("clock");
    private static final ResourceLocation ACTIVITY = element("activity");
    private static final ResourceLocation TRADE_VALUE_ICON = element("trade_value");
    private static final Component COUNTDOWN_LABEL = label("countdown");
    private static final Component ACTIVITY_LABEL = label("activity");
    private static final Component TRADE_VALUE_LABEL = label("trade_value");
    private static final SurfaceRect CLOCK_BOUNDS = new SurfaceRect(10, 8, 20, 23);
    private static final SurfaceRect COUNTDOWN_BOUNDS = new SurfaceRect(10, 34, 108, 43);
    private static final SurfaceRect ACTIVITY_ICON_BOUNDS = new SurfaceRect(10, 84, 25, 16);
    private static final SurfaceRect ACTIVITY_BOUNDS = new SurfaceRect(9, 102, 110, 45);
    private static final SurfaceRect TRADE_ICON_BOUNDS = new SurfaceRect(10, 154, 21, 20);
    private static final SurfaceRect TRADE_VALUE_BOUNDS = new SurfaceRect(10, 174, 108, 40);
    private static final int[] PROSPERITY_SOURCE_WIDTH = {17, 26, 37, 35, 35, 64};
    private static final int[] PROSPERITY_SOURCE_HEIGHT = {21, 33, 30, 30, 43, 44};
    private static final IconMonitor.Icon[] PROSPERITY_ICONS = createProsperityIcons();

    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       TradePointInformationCabinetViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        AnimationState animation = this.animations.stateFor(state.animationKey());
        if (!state.bound()) {
            renderUnbound(context, animation);
            return;
        }
        switch (context.surfaceId()) {
            case "countdown" -> renderSummary(context, state, animation);
            case "prosperity" -> renderTradePointName(context, state.displayName());
            case "metrics" -> renderProsperityGrid(
                context, state.prosperityLevel(), animation);
            default -> {
            }
        }
    }

    private static void renderUnbound(WorldUiRenderContext context,
                                      AnimationState animation) {
        switch (context.surfaceId()) {
            case "countdown" -> {
                COUNTDOWN.renderAnimated(context, "", COUNTDOWN_BOUNDS,
                    WorldUiRenderLayers.CONTENT, animation.countdown);
                ACTIVITY_CHANGE.renderAnimatedMessage(context, 0.0D, "",
                    ACTIVITY_BOUNDS, WorldUiRenderLayers.CONTENT,
                    animation.activity);
                TRADE_VALUE.renderAnimated(context, "", TRADE_VALUE_BOUNDS,
                    WorldUiRenderLayers.CONTENT, animation.tradeValue);
            }
            case "prosperity" -> renderTradePointName(context,
                TerminalDisplayText.unbound());
            case "metrics" -> renderUnboundProsperityGrid(context, animation);
            default -> { }
        }
    }

    private static void renderUnboundProsperityGrid(
        WorldUiRenderContext context, AnimationState animation) {
        double cellWidth = context.canvasWidth() / 3.0D;
        double cellHeight = context.canvasHeight() / 2.0D;
        for (int level = 0; level < PROSPERITY_LEVEL_COUNT; level++) {
            int column = level % 3;
            int row = level / 3;
            double x = column * cellWidth;
            double y = row * cellHeight;
            PROSPERITY_MONITOR.renderEmpty(context,
                new SurfaceRect(x + 4, y + 7, 48, 42),
                WorldUiRenderLayers.CONTENT,
                animation.prosperityIcons[level]);
            PROSPERITY_LIGHT.render(context, StatusLight.State.OFF,
                new SurfaceRect(x + 62, y + 23,
                    StatusLight.LIGHT_WIDTH, StatusLight.LIGHT_HEIGHT),
                WorldUiRenderLayers.FOREGROUND);
        }
    }

    private static void renderSummary(WorldUiRenderContext context,
                                      TradePointInformationCabinetViewState state,
                                      AnimationState animation) {
        context.drawTexture(CLOCK, CLOCK_BOUNDS, WorldUiRenderLayers.CONTENT);
        context.drawText(COUNTDOWN_LABEL, 35, 12, 0.78D,
            WorldUiRenderLayers.FOREGROUND);
        COUNTDOWN.renderAnimated(context,
            ClientTerminalClock.formatTicks(state.remainingTicks()),
            COUNTDOWN_BOUNDS, WorldUiRenderLayers.CONTENT, animation.countdown);

        context.drawTexture(ACTIVITY, ACTIVITY_ICON_BOUNDS, WorldUiRenderLayers.CONTENT);
        context.drawText(ACTIVITY_LABEL, 40, 87, 0.82D,
            WorldUiRenderLayers.FOREGROUND);
        long activityDeltaPercent = Math.clamp(
            Math.round(state.activityDelta() * 100.0D), -99L, 99L);
        ACTIVITY_CHANGE.renderAnimated(context,
            state.activity() * 2.0D - 1.0D, activityDeltaPercent, "",
            ACTIVITY_BOUNDS, WorldUiRenderLayers.CONTENT, animation.activity);

        context.drawTexture(TRADE_VALUE_ICON, TRADE_ICON_BOUNDS,
            WorldUiRenderLayers.CONTENT);
        context.drawText(TRADE_VALUE_LABEL, 36, 159, 0.82D,
            WorldUiRenderLayers.FOREGROUND);
        TRADE_VALUE.renderAnimated(context, tradeValueText(state.currentDayTradeValue()),
            TRADE_VALUE_BOUNDS, WorldUiRenderLayers.CONTENT, animation.tradeValue);
    }

    private static void renderTradePointName(WorldUiRenderContext context,
                                             String displayName) {
        Component name = Component.literal(displayName == null || displayName.isBlank()
            ? "—" : displayName);
        double scale = fitScale(context, name,
            context.canvasWidth() - 24.0D, 3.4D);
        double y = (context.canvasHeight() - context.textHeight(scale)) * 0.5D;
        context.drawCenteredText(name, context.canvasWidth() * 0.5D, y,
            scale, WorldUiRenderLayers.FOREGROUND, CargoUiPalette.ACCENT);
    }

    private static void renderProsperityGrid(WorldUiRenderContext context,
                                             int currentLevel,
                                             AnimationState animation) {
        double cellWidth = context.canvasWidth() / 3.0D;
        double cellHeight = context.canvasHeight() / 2.0D;
        for (int level = 0; level < PROSPERITY_LEVEL_COUNT; level++) {
            int column = level % 3;
            int row = level / 3;
            double x = column * cellWidth;
            double y = row * cellHeight;
            SurfaceRect monitorBounds = new SurfaceRect(x + 4, y + 7, 48, 42);
            if (prosperityIconVisible(level, currentLevel)) {
                PROSPERITY_MONITOR.renderAnimated(context, PROSPERITY_ICONS[level],
                    monitorBounds, WorldUiRenderLayers.CONTENT,
                    animation.prosperityIcons[level]);
            } else {
                PROSPERITY_MONITOR.renderEmpty(context, monitorBounds,
                    WorldUiRenderLayers.CONTENT, animation.prosperityIcons[level]);
            }
            PROSPERITY_LIGHT.render(context, prosperityLightState(level, currentLevel),
                new SurfaceRect(x + 62, y + 23,
                    StatusLight.LIGHT_WIDTH, StatusLight.LIGHT_HEIGHT),
                WorldUiRenderLayers.FOREGROUND);
        }
    }

    static boolean prosperityIconVisible(int level, int currentLevel) {
        return level >= 0 && level < PROSPERITY_LEVEL_COUNT
            && level <= Math.clamp(currentLevel, 0, PROSPERITY_LEVEL_COUNT - 1);
    }

    static StatusLight.State prosperityLightState(int level, int currentLevel) {
        return level == Math.clamp(currentLevel, 0, PROSPERITY_LEVEL_COUNT - 1)
            ? StatusLight.State.GREEN : StatusLight.State.OFF;
    }

    static String tradeValueText(double tradeValue) {
        long rounded = Double.isFinite(tradeValue)
            ? Math.max(0L, Math.round(tradeValue)) : 0L;
        if (rounded > 99_999L) return "99999+";
        return String.format(Locale.ROOT, "%,d", rounded);
    }

    private static double fitScale(WorldUiRenderContext context, Component text,
                                   double availableWidth, double preferredScale) {
        double baseWidth = Math.max(1.0D, context.textWidth(text, 1.0D));
        return Math.min(preferredScale, availableWidth / baseWidth);
    }

    private static Component label(String key) {
        return Component.translatable(
            "screen.cargoverse.trade_point.dashboard." + key);
    }

    private static IconMonitor.Icon[] createProsperityIcons() {
        IconMonitor.Icon[] icons = new IconMonitor.Icon[PROSPERITY_LEVEL_COUNT];
        java.util.Arrays.setAll(icons, level -> new IconMonitor.Icon(prosperity(level),
            PROSPERITY_SOURCE_WIDTH[level], PROSPERITY_SOURCE_HEIGHT[level]));
        return icons;
    }

    private static ResourceLocation element(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/elements/" + name + ".png");
    }

    private static ResourceLocation prosperity(int level) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/prosperity/level_" + level + ".png");
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState countdown =
            COUNTDOWN.createAnimationState();
        private final DeltaIndicator.AnimationState activity =
            ACTIVITY_CHANGE.createAnimationState();
        private final SplitFlapDisplay.AnimationState tradeValue =
            TRADE_VALUE.createAnimationState();
        private final IconMonitor.AnimationState[] prosperityIcons = createIconStates();

        private static IconMonitor.AnimationState[] createIconStates() {
            IconMonitor.AnimationState[] states =
                new IconMonitor.AnimationState[PROSPERITY_LEVEL_COUNT];
            java.util.Arrays.setAll(states,
                ignored -> PROSPERITY_MONITOR.createAnimationState());
            return states;
        }
    }
}
