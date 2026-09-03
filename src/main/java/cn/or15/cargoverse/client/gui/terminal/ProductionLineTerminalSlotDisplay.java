package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.ProductionLineView;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.ProductionLineTerminalViewState;
import cn.or15.cargoverse.trade.production.TradePointProductionLayout;
import cn.or15.cargoverse.worldui.SurfaceRect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Five priority-ordered split-flap rows used to configure active production lines. */
public final class ProductionLineTerminalSlotDisplay {
    static final int NAME_SLOTS = 7;
    static final int ROW_COUNT = TradePointProductionLayout.SLOT_COUNT;
    static final int ROW_HEIGHT = 24;

    private static final SplitFlapDisplay NAME = new SplitFlapDisplay(
        NAME_SLOTS, SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("production_slot"));
    private static final StatusLight SELECTED_LIGHT = new StatusLight(
        InstrumentInfo.localized("production_slot_status"));
    private static final double ROW_X = 3.0D;
    private static final double ROW_WIDTH = 65.0D;
    private static final double FLAP_Y_OFFSET = 1.0D;
    private static final double FLAP_HEIGHT = 21.0D;
    private static final double LIGHT_X = 69.0D;
    private static final double LIGHT_Y_OFFSET = 7.0D;

    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       ProductionLineTerminalViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        List<String> names = slotNames(state.lines(), state.lineSlots());
        AnimationState animation = this.animations.stateFor(state.animationKey());
        for (int slot = 0; slot < ROW_COUNT; slot++) {
            renderRow(context, names.get(slot), slot,
                state.bound() && slot == state.selectedSlot(),
                animation.names[slot]);
        }
    }

    private static void renderRow(WorldUiRenderContext context, String name,
                                  int slot, boolean selected,
                                  SplitFlapDisplay.AnimationState animation) {
        double y = slot * ROW_HEIGHT;
        NAME.renderAnimated(context, fitName(name),
            new SurfaceRect(ROW_X, y + FLAP_Y_OFFSET, ROW_WIDTH, FLAP_HEIGHT),
            WorldUiRenderLayers.CONTENT, animation);
        SELECTED_LIGHT.render(context,
            indicatorState(name, selected),
            new SurfaceRect(LIGHT_X, y + LIGHT_Y_OFFSET,
                StatusLight.LIGHT_WIDTH, StatusLight.LIGHT_HEIGHT),
            WorldUiRenderLayers.FOREGROUND);
        context.fillColor(new SurfaceRect(2, y + ROW_HEIGHT - 1, 76, 1),
            WorldUiRenderLayers.FOREGROUND,
            selected ? CargoUiPalette.ACCENT : CargoUiPalette.DIVIDER);
    }

    static StatusLight.State indicatorState(String name, boolean selected) {
        if (selected) return StatusLight.State.GREEN;
        return name == null || name.isBlank()
            ? StatusLight.State.OFF
            : StatusLight.State.YELLOW;
    }

    static List<String> slotNames(List<ProductionLineView> lines,
                                  List<String> lineSlots) {
        Objects.requireNonNull(lines, "lines");
        Objects.requireNonNull(lineSlots, "lineSlots");
        Map<String, String> indexed = new HashMap<>();
        lines.forEach(line -> indexed.put(line.lineKey(), line.displayName()));
        List<String> result = new ArrayList<>(ROW_COUNT);
        for (int slot = 0; slot < ROW_COUNT; slot++) {
            String key = slot < lineSlots.size() ? lineSlots.get(slot) : "";
            result.add(indexed.getOrDefault(key, ""));
        }
        return List.copyOf(result);
    }

    static String fitName(String name) {
        String value = name == null ? "" : name.trim();
        int length = value.codePointCount(0, value.length());
        if (length <= NAME_SLOTS) return value;
        int end = value.offsetByCodePoints(0, NAME_SLOTS - 1);
        return value.substring(0, end) + "…";
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState[] names = createStates();

        private static SplitFlapDisplay.AnimationState[] createStates() {
            SplitFlapDisplay.AnimationState[] states =
                new SplitFlapDisplay.AnimationState[ROW_COUNT];
            java.util.Arrays.setAll(states,
                ignored -> NAME.createAnimationState());
            return states;
        }
    }
}
