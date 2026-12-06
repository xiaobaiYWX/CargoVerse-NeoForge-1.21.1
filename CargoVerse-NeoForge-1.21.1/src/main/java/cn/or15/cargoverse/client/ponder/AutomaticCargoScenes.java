package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.AutomaticCargoMachineBlock;
import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.trade.AutomaticCargoLoading;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.Vec3;

final class AutomaticCargoScenes {
    private static final int STATION_SPACING = 9;
    private static final int STATION_SLIDE = 18;
    private static final int SLIDE_TICKS = 42;
    private static final BlockPos LOADER = new BlockPos(8, 1, 4);
    private static final BlockPos UNLOADER = LOADER.south(STATION_SPACING);
    private static final BlockPos WAREHOUSE = new BlockPos(12, 1, 0);
    private static final Vec3 CARGO = new Vec3(2.5, 4.15, 4);
    private static final Vec3 WAREHOUSE_TOP = new Vec3(13, 3, 1.5);
    // From the west-facing detector muzzle at x=7.874375 to the container's east face at x=4.
    private static final float CONTAINER_BEAM_LENGTH = 3.874375F;

    private AutomaticCargoScenes() {}

    static void loadingAndUnloading(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.AUTOMATIC_CARGO_SCENE, "Automatic Cargo Loading and Unloading");
        // Both stations share the same footprint after the slide. Frame that area and the cargo together.
        scene.configureBasePlate(0, -4, 14);
        scene.scaleSceneView(0.60F);
        scene.setSceneOffsetY(0.35F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(-35));
        AutomaticCargoPonderPlayback.begin(scene);

        var select = util.select();
        var loadingStation = scene.world().showIndependentSectionImmediately(select.fromTo(8, 0, 0, 13, 4, 5));
        scene.idle(12);

        Vec3 machine = util.vector().topOf(LOADER);
        Vec3 lever = util.vector().centerOf(LOADER.south());
        caption(scene, 80, machine, "At station A, the orange loader fills containers from a connected warehouse.", true);
        scene.idle(80);
        scene.overlay().showBigLine(PonderPalette.GREEN, new Vec3(9.5, 1.9, 4.5), new Vec3(12.5, 1.9, 4.5), 80);
        scene.overlay().showBigLine(PonderPalette.GREEN, new Vec3(12.5, 1.9, 4.5), new Vec3(12.5, 1.9, 3.5), 80);
        caption(scene, 80, WAREHOUSE_TOP, "Use matching tunnel entrances and connect both ends with logistics tunnels.", false);
        scene.idle(84);

        scene.overlay().showControls(machine, Pointing.DOWN, 22).rightClick();
        caption(scene, 80, machine, "Right-click the loader to open its loading settings.", true);
        scene.idle(84);

        caption(scene, 112, machine, "Hold right-click on the top value box, then adjust the range. Power the machine to see the beam.", true);
        scene.overlay().showControls(lever, Pointing.DOWN, 20).rightClick();
        scene.idle(12);
        power(scene, LOADER, true);
        scene.overlay().showCenteredScrollInput(LOADER, Direction.UP, 95);
        rangeStep(scene, machine, 2, 30);
        rangeStep(scene, machine, 4, 30);
        rangeStep(scene, machine, 6, 35);
        power(scene, LOADER, false);
        AutomaticCargoPonderPlayback.beam(scene, 0);
        scene.idle(14);

        scene.world().showIndependentSection(select.fromTo(0, 1, 2, 4, 4, 5), Direction.DOWN);
        caption(scene, 82, WAREHOUSE_TOP, "Position a container in front of the beam and put a stack of iron ingots into the warehouse.", true);
        scene.idle(23);
        var stack = scene.world().createItemEntity(WAREHOUSE_TOP.add(0, 1, 0), Vec3.ZERO, new ItemStack(Items.IRON_INGOT, 64));
        scene.idle(13);
        scene.world().modifyEntity(stack, entity -> entity.discard());
        stock(scene, WAREHOUSE, 64);
        var iron = new ItemCargoIdentity(ResourceLocation.withDefaultNamespace("iron_ingot"), new CompoundTag());
        scene.world().modifyBlockEntity(LOADER, AutomaticCargoMachineBlockEntity.class,
            block -> block.configureLoading(new AutomaticCargoLoading.Settings(iron, true, 1)));
        cargoHint(scene, WAREHOUSE_TOP, 32);
        scene.idle(50);

        scene.overlay().showControls(lever, Pointing.DOWN, 24).rightClick();
        caption(scene, 92, lever, "Switch on the loader. It scans for the container and loads one batch after each drone round trip.", true);
        scene.idle(12);
        power(scene, LOADER, true);
        AutomaticCargoPonderPlayback.beam(scene, CONTAINER_BEAM_LENGTH);
        AutomaticCargoPonderPlayback.fly(scene, CARGO, false);
        scene.idle(CargoDroneFlight.DURATION);
        stock(scene, WAREHOUSE, 0);
        cargoHint(scene, CARGO, 40);
        scene.idle(32);
        power(scene, LOADER, false);
        AutomaticCargoPonderPlayback.beam(scene, 0);
        scene.idle(12);

        caption(scene, 68, CARGO, "Take the loaded container from station A to station B.", true);
        var unloadingStation = scene.world().showIndependentSectionImmediately(select.fromTo(8, 0, 9, 13, 4, 14));
        scene.world().moveSection(unloadingStation, new Vec3(0, 0, -STATION_SPACING - STATION_SLIDE), 0);
        scene.idle(1);
        var slide = new Vec3(0, 0, STATION_SLIDE);
        scene.world().moveSection(loadingStation, slide, SLIDE_TICKS);
        scene.world().moveSection(unloadingStation, slide, SLIDE_TICKS);
        scene.idle(SLIDE_TICKS);
        scene.world().hideIndependentSection(loadingStation, Direction.SOUTH);
        scene.idle(27);

        caption(scene, 104, machine, "At station B, the blue unloader sends cargo into its warehouse. Set its cargo filter and batch size by right-clicking.", true);
        scene.overlay().showControls(machine, Pointing.DOWN, 30).rightClick();
        scene.idle(108);

        scene.world().modifyBlockEntity(UNLOADER, AutomaticCargoMachineBlockEntity.class,
            block -> block.configure(false, false, 1));
        scene.overlay().showControls(lever, Pointing.DOWN, 24).rightClick();
        caption(scene, 88, lever, "Switch on the unloader. The drone retrieves one batch at a time while the machine is powered.", true);
        scene.idle(12);
        power(scene, UNLOADER, true);
        AutomaticCargoPonderPlayback.beam(scene, CONTAINER_BEAM_LENGTH);
        AutomaticCargoPonderPlayback.fly(scene, CARGO.add(0, 0, STATION_SPACING), true);
        scene.idle(CargoDroneFlight.DURATION);
        stock(scene, WAREHOUSE.south(STATION_SPACING), 64);
        cargoHint(scene, WAREHOUSE_TOP, 55);
        caption(scene, 96, WAREHOUSE_TOP, "Unloading stops when the container leaves, is empty, or the warehouse cannot accept more.", false);
        scene.idle(72);
        power(scene, UNLOADER, false);
        AutomaticCargoPonderPlayback.beam(scene, 0);
        scene.idle(24);
        scene.markAsFinished();
    }

    private static void rangeStep(SceneBuilder scene, Vec3 machine, int range, int duration) {
        scene.world().modifyBlockEntity(LOADER, AutomaticCargoMachineBlockEntity.class, block -> block.setRange(range));
        AutomaticCargoPonderPlayback.beam(scene, range);
        String label = Integer.toString(range);
        scene.overlay().showControls(machine, Pointing.DOWN, duration).scroll().showing((graphics, x, y) ->
            graphics.drawCenteredString(Minecraft.getInstance().font, label, x + 8, y + 4, 0xFFFFFF));
        scene.idle(duration);
    }

    private static void power(SceneBuilder scene, BlockPos machine, boolean powered) {
        scene.world().modifyBlock(machine.south(), state -> state.setValue(LeverBlock.POWERED, powered), false);
        scene.world().modifyBlock(machine, state -> state.setValue(AutomaticCargoMachineBlock.POWERED, powered), false);
    }

    private static void stock(SceneBuilder scene, BlockPos pos, int count) {
        scene.world().modifyBlockEntity(pos, ItemVaultBlockEntity.class,
            vault -> vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, count)));
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 at, String text, boolean keyframe) {
        var caption = scene.overlay().showText(duration).text(text).pointAt(at).placeNearTarget();
        if (keyframe) caption.attachKeyFrame();
    }

    private static void cargoHint(SceneBuilder scene, Vec3 position, int duration) {
        scene.overlay().showControls(position, Pointing.DOWN, duration).withItem(Items.IRON_INGOT.getDefaultInstance());
    }
}
