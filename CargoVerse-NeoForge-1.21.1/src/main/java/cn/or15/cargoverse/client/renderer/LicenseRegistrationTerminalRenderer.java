package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.LicenseRegistrationTerminalPlaceholderBlock;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.MicroficheReader;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.LicenseRegistrationTerminalViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the terminal body, terminal name and microfiche menu. */
public final class LicenseRegistrationTerminalRenderer
    implements BlockEntityRenderer<LicenseRegistrationTerminalBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("license_registration_terminal_placeholder");
    private static final PartialModel CREATIVE_BODY =
        ModPartialModels.block("creative_shipping_registrar");
    private static final SplitFlapDisplay SPLIT_FLAP = new SplitFlapDisplay(
        20, SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("split_flap"));
    private static final MicroficheReader MICROFICHE = new MicroficheReader(
        InstrumentInfo.localized("microfiche_reader"));
    private static final InstrumentStateCache<SplitFlapDisplay.AnimationState>
        SPLIT_FLAP_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> SPLIT_FLAP.createAnimationState());
    private static final InstrumentStateCache<
        MicroficheReader.PageAnimationState<MicrofichePage>>
        MICROFICHE_ANIMATIONS = new InstrumentStateCache<>(
            ignored -> MICROFICHE.createPageAnimationState());
    private final Font font;

    public LicenseRegistrationTerminalRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override public void render(LicenseRegistrationTerminalBlockEntity terminal,
                                 float partialTick, PoseStack poseStack,
                                 MultiBufferSource buffers, int packedLight,
                                 int packedOverlay) {
        BlockState state = terminal.getBlockState();
        if (!(state.getBlock() instanceof LicenseRegistrationTerminalPlaceholderBlock)
            || state.getValue(LicenseRegistrationTerminalPlaceholderBlock.PART)
                != LicenseRegistrationTerminalPlaceholderBlock.Part.CONTROLLER) return;
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(LicenseRegistrationTerminalPlaceholderBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(terminal.creativeOnly() ? CREATIVE_BODY : BODY, state).light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        var target = terminal.worldUiTargetSnapshot();
        Vec3 renderOrigin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        if (terminal.getLevel() instanceof ClientLevel clientLevel) {
            WorldUiButtonComponentRenderer.renderPlaced(
                LicenseRegistrationTerminalWorldUi.PREVIOUS,
                target.requireSurface(
                    LicenseRegistrationTerminalWorldUi.PREVIOUS.buttonId()),
                renderOrigin, clientLevel,
                LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            WorldUiButtonComponentRenderer.renderPlaced(
                LicenseRegistrationTerminalWorldUi.NEXT,
                target.requireSurface(
                    LicenseRegistrationTerminalWorldUi.NEXT.buttonId()),
                renderOrigin, clientLevel,
                LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            target.surface(LicenseRegistrationTerminalWorldUi.RETURN.buttonId())
                .ifPresent(surface -> WorldUiLargeButtonComponentRenderer.renderPlaced(
                    LicenseRegistrationTerminalWorldUi.RETURN, surface, renderOrigin, clientLevel,
                    LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
                    terminal.getBlockPos(), state, poseStack, buffers, font, packedLight));
            WorldUiLargeButtonComponentRenderer.renderPlaced(
                LicenseRegistrationTerminalWorldUi.CONFIRM,
                target.requireSurface(
                    LicenseRegistrationTerminalWorldUi.CONFIRM.buttonId()),
                renderOrigin, clientLevel,
                LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, font,
                packedLight);
        }
        WorldUiWorldRenderer.render(target,
            new LicenseRegistrationTerminalViewState(terminal.uiRevision(),
                terminal.terminalDisplayName(),
                terminal.tradePointBound(),
                terminal.creativeOnly(),
                terminal.selectedTopLevelFunction(),
                terminal.insideSelectedFunction(),
                terminal.functionPage(),
                terminal.registrationAlreadyRegistered(),
                terminal.registrationComplete(),
                terminal.registrationLicenseType(),
                terminal.registrationIssuingAuthority(),
                terminal.cancellationComplete(),
                terminal.getBlockPos().asLong()), partialTick,
            poseStack, buffers, font, renderOrigin,
            packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
            LicenseRegistrationTerminalViewState.class,
            LicenseRegistrationTerminalRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     LicenseRegistrationTerminalViewState state) {
        if (context.surfaceId().equals(LicenseRegistrationTerminalWorldUi.SPLIT_FLAP)) {
            String title = state.creativeOnly()
                ? Component.translatable("display.cargoverse.creative_shipping_registrar").getString()
                : state.displayName();
            SPLIT_FLAP.renderAnimated(context, title,
                new SurfaceRect(0, 0, 176, 24), 0.0002D,
                SPLIT_FLAP_ANIMATIONS.stateFor(state.animationKey()));
        } else if (context.surfaceId().equals(LicenseRegistrationTerminalWorldUi.MICROFICHE)) {
            SurfaceRect bounds = new SurfaceRect(0, 0, 176, 88);
            MICROFICHE.renderAnimatedPage(context, microfichePage(state),
                bounds, 0.0002D,
                MICROFICHE_ANIMATIONS.stateFor(state.animationKey()),
                LicenseRegistrationTerminalRenderer::renderMicroficheContent);
        }
    }

    private static MicrofichePage microfichePage(
        LicenseRegistrationTerminalViewState state) {
        if (state.creativeOnly()) {
            String text = state.displayName().isBlank()
                ? Component.translatable("message.cargoverse.registration.unavailable").getString()
                : state.displayName();
            return new MicrofichePage(PageKind.CREATIVE, text, 0);
        }
        if (!state.tradePointBound()) {
            return translatedPage(PageKind.TOP_LEVEL,
                "display.cargoverse.license_registration.unbound", 0);
        }
        if (state.insideFunction() && state.selectedFunction()
            == LicenseRegistrationTerminalBlockEntity.REGISTER_FUNCTION) {
            if (state.registrationComplete()) {
                return new MicrofichePage(PageKind.SUCCESS,
                    Component.translatable(
                        "display.cargoverse.license_registration.registered")
                        .getString(), state.functionPage());
            }
            String branch = state.registrationAlreadyRegistered()
                ? "duplicate" : "agreement";
            Component content = state.registrationAlreadyRegistered()
                && state.functionPage() == 0
                ? Component.translatable(
                    "display.cargoverse.license_registration.register.duplicate.page_1",
                    state.registrationLicenseType(),
                    state.registrationIssuingAuthority())
                : Component.translatable(
                    "display.cargoverse.license_registration.register."
                        + branch + ".page_" + (state.functionPage() + 1));
            return new MicrofichePage(PageKind.REGISTRATION,
                content.getString(), state.functionPage());
        }
        if (state.insideFunction() && state.selectedFunction()
            == LicenseRegistrationTerminalBlockEntity.UNREGISTER_FUNCTION) {
            if (state.cancellationComplete()) {
                return new MicrofichePage(PageKind.SUCCESS,
                    Component.translatable(
                        "display.cargoverse.license_registration.cancelled")
                        .getString(), state.functionPage());
            }
            return new MicrofichePage(PageKind.CANCELLATION,
                Component.translatable(
                    "display.cargoverse.license_registration.cancel.page_"
                        + (state.functionPage() + 1)).getString(),
                state.functionPage());
        }
        String key = switch (state.selectedFunction()) {
            case 1 -> "display.cargoverse.license_registration.unregister";
            default -> "display.cargoverse.license_registration.register";
        };
        return new MicrofichePage(PageKind.TOP_LEVEL,
            Component.translatable(key).getString(), state.functionPage());
    }

    private static MicrofichePage translatedPage(PageKind kind, String key,
                                                  int pageIndex) {
        return new MicrofichePage(kind,
            Component.translatable(key).getString(), pageIndex);
    }

    private static void renderMicroficheContent(
        WorldUiRenderContext context, MicrofichePage page, SurfaceRect viewport,
        double offsetY, double outward) {
        switch (page.kind()) {
            case CANCELLATION -> MicroficheReader.drawDocumentPage(context, viewport, page.text(),
                page.pageIndex() == 0 ? 0.78F : 0.70F, 0.53F, offsetY, outward);
            case REGISTRATION -> MicroficheReader.drawDocumentPage(context, viewport, page.text(),
                page.pageIndex() == 0 ? 0.72F : 0.66F, 0.48F, offsetY, outward);
            case CREATIVE -> MicroficheReader.drawTextPage(context, viewport, page.text(),
                1.4F, true, true, offsetY, outward);
            case SUCCESS -> MicroficheReader.drawTextPage(context, viewport, page.text(),
                0.62F, true, true, offsetY, outward);
            case TOP_LEVEL -> MicroficheReader.drawTextPage(context, viewport, page.text(),
                1.8F, true, false, offsetY, outward);
        }
    }

    @Override public AABB getRenderBoundingBox(LicenseRegistrationTerminalBlockEntity terminal) {
        BlockState state = terminal.getBlockState();
        Direction facing = state.hasProperty(LicenseRegistrationTerminalPlaceholderBlock.FACING)
            ? state.getValue(LicenseRegistrationTerminalPlaceholderBlock.FACING) : Direction.NORTH;
        BlockPos controller = terminal.getBlockPos();
        AABB bounds = new AABB(controller);
        for (var part : LicenseRegistrationTerminalPlaceholderBlock.Part.values()) {
            bounds = bounds.minmax(new AABB(part.position(controller, facing)));
        }
        return bounds.inflate(0.125D);
    }

    private static float rotationDegrees(Direction facing) {
        return switch (facing) {
            case NORTH -> 0.0F; case EAST -> 270.0F;
            case SOUTH -> 180.0F; case WEST -> 90.0F; default -> 0.0F;
        };
    }

    private enum PageKind { TOP_LEVEL, REGISTRATION, CANCELLATION, SUCCESS, CREATIVE }

    private record MicrofichePage(PageKind kind, String text, int pageIndex) {
    }
}
