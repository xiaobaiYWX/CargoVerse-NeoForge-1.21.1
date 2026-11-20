package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.instrument.*;
import cn.or15.cargoverse.client.worldui.*;
import cn.or15.cargoverse.worldui.terminal.EnclosureCoreWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.*;

public final class EnclosureCoreRenderer implements BlockEntityRenderer<EnclosureCoreBlockEntity> {
    private static final PartialModel BODY=ModPartialModels.block("enclosure_core/body");
    private static final SplitFlapDisplay PERIMETER=new SplitFlapDisplay(8,SplitFlapDisplay.Alignment.RIGHT,InstrumentInfo.localized("enclosure_perimeter"));
    private static final SplitFlapDisplay STATUS=new SplitFlapDisplay(10,SplitFlapDisplay.Alignment.LEFT,InstrumentInfo.localized("enclosure_status"));
    private static final SplitFlapDisplay AREA=new SplitFlapDisplay(10,SplitFlapDisplay.Alignment.RIGHT,InstrumentInfo.localized("enclosure_area"));
    private static final SplitFlapDisplay CAPACITY=new SplitFlapDisplay(8,SplitFlapDisplay.Alignment.RIGHT,InstrumentInfo.localized("enclosure_capacity"));
    private static final InstrumentStateCache<Animations> ANIMATIONS=new InstrumentStateCache<>(ignored->new Animations());
    private final Font font;
    public EnclosureCoreRenderer(BlockEntityRendererProvider.Context context) { font=context.getFont(); }
    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(EnclosureCoreWorldUi.ID,View.class,(context,view)-> {
            var animation=ANIMATIONS.stateFor(view.key);
            if(context.surfaceId().equals(EnclosureCoreWorldUi.PERIMETER))
                PERIMETER.renderAnimated(context,view.complete?view.perimeter+" M":"--",context.canvasBounds(),WorldUiRenderLayers.CONTENT,animation.perimeter);
            else if(context.surfaceId().equals(EnclosureCoreWorldUi.AREA))
                AREA.renderAnimated(context,view.complete?view.area+" M²":"--",context.canvasBounds(),WorldUiRenderLayers.CONTENT,animation.area);
            else if(context.surfaceId().equals(EnclosureCoreWorldUi.CAPACITY))
                CAPACITY.renderAnimated(context,view.complete?view.capacity+" MOB":"--",context.canvasBounds(),WorldUiRenderLayers.CONTENT,animation.capacity);
            else STATUS.renderAnimated(context,Component.translatable("instrument.cargoverse.enclosure."+(view.complete?"complete":"broken")).getString(),
                context.canvasBounds(),WorldUiRenderLayers.CONTENT,animation.status);
        });
    }
    @Override public void render(EnclosureCoreBlockEntity core,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=core.getBlockState();var facing=state.getValue(EnclosureCoreBlock.FACING);
        pose.pushPose();pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(switch(facing){case EAST->270;case SOUTH->180;case WEST->90;default->0;}));
        pose.translate(-.5,0,-.5);
        CachedBuffers.partial(BODY,state).light(light).renderInto(pose,buffers.getBuffer(RenderType.cutout()));pose.popPose();
        var target=core.worldUiTargetSnapshot();
        WorldUiWorldRenderer.render(target,new View(target.revision(),core.displayPerimeter(),core.displayArea(),core.displayCapacity(),core.displayComplete(),core.getBlockPos().asLong()),
            partial,pose,buffers,font,Vec3.atLowerCornerOf(core.getBlockPos()),light,overlay);
    }
    @Override public AABB getRenderBoundingBox(EnclosureCoreBlockEntity core) { return new AABB(core.getBlockPos()).inflate(1.1,1.1,1.1); }
    private record View(long revision,int perimeter,int area,int capacity,boolean complete,long key) implements WorldUiViewState {}
    private static final class Animations {
        final SplitFlapDisplay.AnimationState perimeter=PERIMETER.createAnimationState(),status=STATUS.createAnimationState(),
            area=AREA.createAnimationState(),capacity=CAPACITY.createAnimationState();
    }
}
