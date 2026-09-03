package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.ItemVendingMachineBlock;
import cn.or15.cargoverse.blockentity.ItemVendingMachineBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.ItemVendingMachineDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.ItemVendingMachineViewState;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineWorldUi;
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

/** Renders the vending-machine shell and its authored instrument bases. */
public final class ItemVendingMachineRenderer
    implements BlockEntityRenderer<ItemVendingMachineBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("item_vending_machine/body");
   private static final PartialModel SHOP_BOX =
       ModPartialModels.block("item_vending_machine/shop_box");
    private static final PartialModel METER_BASES =
        ModPartialModels.block("item_vending_machine/meter_bases");
    private static final ItemVendingMachineDisplay DISPLAY =
        new ItemVendingMachineDisplay();
    private final Font font;

    public ItemVendingMachineRenderer(
        BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(ItemVendingMachineBlockEntity machine,
                       float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        BlockState state = machine.getBlockState();
        if (!(state.getBlock() instanceof ItemVendingMachineBlock)
            || state.getValue(ItemVendingMachineBlock.PART)
                != ItemVendingMachineBlock.Part.CONTROLLER) return;
        poseStack.pushPose();
        // The authored model starts one block below its origin. Raise it so
        // the controller remains on the floor-level work surface.
        poseStack.translate(0.0D, 1.0D, 0.0D);
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(ItemVendingMachineBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(BODY, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        if (machine.hasStoredItems()) {
            CachedBuffers.partial(SHOP_BOX, state)
                .light(packedLight)
                .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        }
        CachedBuffers.partial(METER_BASES, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        var target = machine.worldUiTargetSnapshot();
        Vec3 renderOrigin = Vec3.atLowerCornerOf(machine.getBlockPos());
        if (machine.getLevel() instanceof ClientLevel clientLevel) {
            for (var button : ItemVendingMachineWorldUi.NORMAL_BUTTONS) {
                WorldUiButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), renderOrigin,
                    clientLevel, ItemVendingMachineWorldUi.DEFINITION_ID,
                    machine.getBlockPos(), state, poseStack, buffers,
                    packedLight);
            }
            WorldUiLargeButtonComponentRenderer.renderPlaced(
                ItemVendingMachineWorldUi.BUY,
                target.requireSurface(ItemVendingMachineWorldUi.BUY.buttonId()),
                renderOrigin, clientLevel,
                ItemVendingMachineWorldUi.DEFINITION_ID,
                machine.getBlockPos(), state, poseStack, buffers, this.font,
                packedLight);
            WorldUiSliderComponentRenderer.renderPlaced(
                ItemVendingMachineWorldUi.QUANTITY,
                machine.purchaseQuantity(),
                target.requireSurface(ItemVendingMachineWorldUi.QUANTITY.sliderId()),
                renderOrigin, state, poseStack, buffers, this.font, packedLight);
        }
        WorldUiWorldRenderer.render(target,
            new ItemVendingMachineViewState(machine.uiRevision(),
                machine.isBound(), machine.display(),
                machine.getBlockPos().asLong()), partialTick, poseStack,
            buffers, this.font, renderOrigin, packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            ItemVendingMachineWorldUi.DEFINITION_ID,
            ItemVendingMachineViewState.class,
            ItemVendingMachineRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     ItemVendingMachineViewState state) {
        DISPLAY.render(context, state);
    }

    @Override
    public AABB getRenderBoundingBox(ItemVendingMachineBlockEntity machine) {
        BlockState state = machine.getBlockState();
        Direction facing = state.hasProperty(ItemVendingMachineBlock.FACING)
            ? state.getValue(ItemVendingMachineBlock.FACING)
            : Direction.NORTH;
        BlockPos controller = machine.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (ItemVendingMachineBlock.Part part
            : ItemVendingMachineBlock.Part.values()) {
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
}
