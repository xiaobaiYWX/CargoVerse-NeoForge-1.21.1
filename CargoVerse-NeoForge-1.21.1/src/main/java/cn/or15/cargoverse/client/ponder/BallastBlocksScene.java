package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.MassTrimBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.redstone.analogLever.AnalogLeverBlockEntity;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import dev.simulated_team.simulated.ponder.SmoothMovementUtils;
import dev.simulated_team.simulated.ponder.instructions.CustomAnimateWorldSectionInstruction;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.PonderOverlayElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.PonderElementBase;
import net.createmod.ponder.foundation.element.WorldSectionElementImpl;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class BallastBlocksScene {
    private static final BlockPos LEFT_BLOCK = new BlockPos(1, 4, 5);
    private static final BlockPos LEFT_LEVER = new BlockPos(2, 4, 5);
    private static final BlockPos RIGHT_LEVER = new BlockPos(6, 4, 5);
    private static final BlockPos RIGHT_BLOCK = new BlockPos(7, 4, 5);
    private static final Vec3 PIVOT = new Vec3(4.5, 3.5, 5);
    private static final int MAX_SIGNAL = 15;
    private static final int TICKS_PER_STEP = 2;
    private static final double TILT = 8.2;

    private BallastBlocksScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.BALLAST_BLOCKS_SCENE, "Adjusting Ballast");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.78F);
        scene.setSceneOffsetY(-.65F);
        scene.removeShadow();
        scene.addInstruction(ponder -> {
            ponder.getTransform().yRotation.startWithValue(-3);
            ponder.getTransform().xRotation.startWithValue(-29);
        });

        var select = util.select();
        scene.showBasePlate();
        scene.idle(8);
        scene.world().showSection(select.fromTo(0, 1, 0, 8, 3, 4)
            .add(select.fromTo(1, 1, 5, 7, 2, 5)), Direction.UP);
        scene.idle(10);
        var beam = scene.world().showIndependentSection(select.fromTo(1, 3, 5, 7, 4, 5), Direction.DOWN);
        scene.world().configureCenterOfRotation(beam, PIVOT);
        scene.idle(14);
        scene.addInstruction(ponder -> {
            if (ponder.resolve(beam) instanceof WorldSectionElementImpl section) {
                ponder.addElement(new MassReadouts(section));
            }
        });

        scene.overlay().showText(95)
            .text("Ballast blocks adjust a vehicle's mass with redstone. By default mass matches signal strength. Right-click the block to edit the mapping.")
            .independent().attachKeyFrame();
        scene.idle(105);

        scene.overlay().showText(110)
            .text("Right-click the left analog lever repeatedly to raise the signal to 15. The beam tips toward the heavier block.")
            .independent().attachKeyFrame();
        scene.overlay().showControls(util.vector().centerOf(LEFT_LEVER), Pointing.LEFT, 19).rightClick();
        scene.idle(22);
        tilt(scene, beam, TILT);
        rampSignal(scene, util, LEFT_LEVER, LEFT_BLOCK, 0, MAX_SIGNAL);
        scene.idle(65);

        scene.overlay().showText(96)
            .text("Sneak and right-click the left lever repeatedly to reduce its signal to zero. The two sides are balanced again.")
            .independent().attachKeyFrame();
        Vec3 loweredLever = PIVOT.add(util.vector().centerOf(LEFT_LEVER).subtract(PIVOT).zRot((float) -Math.toRadians(TILT)));
        scene.overlay().showControls(loweredLever, Pointing.LEFT, 19).rightClick().whileSneaking();
        scene.idle(22);
        tilt(scene, beam, -TILT);
        rampSignal(scene, util, LEFT_LEVER, LEFT_BLOCK, MAX_SIGNAL, 0);
        scene.idle(50);

        scene.overlay().showText(105)
            .text("Raise the right lever instead. The right block gets heavier, and the beam tips the other way.")
            .independent().attachKeyFrame();
        scene.overlay().showControls(util.vector().centerOf(RIGHT_LEVER), Pointing.RIGHT, 19).rightClick();
        scene.idle(22);
        tilt(scene, beam, -TILT);
        rampSignal(scene, util, RIGHT_LEVER, RIGHT_BLOCK, 0, MAX_SIGNAL);
        scene.idle(65);
        scene.markAsFinished();
    }

    private static void tilt(SceneBuilder scene, ElementLink<WorldSectionElement> beam, double angle) {
        scene.addInstruction(CustomAnimateWorldSectionInstruction.rotate(beam, new Vec3(0, 0, angle),
            MAX_SIGNAL * TICKS_PER_STEP, SmoothMovementUtils.quadraticRiseInOut()));
    }

    private static void rampSignal(SceneBuilder scene, SceneBuildingUtil util, BlockPos lever,
                                   BlockPos block, int from, int to) {
        int step = Integer.compare(to, from);
        var selection = util.select().position(lever);
        for (int signal = from; signal != to;) {
            signal += step;
            int power = signal;
            scene.world().modifyBlockEntityNBT(selection, AnalogLeverBlockEntity.class, tag -> tag.putInt("State", power));
            scene.world().modifyBlock(block, state -> state.setValue(MassTrimBlock.MASS, power), false);
            scene.idle(TICKS_PER_STEP);
        }
    }

    private static final class MassReadouts extends PonderElementBase implements PonderOverlayElement {
        private final WorldSectionElementImpl beam;
        private final PoseStack pose = new PoseStack();
        private final Vector3f anchor = new Vector3f();

        private MassReadouts(WorldSectionElementImpl beam) {
            this.beam = beam;
            setVisible(true);
        }

        @Override
        public void render(PonderScene scene, PonderUI screen, GuiGraphics graphics, float partialTick) {
            pose.setIdentity();
            beam.transformMS(pose, partialTick);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 390);
            draw(scene, graphics, LEFT_BLOCK, partialTick);
            draw(scene, graphics, RIGHT_BLOCK, partialTick);
            graphics.pose().popPose();
        }

        private void draw(PonderScene scene, GuiGraphics graphics, BlockPos block, float partialTick) {
            pose.last().pose().transformPosition(block.getX() + .5F, block.getY() + 1.27F, block.getZ() + .5F, anchor);
            var point = scene.getTransform().sceneToScreen(new Vec3(anchor.x, anchor.y, anchor.z), partialTick);
            var world = scene.getWorld();
            var state = world.getBlockState(block);
            long mass = Math.round(PhysicsBlockPropertyHelper.getMass(world, block, state));
            String label = mass + " Kpg";
            var font = Minecraft.getInstance().font;
            int center = Math.round(point.x);
            int top = Math.round(point.y) - font.lineHeight - 2;
            int width = font.width(label);
            int left = center - width / 2 - 3;
            int bottom = top + font.lineHeight + 4;
            graphics.fill(left, top, left + width + 6, bottom, 0xEF201B17);
            graphics.renderOutline(left, top, width + 6, bottom - top, mass > 0 ? 0xFFE9AF59 : 0xFF85796B);
            graphics.drawCenteredString(font, label, center, top + 2, mass > 0 ? 0xFFFFD38A : 0xFFF5EBDD);
        }
    }
}
