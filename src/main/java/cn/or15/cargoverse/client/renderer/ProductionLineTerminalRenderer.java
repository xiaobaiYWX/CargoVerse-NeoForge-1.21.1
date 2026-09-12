package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.ProductionLineTerminalBlock;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.ProductionLineTerminalMainDisplay;
import cn.or15.cargoverse.client.gui.terminal.ProductionLineTerminalSlotDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.ProductionLineTerminalViewState;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;

/** Draws the complete 3 x 2 x 2 terminal once from its controller cell. */
public final class ProductionLineTerminalRenderer
    implements BlockEntityRenderer<ProductionLineTerminalBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("production_line_terminal/body");
    private static final ProductionLineTerminalMainDisplay MAIN_DISPLAY =
        new ProductionLineTerminalMainDisplay();
    private static final ProductionLineTerminalSlotDisplay SLOT_DISPLAY =
        new ProductionLineTerminalSlotDisplay();
    private final Font font;

    public ProductionLineTerminalRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(ProductionLineTerminalBlockEntity terminal, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        BlockState state = terminal.getBlockState();
        if (!(state.getBlock() instanceof ProductionLineTerminalBlock)
            || state.getValue(ProductionLineTerminalBlock.PART)
                != ProductionLineTerminalBlock.Part.CONTROLLER) return;
        var target = terminal.worldUiTargetSnapshot();
        Vec3 renderOrigin = Vec3.atLowerCornerOf(terminal.getBlockPos());

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(ProductionLineTerminalBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(BODY, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        if (terminal.getLevel() instanceof ClientLevel clientLevel) {
            var buttonAnchors = ProductionLineTerminalSurfaces.createDecorativeButtons(
                terminal.getBlockPos(), state.getValue(ProductionLineTerminalBlock.FACING));
            for (int index = 0;
                 index < ProductionLineTerminalWorldUi.PHYSICAL_BUTTONS.size(); index++) {
                var button = ProductionLineTerminalWorldUi.PHYSICAL_BUTTONS.get(index);
                WorldUiButtonComponentRenderer.renderPlaced(button,
                    buttonAnchors.get(index), renderOrigin,
                    clientLevel,
                    ProductionLineTerminalWorldUi.DEFINITION_ID,
                    terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            }
        }

        WorldUiWorldRenderer.render(
            target,
            new ProductionLineTerminalViewState(terminal.revision(),
                terminal.hasTradePointBinding(), terminal.productionLines(),
                terminal.selectedLine(), terminal.lineSlots(),
                terminal.selectedSlot(),
                terminal.getLevel() == null ? 0L
                    : terminal.getLevel().getGameTime() / 20L,
                terminal.getBlockPos().asLong()),
            partialTick,
            poseStack, buffers, this.font,
            renderOrigin,
            packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            ProductionLineTerminalWorldUi.DEFINITION_ID,
            ProductionLineTerminalViewState.class,
            ProductionLineTerminalRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     ProductionLineTerminalViewState state) {
        if (context.surfaceId().equals("slots")) {
            SLOT_DISPLAY.render(context, state);
            return;
        }
        if (!context.surfaceId().equals("main")) return;
        MAIN_DISPLAY.render(context, state);
    }

    @Override
    public AABB getRenderBoundingBox(ProductionLineTerminalBlockEntity terminal) {
        BlockState state = terminal.getBlockState();
        Direction facing = state.hasProperty(ProductionLineTerminalBlock.FACING)
            ? state.getValue(ProductionLineTerminalBlock.FACING) : Direction.NORTH;
        BlockPos controller = terminal.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (ProductionLineTerminalBlock.Part part : ProductionLineTerminalBlock.Part.values()) {
            BlockPos pos = part.position(controller, facing);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D, maxZ + 1.0D)
            .inflate(0.125D);
    }

    private static float rotationDegrees(Direction facing) {
        return switch (facing) {
            case NORTH -> 0.0F;
            case EAST -> 90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 270.0F;
            default -> 0.0F;
        };
    }
}
