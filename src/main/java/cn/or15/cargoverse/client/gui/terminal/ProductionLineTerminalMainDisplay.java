package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.CargoAmountView;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.ProductionLineView;
import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.ProductionLineTerminalViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Instrument-composed main display for the production-line terminal. */
public final class ProductionLineTerminalMainDisplay {
    static final int INPUTS_PER_PAGE = 3;
    static final long INPUT_PAGE_SECONDS = 3L;
    static final int TITLE_SLOTS = 28;
    static final int CARGO_SLOTS = 27;

    private static final SplitFlapDisplay TITLE = new SplitFlapDisplay(
        TITLE_SLOTS, SplitFlapDisplay.Alignment.LEFT);
    private static final SplitFlapDisplay CARGO = new SplitFlapDisplay(
        CARGO_SLOTS, SplitFlapDisplay.Alignment.LEFT);
    private static final IconMonitor ICON = new IconMonitor();
    private static final SurfaceRect TITLE_BOUNDS = new SurfaceRect(6, 4, 244, 24);
    private static final double[] INPUT_ROW_Y = {41, 69, 97};
    private static final double OUTPUT_ROW_Y = 134;

    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       ProductionLineTerminalViewState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        AnimationState animation = this.animations.stateFor(state.animationKey());
        if (state.lines().isEmpty()) {
            renderEmpty(context, animation);
            return;
        }

        ProductionLineView line = state.lines().get(state.selectedLine());
        TITLE.renderAnimated(context,
            titleValue(line.displayName(), state.selectedLine(), state.lines().size()),
            TITLE_BOUNDS, WorldUiRenderLayers.CONTENT, animation.title);
        drawSectionLabels(context);

        int inputPage = animation.inputPages.page(
            line.lineKey(), line.inputs().size(), state.seconds());
        int firstInput = inputPage * INPUTS_PER_PAGE;
        for (int row = 0; row < INPUTS_PER_PAGE; row++) {
            int inputIndex = firstInput + row;
            CargoAmountView cargo = inputIndex < line.inputs().size()
                ? line.inputs().get(inputIndex) : null;
            String emptyLabel = line.inputs().isEmpty() && row == 0 ? "无需输入" : "";
            renderCargoRow(context, cargo, emptyLabel, INPUT_ROW_Y[row],
                animation.inputNames[row], animation.inputIcons[row]);
        }
        renderCargoRow(context, line.output(), "", OUTPUT_ROW_Y,
            animation.outputName, animation.outputIcon);
    }

    private static void renderEmpty(WorldUiRenderContext context,
                                    AnimationState animation) {
        TITLE.renderAnimated(context, titleValue("未配置生产线", -1, 0),
            TITLE_BOUNDS, WorldUiRenderLayers.CONTENT, animation.title);
        drawSectionLabels(context);
        for (int row = 0; row < INPUTS_PER_PAGE; row++) {
            renderCargoRow(context, null, "", INPUT_ROW_Y[row],
                animation.inputNames[row], animation.inputIcons[row]);
        }
        renderCargoRow(context, null, "", OUTPUT_ROW_Y,
            animation.outputName, animation.outputIcon);
    }

    private static void drawSectionLabels(WorldUiRenderContext context) {
        context.drawText(Component.literal("INPUT RESOURCES"),
            7, 30, 0.72D, WorldUiRenderLayers.CONTENT, CargoUiPalette.ACCENT);
        context.drawText(Component.literal("OUTPUT RESOURCES"),
            7, 122, 0.72D, WorldUiRenderLayers.CONTENT, CargoUiPalette.ACCENT);
    }

    private static void renderCargoRow(WorldUiRenderContext context,
                                       CargoAmountView cargo,
                                       String emptyLabel,
                                       double y,
                                       SplitFlapDisplay.AnimationState nameAnimation,
                                       IconMonitor.AnimationState iconAnimation) {
        SurfaceRect iconBounds = new SurfaceRect(6, y, 25, 24);
        if (cargo == null) {
            ICON.renderEmpty(context, iconBounds,
                WorldUiRenderLayers.CONTENT, iconAnimation);
        } else {
            ICON.renderAnimated(context, CargoGoodIcon.monitorIcon(cargo.cargoGood()),
                iconBounds, WorldUiRenderLayers.CONTENT, iconAnimation);
        }
        String value = cargo == null ? emptyLabel : cargoValue(cargo);
        CARGO.renderAnimated(context, value,
            new SurfaceRect(34, y + 1, 216, 22),
            WorldUiRenderLayers.CONTENT, nameAnimation);
    }

    static String titleValue(String displayName, int selectedLine, int lineCount) {
        String page = lineCount <= 0 ? "0/0" : (selectedLine + 1) + "/" + lineCount;
        return fitWithSuffix(displayName, " " + page, TITLE_SLOTS);
    }

    static String cargoValue(CargoAmountView cargo) {
        String name = CargoGoodNames.name(cargo.cargoGood()).getString();
        String amount = BigDecimal.valueOf(cargo.amount())
            .stripTrailingZeros().toPlainString();
        return fitWithSuffix(name, " ×" + amount, CARGO_SLOTS);
    }

    static String fitWithSuffix(String label, String suffix, int slots) {
        return TerminalDisplayText.fitWithSuffix(label, suffix, slots);
    }

    static final class InputPageCycle {
        private String lineKey;
        private long startedSecond;

        int page(String requestedLineKey, int inputCount, long seconds) {
            Objects.requireNonNull(requestedLineKey, "lineKey");
            if (!requestedLineKey.equals(this.lineKey) || seconds < this.startedSecond) {
                this.lineKey = requestedLineKey;
                this.startedSecond = seconds;
            }
            int pageCount = Math.max(1,
                (inputCount + INPUTS_PER_PAGE - 1) / INPUTS_PER_PAGE);
            long elapsed = Math.max(0L, seconds - this.startedSecond);
            return (int) Math.floorMod(elapsed / INPUT_PAGE_SECONDS, pageCount);
        }
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState title =
            TITLE.createAnimationState();
        private final SplitFlapDisplay.AnimationState[] inputNames = {
            CARGO.createAnimationState(), CARGO.createAnimationState(),
            CARGO.createAnimationState()
        };
        private final IconMonitor.AnimationState[] inputIcons = {
            ICON.createAnimationState(), ICON.createAnimationState(),
            ICON.createAnimationState()
        };
        private final SplitFlapDisplay.AnimationState outputName =
            CARGO.createAnimationState();
        private final IconMonitor.AnimationState outputIcon =
            ICON.createAnimationState();
        private final InputPageCycle inputPages = new InputPageCycle();
    }
}
