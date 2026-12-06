package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.instrument.HolographicProjection;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.terminal.CargoManufacturingPlatformDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.CargoManufacturingPlatformViewState;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the static platform body; its instruments are intentionally separate. */
public final class CargoManufacturingPlatformRenderer
    implements BlockEntityRenderer<CargoManufacturingPlatformBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("cargo_manufacturing_platform/body");
    private static final PartialModel BLANK = ModPartialModels.block("cargo_manufacturing_platform/blank");
    private static final PartialModel PRINTED = ModPartialModels.block("cargo_manufacturing_platform/printed");
    private static final CargoManufacturingPlatformDisplay DISPLAY =
        new CargoManufacturingPlatformDisplay();
    private static final HolographicProjection HOLOGRAM =
        new HolographicProjection(InstrumentInfo.localized("container_preview"));
    private final Font font;

    public CargoManufacturingPlatformRenderer(
        BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(CargoManufacturingPlatformBlockEntity platform,
                       float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        BlockState state = platform.getBlockState();
        if (!(state.getBlock() instanceof CargoManufacturingPlatformBlock)
            || state.getValue(CargoManufacturingPlatformBlock.PART)
                != CargoManufacturingPlatformBlock.Part.CONTROLLER) return;
        poseStack.pushPose();
        // The baked model is shifted down by 16 model pixels so every element
        // stays inside Minecraft's legal -16..32 coordinate range. Restore its
        // authored world-space height here after baking.
        poseStack.translate(0.0D, 1.0D, 0.0D);
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(CargoManufacturingPlatformBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(BODY, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        if (!platform.blueprint().isEmpty()) {
            CachedBuffers.partial(cn.or15.cargoverse.manufacturing.builder.CargoBlueprints.isBlank(platform.blueprint()) ? BLANK : PRINTED, state)
                .light(packedLight).renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        }
        poseStack.popPose();

        var target = platform.worldUiTargetSnapshot();
        Vec3 renderOrigin = Vec3.atLowerCornerOf(platform.getBlockPos());
        if (platform.getLevel() instanceof ClientLevel clientLevel) {
            for (var button : CargoManufacturingPlatformWorldUi.NORMAL_BUTTONS) {
                WorldUiButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), renderOrigin,
                    clientLevel, CargoManufacturingPlatformWorldUi.DEFINITION_ID,
                    platform.getBlockPos(), state, poseStack, buffers, packedLight);
            }
            WorldUiLargeButtonComponentRenderer.renderPlaced(
                CargoManufacturingPlatformWorldUi.MAKE,
                target.requireSurface(CargoManufacturingPlatformWorldUi.MAKE.buttonId()),
                renderOrigin, clientLevel,
                CargoManufacturingPlatformWorldUi.DEFINITION_ID,
                platform.getBlockPos(), state, poseStack, buffers, this.font,
                packedLight);
            Vec3 base = rotateFacing(new Vec3(-8.0D/16.0D,
                16.5D/16.0D, 23.0D/16.0D),
                state.getValue(CargoManufacturingPlatformBlock.FACING));
            var preview = platform.display().preview();
            float scale = preview.isEmpty() ? 0.04F
                : (float)(0.55D / Math.max(1, Math.max(preview.sizeY(),
                    Math.max(preview.sizeX(), preview.sizeZ()))));
            HOLOGRAM.render(preview, state, poseStack, buffers, packedLight,
                packedOverlay, renderOrigin, base,
                new HolographicProjection.Settings(
                    scale, 0.08D, 180.0F, state.getValue(CargoManufacturingPlatformBlock.FACING)));
        }
        WorldUiWorldRenderer.render(target,
            new CargoManufacturingPlatformViewState(platform.uiRevision(),
                platform.isBound(), platform.display(),
                platform.getBlockPos().asLong()), partialTick, poseStack,
            buffers, this.font, renderOrigin, packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            CargoManufacturingPlatformWorldUi.DEFINITION_ID,
            CargoManufacturingPlatformViewState.class,
            CargoManufacturingPlatformRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     CargoManufacturingPlatformViewState state) {
        DISPLAY.render(context, state);
    }

    @Override
    public AABB getRenderBoundingBox(
        CargoManufacturingPlatformBlockEntity platform) {
        BlockState state = platform.getBlockState();
        Direction facing = state.hasProperty(CargoManufacturingPlatformBlock.FACING)
            ? state.getValue(CargoManufacturingPlatformBlock.FACING)
            : Direction.NORTH;
        BlockPos controller = platform.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (CargoManufacturingPlatformBlock.Part part
            : CargoManufacturingPlatformBlock.Part.values()) {
            BlockPos pos = part.position(controller, facing);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D,
            maxZ + 1.0D).inflate(0.125D);
    }

    private static float rotationDegrees(Direction facing) {
        return switch (facing) {
            case NORTH -> 0.0F;
            case EAST -> 270.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }

    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        Vec3 delta = point.subtract(pivot);
        double angle = Math.toRadians(rotationDegrees(facing));
        double cosine = Math.cos(angle), sine = Math.sin(angle);
        return pivot.add(new Vec3(delta.x*cosine + delta.z*sine,
            delta.y, -delta.x*sine + delta.z*cosine));
    }
}
