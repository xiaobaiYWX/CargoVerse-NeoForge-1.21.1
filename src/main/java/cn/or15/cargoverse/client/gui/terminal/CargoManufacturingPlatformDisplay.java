package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.instrument.*;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.CargoManufacturingPlatformViewState;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Renders each model-named instrument as an independent, reusable canvas. */
public final class CargoManufacturingPlatformDisplay {
    private static final SplitFlapDisplay PAGE = display(8, "recipe_page");
    private static final SplitFlapDisplay NAME = new SplitFlapDisplay(24,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("manufacturing_container_name"));
    private static final SplitFlapDisplay CAPACITY = display(16, "maximum_payload");
    private static final SplitFlapDisplay MASS = display(16, "empty_container_mass");
    private static final SplitFlapDisplay DISPATCH = display(7, "occupied_dispatch_points");
    private static final SplitFlapDisplay CURRENCY = display(16, "manufacturing_price");
    private static final IconMonitor TRANSPORT_REQUIREMENT_ICON = new IconMonitor(
        InstrumentInfo.localized("satisfied_transport_requirements"));
    private static final SplitFlapDisplay CARGO_CLASS = new SplitFlapDisplay(7, SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("cargo_class"));
    private static final MicroficheReader DESCRIPTION = new MicroficheReader(
        InstrumentInfo.localized("container_description"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       CargoManufacturingPlatformViewState state) {
        var animation = animations.stateFor(state.animationKey());
        String id = context.surfaceId();
        var snapshot = state.snapshot();
        boolean populated = state.bound() && snapshot.recipeCount() > 0;
        if (CargoManufacturingPlatformWorldUi.PAGE.equals(id)) {
            PAGE.renderAnimated(context, populated ? (snapshot.recipeIndex()+1)+"/"+snapshot.recipeCount() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.page);
        } else if (CargoManufacturingPlatformWorldUi.NAME.equals(id)) {
            NAME.renderAnimated(context, populated ? snapshot.displayName() : state.bound() ? "" : TerminalDisplayText.unbound(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.name);
        } else if (CargoManufacturingPlatformWorldUi.CLASS.equals(id)) {
            CARGO_CLASS.renderAnimated(context, populated
                    ? mediumName(snapshot.compatibleCargoClasses()) : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.cargoClass);
        } else if (CargoManufacturingPlatformWorldUi.DESCRIPTION.equals(id)) {
            DESCRIPTION.renderAnimated(context, populated ? description(snapshot.description()) : MicroficheReader.Content.empty(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.description);
        } else if (CargoManufacturingPlatformWorldUi.CAPACITY.equals(id)) {
            metric(CAPACITY, context, populated ? capacityValue(snapshot.capacity(), snapshot.compatibleCargoClasses()) : "", animation.capacity);
        } else if (CargoManufacturingPlatformWorldUi.MASS.equals(id)) {
            metric(MASS, context, populated ? compact(snapshot.emptyMass())+"Kpg" : "", animation.mass);
        } else if (CargoManufacturingPlatformWorldUi.DISPATCH.equals(id)) {
            DISPATCH.renderAnimated(context, populated ? Integer.toString(snapshot.dispatchPoints()) : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.dispatch);
        } else if (CargoManufacturingPlatformWorldUi.CURRENCY.equals(id)) {
            CURRENCY.renderAnimated(context, populated ? snapshot.price()+snapshot.currencyName() : "",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT, animation.currency);
        } else {
            renderDesign(context, snapshot, populated, animation);
        }
    }

    private static void renderDesign(WorldUiRenderContext context,
                                            CargoManufacturingPlatformDisplaySnapshot snapshot,
                                            boolean populated, AnimationState animation) {
        String id = context.surfaceId();
        for (int i=0;i<5;i++) if (CargoManufacturingPlatformWorldUi.SPECIAL_DESIGNS.get(i).equals(id)) {
            String label = populated ? cn.or15.cargoverse.cargo.transport.model.TransportLabels.visible(snapshot.protectionLevels(),i,5,
                net.minecraft.client.Minecraft.getInstance().level==null?0:net.minecraft.client.Minecraft.getInstance().level.getGameTime()) : null;
            var icon = label==null ? java.util.Optional.<IconMonitor.Icon>empty()
                : cn.or15.cargoverse.client.gui.TransportLabelIcon.monitorIcon(label);
            if (icon.isPresent()) cn.or15.cargoverse.client.gui.TransportLabelIcon.monitor(label).renderAnimated(
                context, icon.get(), context.canvasBounds(),
                WorldUiRenderLayers.CONTENT, animation.transportRequirements[i]);
            else TRANSPORT_REQUIREMENT_ICON.renderEmpty(context,
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.transportRequirements[i]);
            return;
        }
    }

    private static void metric(SplitFlapDisplay instrument,
                               WorldUiRenderContext context, String value,
                               SplitFlapDisplay.AnimationState animation) {
        instrument.renderAnimated(context, value, context.canvasBounds(),
            WorldUiRenderLayers.CONTENT, animation);
    }

    static String mediumName(java.util.List<String> media) {
        if (media == null || media.isEmpty()) return "";
        return net.minecraft.network.chat.Component.translatable("instrument.cargoverse.blueprint_medium." + media.getFirst()).getString();
    }

    static String capacityValue(int capacity, java.util.List<String> media) {
        return Math.max(0, capacity) + (media.equals(java.util.List.of("solid")) ? "pcs" : "U");
    }

    static MicroficheReader.Content description(String value) {
        if (value == null || value.isBlank()) return MicroficheReader.Content.empty();
        java.util.List<MicroficheReader.TextLine> lines = new java.util.ArrayList<>();
        for (String manualLine : MicroficheReader.manualLines(value)) {
            int[] codePoints = manualLine.codePoints().toArray();
            if (codePoints.length == 0) {
                lines.add(new MicroficheReader.TextLine(""));
            } else {
                for (int start = 0; start < codePoints.length && lines.size() < 8;
                     start += 32) {
                    lines.add(new MicroficheReader.TextLine(new String(codePoints,
                        start, Math.min(32, codePoints.length - start))));
                }
            }
            if (lines.size() >= 8) break;
        }
        return new MicroficheReader.Content(lines, java.util.List.of());
    }

    private static String compact(double value) {
        double safe=Double.isFinite(value)?Math.max(0,value):0;
        return BigDecimal.valueOf(safe).setScale(safe<100?1:0, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
    }
    private static SplitFlapDisplay display(int slots, String purpose) {
        return new SplitFlapDisplay(slots, SplitFlapDisplay.Alignment.RIGHT,
            InstrumentInfo.localized(purpose));
    }

    private static final class AnimationState {
        final SplitFlapDisplay.AnimationState page=PAGE.createAnimationState(), name=NAME.createAnimationState();
        final SplitFlapDisplay.AnimationState cargoClass=CARGO_CLASS.createAnimationState();
        final MicroficheReader.AnimationState description=DESCRIPTION.createAnimationState();
        final SplitFlapDisplay.AnimationState capacity=CAPACITY.createAnimationState(), mass=MASS.createAnimationState();
        final SplitFlapDisplay.AnimationState dispatch=DISPATCH.createAnimationState(), currency=CURRENCY.createAnimationState();
        final IconMonitor.AnimationState[] transportRequirements={
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState(),
            TRANSPORT_REQUIREMENT_ICON.createAnimationState()};
    }
}
