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
import net.minecraft.ChatFormatting;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Renders the terminal body, terminal name and microfiche menu. */
public final class LicenseRegistrationTerminalRenderer
    implements BlockEntityRenderer<LicenseRegistrationTerminalBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("license_registration_terminal_placeholder");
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
        CachedBuffers.partial(BODY, state).light(packedLight)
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
            WorldUiLargeButtonComponentRenderer.renderPlaced(
                LicenseRegistrationTerminalWorldUi.RETURN,
                target.requireSurface(
                    LicenseRegistrationTerminalWorldUi.RETURN.buttonId()),
                renderOrigin, clientLevel,
                LicenseRegistrationTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, font,
                packedLight);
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
                terminal.selectedTopLevelFunction(),
                terminal.insideSelectedFunction(),
                terminal.functionPage(),
                terminal.registrationAlreadyRegistered(),
                terminal.registrationComplete(),
                terminal.registrationLicenseType(),
                terminal.registrationIssuingAuthority(),
                terminal.cancellationComplete(),
                terminal.starterContainerUnregistered(),
                terminal.starterContainerClaimed(),
                terminal.starterContainerRejected(),
                terminal.starterContainerDisplayName(),
                terminal.starterContainerCapacity(),
                terminal.starterContainerEmptyMass(),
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
            SPLIT_FLAP.renderAnimated(context, state.displayName(),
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
            == LicenseRegistrationTerminalBlockEntity.STARTER_CONTAINER_FUNCTION) {
            if (state.starterContainerUnregistered()) {
                return translatedPage(PageKind.REGISTRATION,
                    "display.cargoverse.license_registration.starter.unregistered", 0);
            }
            if (state.starterContainerClaimed()) {
                return translatedPage(PageKind.SUCCESS,
                    "display.cargoverse.license_registration.starter.claimed",
                    state.functionPage());
            }
            if (state.starterContainerRejected()) {
                return translatedPage(PageKind.REGISTRATION,
                    "display.cargoverse.license_registration.starter.rejected",
                    state.functionPage());
            }
            Component content = state.functionPage() == 2
                ? Component.translatable(
                    "display.cargoverse.license_registration.starter.page_3",
                    state.starterContainerDisplayName(),
                    state.starterContainerCapacity(),
                    formatNumber(state.starterContainerEmptyMass()))
                : Component.translatable(
                    "display.cargoverse.license_registration.starter.page_"
                        + (state.functionPage() + 1));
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
            case 2 -> "display.cargoverse.license_registration.starter_container";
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

    private static String formatNumber(double value) {
        if (!Double.isFinite(value)) return "0";
        if (Math.abs(value - Math.rint(value)) < 0.000_001D) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.2f", value)
            .replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static void renderMicroficheContent(
        WorldUiRenderContext context,
        MicrofichePage page,
        SurfaceRect viewport,
        double offsetY,
        double outward) {
        if (page.kind() == PageKind.CANCELLATION) {
            renderDocumentPage(context, page, viewport, offsetY, outward,
                page.pageIndex() == 0 ? 0.78D : 0.70D, 0.53D, 0.53D);
            return;
        }
        if (page.kind() == PageKind.REGISTRATION) {
            renderDocumentPage(context, page, viewport, offsetY, outward,
                page.pageIndex() == 0 ? 0.72D : 0.66D, 0.48D, 0.28D);
            return;
        }
        if (page.kind() == PageKind.SUCCESS) {
            renderParagraphs(context, viewport, viewport, page.text(),
                0.62D, true, true, offsetY, outward);
            return;
        }
        Component title = Component.literal(page.text());
        double maximumScale = 1.8D;
        double availableWidth = Math.max(1.0D, viewport.width() - 10.0D);
        double naturalWidth = Math.max(1.0D,
            context.textWidth(title, maximumScale));
        double scale = maximumScale * Math.min(1.0D,
            availableWidth / naturalWidth);
        double y = viewport.y() + offsetY
            + (viewport.height() - context.textHeight(scale)) / 2.0D;
        if (visibleLine(y, context.textHeight(scale), viewport)) {
            context.drawCenteredText(title,
                viewport.x() + viewport.width() / 2.0D,
                y, scale, outward, MicroficheReader.CONTENT_COLOR);
        }
    }

    private static void renderDocumentPage(
        WorldUiRenderContext context,
        MicrofichePage page,
        SurfaceRect viewport,
        double offsetY,
        double outward,
        double titleScale,
        double maximumBodyScale,
        double minimumBodyScale) {
        String text = page.text();
        String[] sections = text.split("\\n", -1);
        if (sections.length == 0) return;
        List<String> titleLines = wrap(context, sections[0],
            viewport.width() - 8.0D, titleScale);
        double y = viewport.y() + 4.0D + offsetY;
        for (String line : titleLines) {
            Component title = Component.literal(line)
                .withStyle(ChatFormatting.BOLD);
            if (visibleLine(y, context.textHeight(titleScale), viewport)) {
                context.drawCenteredText(title,
                    viewport.x() + viewport.width() / 2.0D, y,
                    titleScale, outward, MicroficheReader.CONTENT_COLOR);
            }
            y += context.textHeight(titleScale) + 1.5D;
        }
        String body = String.join("\n",
            java.util.Arrays.copyOfRange(sections, 1, sections.length));
        SurfaceRect bodyBounds = new SurfaceRect(viewport.x() + 4.0D,
                viewport.y() + 4.0D
                    + titleLines.size()
                    * (context.textHeight(titleScale) + 1.5D) + 1.0D,
                viewport.width() - 8.0D,
                viewport.height() - 8.0D
                    - titleLines.size()
                    * (context.textHeight(titleScale) + 1.5D));
        double bodyScale = fittedParagraphScale(context, body, bodyBounds,
            maximumBodyScale, minimumBodyScale);
        renderParagraphs(context, bodyBounds, viewport, body, bodyScale,
            false, false, offsetY, outward);
    }

    private static double fittedParagraphScale(WorldUiRenderContext context,
                                                String text,
                                                SurfaceRect bounds,
                                                double maximum,
                                                double minimum) {
        for (double scale = maximum; scale >= minimum; scale -= 0.02D) {
            List<String> lines = paragraphLines(context, text,
                bounds.width(), scale);
            double height = lines.isEmpty() ? 0.0D
                : context.textHeight(scale) + (lines.size() - 1)
                    * (context.textHeight(scale) + 1.4D);
            if (height <= bounds.height()) return scale;
        }
        return minimum;
    }

    private static List<String> paragraphLines(WorldUiRenderContext context,
                                               String text,
                                               double width,
                                               double scale) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\\n", -1)) {
            if (paragraph.isEmpty()) lines.add("");
            else lines.addAll(wrap(context, paragraph, width, scale));
        }
        return lines;
    }

    private static void renderParagraphs(WorldUiRenderContext context,
                                         SurfaceRect content,
                                         SurfaceRect viewport,
                                         String text, double scale,
                                         boolean centered,
                                         boolean bold,
                                         double offsetY,
                                         double outward) {
        List<String> lines = paragraphLines(context, text,
            content.width(), scale);
        double advance = context.textHeight(scale) + 1.4D;
        double totalHeight = lines.isEmpty() ? 0.0D
            : context.textHeight(scale) + (lines.size() - 1) * advance;
        double y = centered
            ? content.y() + Math.max(0.0D,
                (content.height() - totalHeight) / 2.0D)
            : content.y();
        y += offsetY;
        for (String line : lines) {
            if (!line.isEmpty()
                && visibleLine(y, context.textHeight(scale), viewport)) {
                Component rendered = Component.literal(line);
                if (bold) rendered = rendered.copy()
                    .withStyle(ChatFormatting.BOLD);
                if (centered) {
                    context.drawCenteredText(rendered,
                        content.x() + content.width() / 2.0D,
                        y, scale, outward, MicroficheReader.CONTENT_COLOR);
                } else {
                    context.drawText(rendered, content.x(), y,
                        scale, outward, MicroficheReader.CONTENT_COLOR);
                }
            }
            y += advance;
            if (y + context.textHeight(scale) > content.bottom() + 0.01D) {
                break;
            }
        }
    }

    private static boolean visibleLine(double y, double height,
                                       SurfaceRect viewport) {
        return y >= viewport.y() && y + height <= viewport.bottom();
    }

    private static List<String> wrap(WorldUiRenderContext context,
                                     String text, double width,
                                     double scale) {
        if (text.isEmpty()) return List.of("");
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            offset += Character.charCount(codePoint);
            String candidate = line.toString()
                + new String(Character.toChars(codePoint));
            if (line.length() > 0 && context.textWidth(
                Component.literal(candidate), scale) > width) {
                lines.add(line.toString().stripTrailing());
                line.setLength(0);
                if (!Character.isWhitespace(codePoint)) {
                    line.appendCodePoint(codePoint);
                }
            } else {
                line.appendCodePoint(codePoint);
            }
        }
        if (line.length() > 0) lines.add(line.toString().stripTrailing());
        return lines;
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

    private enum PageKind { TOP_LEVEL, REGISTRATION, CANCELLATION, SUCCESS }

    private record MicrofichePage(PageKind kind, String text, int pageIndex) {
    }
}
