package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.InstrumentTestBlockEntity;
import cn.or15.cargoverse.block.InstrumentTestBlock;
import cn.or15.cargoverse.client.gui.instrument.CompactPercentageBar;
import cn.or15.cargoverse.client.gui.instrument.DeltaIndicator;
import cn.or15.cargoverse.client.gui.instrument.DialMeter;
import cn.or15.cargoverse.client.gui.instrument.ClampedDialMeter;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.HolographicProjection;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.MicroficheReader;
import cn.or15.cargoverse.client.gui.instrument.PercentageMeter;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.test.InstrumentTestViewState;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiToggleComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.test.InstrumentTestWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Displays reusable instruments on an expanded preview surface. */
public final class InstrumentTestRenderer
    implements BlockEntityRenderer<InstrumentTestBlockEntity> {
    private static final SplitFlapDisplay COUNTER = new SplitFlapDisplay(6,
        SplitFlapDisplay.Alignment.RIGHT,
        InstrumentInfo.localized("test_counter"));
    private static final SplitFlapDisplay CODE = new SplitFlapDisplay(
        8, SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("test_code"));
    private static final SplitFlapDisplay CENTERED = new SplitFlapDisplay(
        5, SplitFlapDisplay.Alignment.CENTER,
        InstrumentInfo.localized("test_centered"));
    private static final PercentageMeter PERCENTAGE = new PercentageMeter(
        InstrumentInfo.localized("test_percentage"));
    private static final DeltaIndicator DELTA = new DeltaIndicator(2, 1,
        InstrumentInfo.localized("test_delta"));
    private static final DialMeter DIAL = new DialMeter(
        InstrumentInfo.localized("test_dial"));
    private static final ClampedDialMeter CLAMPED_DIAL = new ClampedDialMeter();
    private static final double[] CLAMPED_DIAL_VALUES = {0, 25, 50, 75, 100, 250, 999, 1200, 250, 100, 50, 0};
    private static final CompactPercentageBar COMPACT_PERCENTAGE =
        new CompactPercentageBar(
            InstrumentInfo.localized("test_compact_percentage"));
    private static final IconMonitor ICON_MONITOR = new IconMonitor(
        InstrumentInfo.localized("test_icon"));
    private static final StatusLight STATUS_LIGHT = new StatusLight(
        InstrumentInfo.localized("test_status"));
    private static final MicroficheReader MICROFICHE_READER =
        new MicroficheReader(InstrumentInfo.localized("test_microfiche"));
    private static final HolographicProjection HOLOGRAPHIC_PROJECTION =
        new HolographicProjection(InstrumentInfo.localized("test_hologram"));
    private static final IconMonitor.Icon TRADE_VALUE_ICON = icon("trade_value", 139, 133);
    private static final IconMonitor.Icon CLOCK_ICON = icon("clock", 134, 151);
    private static final IconMonitor.Icon[] ICON_SAMPLES = {
        TRADE_VALUE_ICON, CLOCK_ICON
    };
    private static final MicroficheReader.Content[] MICROFICHE_SAMPLES = {
        microficheContent("MICROFICHE", "ARCHIVE 01", TRADE_VALUE_ICON),
        microficheContent("BLACK SIGNAL", "SLIDE 02", CLOCK_ICON)
    };
    private static final String[] CODE_SAMPLES = {
        "CV-A128", "SIGNAL", "READY", "CARGO"
    };
    private static final InstrumentStateCache<SplitFlapDisplay.AnimationState>
        COUNTER_ANIMATIONS = animationCache(COUNTER);
    private static final InstrumentStateCache<SplitFlapDisplay.AnimationState>
        CODE_ANIMATIONS = animationCache(CODE);
    private static final InstrumentStateCache<PercentageMeter.AnimationState>
        PERCENTAGE_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> PERCENTAGE.createAnimationState());
    private static final InstrumentStateCache<DeltaIndicator.AnimationState>
        DELTA_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> DELTA.createAnimationState());
    private static final InstrumentStateCache<DialMeter.AnimationState>
        DIAL_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> DIAL.createAnimationState());
    private static final InstrumentStateCache<ClampedDialMeter.AnimationState>
        CLAMPED_DIAL_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> CLAMPED_DIAL.createAnimationState());
    private static final InstrumentStateCache<IconMonitor.AnimationState>
        ICON_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> ICON_MONITOR.createAnimationState());
    private static final InstrumentStateCache<MicroficheReader.AnimationState>
        MICROFICHE_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> MICROFICHE_READER.createAnimationState());

    private final Font font;

    public InstrumentTestRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(InstrumentTestBlockEntity blockEntity, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        long seconds = blockEntity.getLevel() == null ? 0L
            : blockEntity.getLevel().getGameTime() / 20L;
        var target = blockEntity.worldUiTargetSnapshot();
        ClientLevel clientLevel = blockEntity.getLevel() instanceof ClientLevel level
            ? level : null;
        int displayLight = clientLevel == null ? packedLight
            : LevelRenderer.getLightColor(clientLevel,
                blockEntity.getBlockPos().relative(blockEntity.getBlockState()
                    .getValue(InstrumentTestBlock.FACING)));
        int controlLight = clientLevel == null ? packedLight
            : LevelRenderer.getLightColor(clientLevel,
                blockEntity.getBlockPos().above());
        WorldUiWorldRenderer.render(target,
            new InstrumentTestViewState(0L, seconds,
                blockEntity.getBlockPos().asLong()), partialTick,
            poseStack, buffers, this.font,
            Vec3.atLowerCornerOf(blockEntity.getBlockPos()),
            displayLight, packedOverlay);
        if (clientLevel != null) {
            Vec3 renderOrigin = Vec3.atLowerCornerOf(blockEntity.getBlockPos());
            WorldUiSliderComponentRenderer.renderPlaced(
                InstrumentTestWorldUi.SLIDER, blockEntity.sliderValue(),
                target.requireSurface(InstrumentTestWorldUi.SLIDER.sliderId()),
                renderOrigin, blockEntity.getBlockState(), poseStack, buffers,
                this.font, controlLight);
            WorldUiButtonComponentRenderer.renderPlaced(
                InstrumentTestWorldUi.NORMAL_BUTTON,
                target.requireSurface(InstrumentTestWorldUi.NORMAL_BUTTON.buttonId()),
                renderOrigin, clientLevel, InstrumentTestWorldUi.DEFINITION_ID,
                blockEntity.getBlockPos(), blockEntity.getBlockState(),
                poseStack, buffers, controlLight);
            WorldUiButtonComponentRenderer.renderPlaced(
                InstrumentTestWorldUi.PULL_LEVER,
                target.requireSurface(InstrumentTestWorldUi.PULL_LEVER.buttonId()),
                renderOrigin, clientLevel, InstrumentTestWorldUi.DEFINITION_ID,
                blockEntity.getBlockPos(), blockEntity.getBlockState(), poseStack, buffers, controlLight);
            WorldUiToggleComponentRenderer.renderPlaced(
                InstrumentTestWorldUi.TOGGLE_SWITCH, blockEntity.toggleOn(),
                target.requireSurface(
                    InstrumentTestWorldUi.TOGGLE_SWITCH.buttonId()),
                renderOrigin, clientLevel, InstrumentTestWorldUi.DEFINITION_ID,
                blockEntity.getBlockPos(), blockEntity.getBlockState(),
                poseStack, buffers, controlLight);
            for (var preview : InstrumentTestWorldUi.LARGE_BUTTONS) {
                WorldUiLargeButtonComponentRenderer.renderPlaced(
                    preview.instance(),
                    target.requireSurface(preview.instance().buttonId()),
                    renderOrigin, clientLevel,
                    InstrumentTestWorldUi.DEFINITION_ID,
                    blockEntity.getBlockPos(), blockEntity.getBlockState(),
                    poseStack, buffers, this.font, controlLight);
            }
            HOLOGRAPHIC_PROJECTION.render(blockEntity.modelPreview(),
                blockEntity.getBlockState(), poseStack, buffers, controlLight,
                packedOverlay, renderOrigin,
                new Vec3(0.5D, 1.001D, 0.25D),
                new HolographicProjection.Settings(0.04F, 0.10D, 0.0F,
                    blockEntity.getBlockState().getValue(InstrumentTestBlock.FACING)));
        }
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            InstrumentTestWorldUi.DEFINITION_ID,
            InstrumentTestViewState.class,
            InstrumentTestRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     InstrumentTestViewState state) {
        if (!context.surfaceId().equals("main")) return;
        double normalizedPercentage = Math.floorMod(state.seconds(), 101L) / 100.0D;
        PERCENTAGE.renderAnimated(context, normalizedPercentage,
            new SurfaceRect(4, 4, 70, 123), WorldUiRenderLayers.CONTENT,
            PERCENTAGE_ANIMATIONS.stateFor(state.animationKey()));
        long deltaValue = Math.floorMod(state.seconds(), 199L) - 99L;
        DELTA.renderAnimated(context, deltaValue / 99.0D, deltaValue, "%",
            new SurfaceRect(82, 4, 121, 44), WorldUiRenderLayers.CONTENT,
            DELTA_ANIMATIONS.stateFor(state.animationKey()));
        long dialPhase = Math.floorMod(state.seconds(), 24L);
        double dialValue = (dialPhase <= 12L ? dialPhase : 24L - dialPhase) * 25.0D;
        DIAL.renderAnimated(context, dialValue,
            new SurfaceRect(322, 8, 126, 121), WorldUiRenderLayers.CONTENT,
            DIAL_ANIMATIONS.stateFor(state.animationKey()));
        double clampedValue = CLAMPED_DIAL_VALUES[(int) Math.floorMod(state.seconds(), CLAMPED_DIAL_VALUES.length)];
        CLAMPED_DIAL.renderAnimated(context, clampedValue,
            new SurfaceRect(458, 8, 126, 118), WorldUiRenderLayers.CONTENT,
            CLAMPED_DIAL_ANIMATIONS.stateFor(state.animationKey()));
        COMPACT_PERCENTAGE.render(context, normalizedPercentage,
            new SurfaceRect(82, 54, 128, 36), WorldUiRenderLayers.CONTENT);
        IconMonitor.Icon icon = ICON_SAMPLES[(int) Math.floorMod(
            state.seconds() / 3L, ICON_SAMPLES.length)];
        ICON_MONITOR.renderAnimated(context, icon,
            new SurfaceRect(218, 4, 96, 84), WorldUiRenderLayers.CONTENT,
            ICON_ANIMATIONS.stateFor(state.animationKey()));
        String counter = String.format(Locale.ROOT, "%06d",
            Math.floorMod(state.seconds(), 1_000_000L));
        COUNTER.renderAnimated(context, counter,
            new SurfaceRect(82, 96, 112, 41), WorldUiRenderLayers.CONTENT,
            COUNTER_ANIMATIONS.stateFor(state.animationKey()));
        String code = CODE_SAMPLES[(int) Math.floorMod(
            state.seconds() / 3L, CODE_SAMPLES.length)];
        CODE.renderAnimated(context, code,
            new SurfaceRect(4, 143, 140, 41), WorldUiRenderLayers.CONTENT,
            CODE_ANIMATIONS.stateFor(state.animationKey()));
        CENTERED.render(context, "TEST",
            new SurfaceRect(152, 143, 60, 41), WorldUiRenderLayers.CONTENT);
        MicroficheReader.Content microfiche = MICROFICHE_SAMPLES[
            (int) Math.floorMod(state.seconds() / 3L,
                MICROFICHE_SAMPLES.length)];
        MICROFICHE_READER.renderAnimated(context, microfiche,
            new SurfaceRect(218, 143, 96, 41),
            WorldUiRenderLayers.CONTENT,
            MICROFICHE_ANIMATIONS.stateFor(state.animationKey()));
        renderStatusLights(context);
    }

    private static void renderStatusLights(WorldUiRenderContext context) {
        StatusLight.State[] states = StatusLight.State.values();
        String[] labels = {"关闭", "正常", "运行中", "错误"};
        for (int index = 0; index < states.length; index++) {
            STATUS_LIGHT.render(context, Component.literal(labels[index]), states[index],
                new SurfaceRect(218, 96 + index * 11, 96, 9),
                WorldUiRenderLayers.CONTENT);
        }
    }

    private static InstrumentStateCache<SplitFlapDisplay.AnimationState> animationCache(
        SplitFlapDisplay display) {
        return new InstrumentStateCache<>(
            ignored -> display.createAnimationState());
    }

    private static IconMonitor.Icon icon(String name, int width, int height) {
        return new IconMonitor.Icon(ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/elements/" + name + ".png"), width, height);
    }

    private static MicroficheReader.Content microficheContent(
        String title, String subtitle, IconMonitor.Icon icon) {
        return new MicroficheReader.Content(java.util.List.of(
            new MicroficheReader.TextLine(title),
            new MicroficheReader.TextLine(subtitle)),
            java.util.List.of(new MicroficheReader.SimpleIcon(
                icon.texture(), icon.width(), icon.height(),
                new SurfaceRect(64.0D, 3.0D, 10.0D, 10.0D))));
    }

}
