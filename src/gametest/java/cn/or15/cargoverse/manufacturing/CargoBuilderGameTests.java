package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.block.CargoBuilderBlock;
import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.manufacturing.builder.*;
import cn.or15.cargoverse.registry.*;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class CargoBuilderGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "builder_surface")
    public static void surfaceControlsUseOwnerChecksAndLiveMaterialState(GameTestHelper h) {
        var s = setup(h, Direction.NORTH);
        var be = s.builder();
        // No blueprint item is consumed by either opening the menu or a failed start.
        be.inputs.removeItem(1, 64);
        h.runAfterDelay(
                22,
                () -> {
                    h.assertTrue(
                            be.missingMaterials() && !be.name.isBlank(),
                            "Panel did not refresh blueprint/materials");
                    var tag = be.getUpdateTag(h.getLevel().registryAccess());
                    h.assertTrue(
                            tag.getBoolean("MissingMaterials"), "Material light not synchronized");
                    var ui = be.worldUiTargetSnapshot();
                    var open = ui.requireSurface("open");
                    aimAt(s.owner(), open);
                    var hit =
                            new net.minecraft.world.phys.BlockHitResult(
                                    open.point(2, 1.5, 0),
                                    Direction.UP,
                                    be.getBlockPos().above(),
                                    false);
                    var result =
                            cn.or15.cargoverse.worldui.action.WorldUiInteractionService.GLOBAL
                                    .dispatch(s.owner(), be.getBlockPos().above(), hit);
                    h.assertTrue(
                            result.kind()
                                    == cn.or15.cargoverse.worldui.action.WorldUiDispatchResult.Kind
                                            .HANDLED,
                            "Yellow button did not open owner menu");
                    var outsider =
                            FakePlayerFactory.get(
                                    h.getLevel(),
                                    new GameProfile(UUID.randomUUID(), "BuilderOutsider"));
                    aimAt(outsider, open);
                    h.assertTrue(!be.openMenu(outsider), "Outsider opened builder inventory");
                    var start = ui.requireSurface("start");
                    aimAt(s.owner(), start);
                    var startHit =
                            new net.minecraft.world.phys.BlockHitResult(
                                    start.point(2, 1.5, 0),
                                    Direction.UP,
                                    be.getBlockPos().above(),
                                    false);
                    cn.or15.cargoverse.worldui.action.WorldUiInteractionService.GLOBAL.dispatch(
                            s.owner(), be.getBlockPos().above(), startHit);
                    h.assertTrue(
                            !be.busy() && "materials".equals(be.status),
                            "Green button bypassed material checks");
                    h.succeed();
                });
    }

    private static void aimAt(
            ServerPlayer player, cn.or15.cargoverse.worldui.SurfaceAnchor anchor) {
        var center = anchor.point(anchor.canvasWidth() / 2.0, anchor.canvasHeight() / 2.0, 0);
        var eye = center.add(anchor.normal().scale(2));
        player.setPos(eye.x, eye.y - player.getEyeHeight(), eye.z);
        var look = anchor.normal().reverse();
        player.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        player.setXRot((float) -Math.toDegrees(Math.asin(look.y)));
    }

    @GameTest(template = "rail_empty", timeoutTicks = 40, batch = "builder_parts")
    public static void everyFacingHasReservedPartsAndSideRemovalRefundsExactlyOnce(
            GameTestHelper h) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var s = setup(h, facing);
            var be = s.builder();
            var level = h.getLevel();
            h.assertTrue(be.isWorldUiStructureValid(), "Missing physical member");
            for (var part : CargoBuilderBlock.Part.values()) {
                var at = part.position(be.getBlockPos(), facing);
                h.assertTrue(
                        CargoBuilderBlock.controllerPosition(at, level.getBlockState(at))
                                .equals(be.getBlockPos()),
                        "Member resolves wrong controller");
            }
            h.assertTrue(be.start(s.owner()), "Could not start complete terminal");
            long id = be.job().getLong("Id");
            var side = CargoBuilderBlock.Part.LEFT.position(be.getBlockPos(), facing);
            level.setBlock(side, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            h.assertTrue(
                    level.getBlockState(side).is(Blocks.STONE),
                    "Cleanup deleted replacement block");
            h.assertTrue(
                    level.getBlockEntity(be.getBlockPos()) == null && be.job() == null,
                    "Side removal retained controller/escrow");
            h.assertTrue(
                    CargoInstanceRepository.get(level).peekById(id) == null,
                    "Side removal leaked reservation");
            int materials = 0, paper = 0;
            for (var drop :
                    level.getEntitiesOfClass(
                            ItemEntity.class, new AABB(be.getBlockPos()).inflate(4))) {
                if (CargoBlueprints.recipe(drop.getItem()) != null)
                    paper += drop.getItem().getCount();
                else materials += drop.getItem().getCount();
                drop.discard();
            }
            h.assertTrue(
                    paper == 1 && materials == s.materials(),
                    "Side removal duplicated or lost escrow");
            level.removeBlock(side, false);
        }
        h.succeed();
    }

    record Setup(CargoBuilderBlockEntity builder, ServerPlayer owner, int materials) {}

    static Setup setup(GameTestHelper h, Direction facing) {
        return setup(h, facing, new BlockPos(12, 1, 12));
    }

    static Setup setup(GameTestHelper h, Direction facing, BlockPos relative) {
        var level = h.getLevel();
        var player =
                FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BuilderOwner"));
        player.setGameMode(GameType.CREATIVE);
        var pos = h.absolutePos(relative);
        var state =
                ModBlocks.CARGO_BUILDER
                        .get()
                        .defaultBlockState()
                        .setValue(CargoBuilderBlock.FACING, facing);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        h.assertTrue(
                CargoBuilderBlock.placeMissingParts(level, pos, facing),
                "Builder parts obstructed");
        var be = (CargoBuilderBlockEntity) level.getBlockEntity(pos);
        be.setOwner(player.getUUID());
        be.inputs.setItem(0, CargoBlueprints.create("cargoverse:aui/atlas_sd_s"));
        var recipe =
                CargoBuilderRecipes.INSTANCE.get(
                        ResourceLocation.parse("cargoverse:aui/atlas_sd_s"));
        h.assertTrue(recipe != null, "Independent recipe missing");
        int total = 0, slot = 1;
        for (var cost : recipe.materials().itemCosts()) {
            var item = BuiltInRegistries.ITEM.get(cost.ingredient().candidates().getFirst());
            int count = cost.count();
            total += count;
            while (count > 0) {
                int n = Math.min(64, count);
                be.inputs.setItem(slot++, new ItemStack(item, n));
                count -= n;
            }
        }
        player.setPos(pos.getCenter());
        return new Setup(be, player, total);
    }

    static int materialCount(CargoBuilderBlockEntity be) {
        int total = 0;
        for (int i = 1; i < 37; i++) total += be.inputs.getItem(i).getCount();
        return total;
    }

    @GameTest(template = "rail_empty", timeoutTicks = 100, batch = "builder_wait")
    public static void checksOnlyAtStartAndFinishAndResumesAfterObstruction(GameTestHelper h) {
        var s = setup(h, Direction.NORTH);
        var be = s.builder();
        var level = h.getLevel();
        var blocked = be.getBlockPos().south(4);
        level.setBlock(blocked, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        h.assertTrue(
                !be.start(s.owner()) && !be.busy() && materialCount(be) == s.materials(),
                "Obstructed start consumed materials");
        level.removeBlock(blocked, false);
        h.assertTrue(be.start(s.owner()), "Clear build could not start: " + be.status);
        var job = be.job();
        long id = job.getLong("Id");
        job.putInt("Duration", 20);
        level.setBlock(blocked, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        h.runAfterDelay(
                8,
                () ->
                        h.assertTrue(
                                be.progress > 0 && be.progress < 20,
                                "Construction checked obstacles continuously"));
        h.runAfterDelay(
                42,
                () -> {
                    h.assertTrue(
                            be.progress == 20
                                    && be.busy()
                                    && be.status.equals("spawn_area_blocked"),
                            "Completed job did not wait at 100%: " + be.status);
                    h.assertTrue(
                            CargoInstanceRepository.get(level).peekById(id).physical() == null,
                            "Blocked job generated cargo");
                    var saved = be.saveWithoutMetadata(level.registryAccess());
                    var resumed = new CargoBuilderBlockEntity(be.getBlockPos(), be.getBlockState());
                    resumed.loadWithComponents(saved, level.registryAccess());
                    level.setBlockEntity(resumed);
                    var data = CargoContainerSavedData.get(level);
                    var reread =
                            CargoContainerSavedData.load(
                                    data.save(new CompoundTag(), level.registryAccess()),
                                    level.registryAccess());
                    h.assertTrue(
                            reread.builderJob(id).getInt("Progress") == 20,
                            "Saved job progress/escrow was lost");
                    level.removeBlock(blocked, false);
                    h.runAfterDelay(
                            22,
                            () -> {
                                var asset = CargoInstanceRepository.get(level).peekById(id);
                                h.assertTrue(
                                        !resumed.busy()
                                                && asset.physical() != null
                                                && asset.isActive()
                                                && resumed.inputs
                                                        .getItem(0)
                                                        .is(ModItems.CARGO_BLUEPRINT.get()),
                                        "Clear area did not finish and return blueprint: "
                                                + be.status);
                                h.assertTrue(
                                        data.builderJob(id) == null && materialCount(resumed) == 0,
                                        "Successful job retained/refunded materials");
                                resumed.dismantle();
                                h.assertTrue(
                                        CargoInstanceRepository.get(level).peekById(id) != null,
                                        "Removing completed machine removed its cargo");
                                CargoRemovalHelper.remove(level, id);
                                h.succeed();
                            });
                });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 60, batch = "builder_break")
    public static void breakingReturnsExactEscrowBlueprintAndInputsOnce(GameTestHelper h) {
        var s = setup(h, Direction.EAST);
        var be = s.builder();
        var level = h.getLevel();
        h.assertTrue(be.start(s.owner()), "Build start failed");
        long id = be.job().getLong("Id");
        be.inputs.setItem(1, new ItemStack(Items.DIAMOND, 3));
        h.runAfterDelay(
                5,
                () -> {
                    level.removeBlock(be.getBlockPos(), false);
                    be.dismantle();
                    var drops =
                            level.getEntitiesOfClass(
                                    ItemEntity.class, new AABB(be.getBlockPos()).inflate(3));
                    int paper =
                            drops.stream()
                                    .map(ItemEntity::getItem)
                                    .filter(i -> i.is(ModItems.CARGO_BLUEPRINT.get()))
                                    .mapToInt(ItemStack::getCount)
                                    .sum();
                    int count = drops.stream().mapToInt(i -> i.getItem().getCount()).sum();
                    h.assertTrue(
                            paper == 1 && count == s.materials() + 4,
                            "Dismantle lost or duplicated materials/blueprint: " + count);
                    h.assertTrue(
                            CargoContainerSavedData.get(level).builderJob(id) == null
                                    && CargoInstanceRepository.get(level).peekById(id) == null,
                            "Cancelled job retained its reservation");
                    h.succeed();
                });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 100, batch = "builder_rotation")
    public static void allFourFacingsFreezeTemplateAndUseTheSameOutputVolume(GameTestHelper h) {
        var level = h.getLevel();
        for (var direction : Direction.Plane.HORIZONTAL) {
            var s = setup(h, direction);
            var be = s.builder();
            h.assertTrue(
                    be.start(s.owner()),
                    "Directional start failed: " + direction + " " + be.status);
            var job = be.job();
            var offset = BlockPos.of(job.getLong("Center")).subtract(be.getBlockPos());
            h.assertTrue(
                    offset.getX() * direction.getStepX() + offset.getZ() * direction.getStepZ() < 0,
                    "Output must be behind the operating face: " + direction);
            long id = job.getLong("Id");
            var repo = CargoInstanceRepository.get(level);
            var asset = repo.peekById(id);
            var t =
                    new net.minecraft.world.level.levelgen.structure.templatesystem
                            .StructureTemplate();
            t.load(
                    level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                    job.getCompound("Template"));
            var rot = Rotation.values()[job.getInt("Rotation")];
            var result =
                    cn.or15.cargoverse.ship.CargoContainerSpawner.spawnPrepared(
                            level,
                            asset.withStatus("active", ""),
                            BlockPos.of(job.getLong("Center")),
                            t,
                            rot);
            h.assertTrue(
                    result.success() && result.origin().equals(BlockPos.of(job.getLong("Origin"))),
                    "Printed volume differs from reservation: "
                            + direction
                            + " "
                            + result.message());
            be.dismantle();
            h.assertTrue(
                    CargoContainerSavedData.get(level).builderJob(id) == null,
                    "Delivered output refunded materials on dismantle");
            CargoRemovalHelper.remove(level, id);
            level.removeBlock(be.getBlockPos(), false);
        }
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 80, batch = "builder_reservations")
    public static void conflictingJobsAndPhysicalCargoCannotBeOverwritten(GameTestHelper h) {
        var a = setup(h, Direction.NORTH);
        var b = setup(h, Direction.NORTH, new BlockPos(9, 1, 12));
        var level = h.getLevel();
        h.assertTrue(a.builder().start(a.owner()), "First reservation failed");
        h.assertTrue(
                !b.builder().start(b.owner())
                        && b.builder().status.equals("reserved")
                        && materialCount(b.builder()) == b.materials(),
                "Overlapping jobs stole work space or materials");
        a.builder().dismantle();
        h.assertTrue(b.builder().start(b.owner()), "Cancellation did not release reservation");
        var job = b.builder().job();
        long id = job.getLong("Id");
        var repo = CargoInstanceRepository.get(level);
        var asset = repo.peekById(id);
        var template =
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
        template.load(
                level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                job.getCompound("Template"));
        var result =
                cn.or15.cargoverse.ship.CargoContainerSpawner.spawnPrepared(
                        level,
                        asset.withStatus("active", ""),
                        BlockPos.of(job.getLong("Center")),
                        template,
                        Rotation.values()[job.getInt("Rotation")]);
        h.assertTrue(result.success(), "Physics obstruction fixture failed");
        b.builder().dismantle();
        var origin = BlockPos.of(job.getLong("Origin"));
        for (int x = 0; x < job.getInt("X"); x++)
            for (int z = 0; z < job.getInt("Z"); z++)
                level.setBlock(
                        origin.offset(x, -1, z),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
        h.runAfterDelay(
                4,
                () -> {
                    var c = setup(h, Direction.NORTH);
                    h.assertTrue(
                            !c.builder().start(c.owner())
                                    && c.builder().status.equals("spawn_area_physics_structure"),
                            "Builder ignored real Sable output: " + c.builder().status);
                    CargoRemovalHelper.remove(level, id);
                    h.succeed();
                });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 50, batch = "builder_permissions")
    public static void blueprintMaterialsAndOwnerAreValidatedWithoutAStation(GameTestHelper h) {
        var s = setup(h, Direction.WEST);
        var be = s.builder();
        var level = h.getLevel();
        var stranger =
                FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BuilderStranger"));
        stranger.setPos(be.getBlockPos().getCenter());
        h.assertTrue(!be.start(stranger), "Stranger started another owner's machine");
        var paper = be.inputs.removeItemNoUpdate(0);
        be.inputs.setItem(0, new ItemStack(Items.PAPER));
        h.assertTrue(
                !be.start(s.owner()) && be.status.equals("blueprint"),
                "Ordinary paper became a free blueprint");
        be.inputs.setItem(0, paper);
        var item = be.inputs.removeItemNoUpdate(1);
        h.assertTrue(
                !be.start(s.owner()) && be.status.equals("materials") && !be.busy(),
                "Missing materials started a job");
        be.inputs.setItem(1, item);
        var handler =
                level.getCapability(
                        net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                        be.getBlockPos(),
                        Direction.UP);
        h.assertTrue(
                handler != null
                        && handler.getSlots() == 36
                        && handler.getStackInSlot(0).is(item.getItem()),
                "Material automation exposes blueprint or wrong slots");
        h.assertTrue(be.start(s.owner()), "Valid independent start failed");
        var j = be.job();
        long id = j.getLong("Id");
        var saved = be.saveWithoutMetadata(level.registryAccess());
        var asset = CargoInstanceRepository.get(level).peekById(id);
        h.assertTrue(
                CargoContainerDispatchPoints.pointsFor(asset) > 0 && !asset.isActive(),
                "Work in progress was usable as completed cargo");
        be.loadWithComponents(saved, level.registryAccess());
        h.assertTrue(
                be.job().getCompound("Template").equals(j.getCompound("Template")),
                "Frozen structure lost across reload");
        be.dismantle();
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 65, batch = "builder_break_ready")
    public static void breakingWhileWaitingAt100ReturnsFullMaterials(GameTestHelper h) {
        var s = setup(h, Direction.SOUTH);
        var be = s.builder();
        var level = h.getLevel();
        h.assertTrue(be.start(s.owner()), "Start failed");
        var job = be.job();
        long id = job.getLong("Id");
        job.putInt("Duration", 1);
        level.setBlock(
                BlockPos.of(job.getLong("Origin")),
                Blocks.STONE.defaultBlockState(),
                Block.UPDATE_ALL);
        h.runAfterDelay(
                23,
                () -> {
                    h.assertTrue(be.progress == 1 && be.busy(), "Ready workpiece disappeared");
                    level.removeBlock(be.getBlockPos(), false);
                    var drops =
                            level.getEntitiesOfClass(
                                    ItemEntity.class, new AABB(be.getBlockPos()).inflate(3));
                    int count = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
                    h.assertTrue(
                            count == s.materials() + 1
                                    && CargoContainerSavedData.get(level).builderJob(id) == null
                                    && CargoInstanceRepository.get(level).peekById(id) == null,
                            "Ready-job dismantle consumed materials or spawned cargo");
                    h.succeed();
                });
    }
}
