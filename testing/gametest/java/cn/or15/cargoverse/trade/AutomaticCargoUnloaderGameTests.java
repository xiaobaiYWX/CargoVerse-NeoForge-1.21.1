package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.AutomaticCargoMachineBlock;
import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.mojang.authlib.GameProfile;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModBlocks;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class AutomaticCargoUnloaderGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "physical_storage_endpoints")
    public static void transferWorksBetweenNativeBuffersWithoutACargoContainer(GameTestHelper helper) {
        var level = helper.getLevel();
        var source = new net.neoforged.neoforge.items.ItemStackHandler(1);
        var destination = new net.neoforged.neoforge.items.ItemStackHandler(1);
        var sample = new ItemStack(Items.BREAD);
        source.setStackInSlot(0, sample.copyWithCount(9));
        var identity = cn.or15.cargoverse.cargo.item.ItemCargoIdentity.capture(sample, level.registryAccess());
        var endpoint = new PhysicalTransfer.Source<ItemStack>() {
            @Override public PhysicalTransfer.Stock<ItemStack> read(boolean committing) {
                return new PhysicalTransfer.Stock<>(identity, cn.or15.cargoverse.cargo.content.CargoMeasure.ITEMS,
                    source.getStackInSlot(0).getCount(), sample);
            }
            @Override public void withdraw(PhysicalTransfer.Stock<ItemStack> stock, int units, PhysicalTransfer.Journal journal) {
                var receipt = cn.or15.cargoverse.playertrade.VaultItemTransfer.execute(source, stock.payload(), units, false);
                journal.addCompensation("test.buffer", receipt::rollback);
                journal.afterCommit(receipt::complete);
            }
        };
        var receiver = PhysicalStorageDestinations.items(() -> destination);
        var request = new PhysicalTransfer.Request(3, false);
        var preview = PhysicalTransfer.preview(level, endpoint, receiver, request);
        helper.assertTrue(preview.ready() && preview.units() == 3 && source.getStackInSlot(0).getCount() == 9
            && destination.getStackInSlot(0).isEmpty(), "Preview changed a live buffer");
        destination.setStackInSlot(0, sample.copyWithCount(63));
        helper.assertTrue(PhysicalTransfer.execute(level, endpoint, receiver, request).status() == PhysicalTransfer.Status.NO_SPACE
            && source.getStackInSlot(0).getCount() == 9, "A stale preview allowed a partial fixed transfer");
        destination.setStackInSlot(0, ItemStack.EMPTY);
        helper.assertTrue(PhysicalTransfer.execute(level, endpoint, receiver, request).moved()
            && source.getStackInSlot(0).getCount() == 6 && destination.getStackInSlot(0).getCount() == 3,
            "Independent endpoints could not transfer the physical stock");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 1000, batch = "automatic_unloading")
    public static void poweredBeamTracksCargoAndLandsWholeStacks(GameTestHelper helper) {
        var level = helper.getLevel();
        var root = helper.absolutePos(new BlockPos(10, 1, 9));
        var block = ModBlocks.AUTOMATIC_CARGO_UNLOADER.get();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "UnloaderPlacement"));
        player.setYRot(0); // Looking south: model north faces the player.
        var context = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, new ItemStack(block),
            new BlockHitResult(root.getCenter(), Direction.UP, root, false));
        var state = block.getStateForPlacement(context);
        helper.assertTrue(state != null && state.getValue(AutomaticCargoMachineBlock.FACING) == Direction.NORTH,
            "Unloader placed the detector towards the player");
        level.setBlock(root, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var machine = (AutomaticCargoMachineBlockEntity) level.getBlockEntity(root);
        var barrelPos = root.north(6);
        level.setBlock(barrelPos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        var barrel = (BarrelBlockEntity) level.getBlockEntity(barrelPos);
        helper.assertTrue(PlayerTradeLogisticsTestFixture.link(machine, barrel), "Could not wire storage");

        var point = root.south(5);
        for (var support : BlockPos.betweenClosed(point.offset(-1, -1, -1), point.offset(1, -1, 3))) {
            level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(point, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var data = CargoDataReloadListener.INSTANCE.get();
        var definition = data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_l")).orElseThrow();
        var snapshot = snapshot(definition);
        var repository = CargoInstanceRepository.get(level);
        long id = repository.allocateId();
        var physical = new CargoPhysicalState(level.dimension().location().toString(), "", "", -1, "", point, 1, 1, 1, 1);
        var asset = new CargoContainerInstance(id, UUID.randomUUID(), "automatic-test", definition.id().toString(),
            snapshot, CargoLoad.EMPTY, physical, "active", "", 0, 0, root);
        var good = data.good(ResourceLocation.parse("minecraft:bread")).orElseThrow();
        repository.save(CargoLoadAssembler.append(level, asset, definition, good, 134, "cargoverse:void_byte", 0, level.getGameTime()));

        var power = root.east();
        var obstruction = root.south(2);
        var farther = point.south(4);
        level.setBlock(farther, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        long fartherId = repository.allocateId();
        var fartherPhysical = new CargoPhysicalState(level.dimension().location().toString(), "", "", -1, "", farther, 1, 1, 1, 1);
        var fartherAsset = new CargoContainerInstance(fartherId, UUID.randomUUID(), "farther-test", definition.id().toString(),
            snapshot, CargoLoad.EMPTY, fartherPhysical, "active", "", 0, 0, root);
        repository.save(CargoLoadAssembler.append(level, fartherAsset, definition, good, 12, "cargoverse:void_byte", 0, level.getGameTime()));

        int duration = CargoDroneFlight.DURATION;
        var firstFlight = new AtomicReference<CargoDroneFlight>();
        helper.runAtTickTime(5, () -> {
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(level.getBlockState(root).getValue(AutomaticCargoMachineBlock.POWERED)
                && machine.isStructureValid(), "Powered state invalidated the two-block machine");
            helper.assertTrue(machine.flight().startedTick() < 0, "Existing-only allowed a new item");
            level.removeBlock(power, false);
            machine.configure(false, true, 1);
            machine.setRange(2);
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(machine.flight().startedTick() < 0 && machine.beamLength() <= 2, "Beam exceeded configured range");
            machine.setRange(16);
            level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);

            var assembly = CargoPhysicsAdapters.current().assembleContainer(level, id, physical, List.of(point));
            helper.assertTrue(assembly.assembled(), "Could not assemble a physical test container: " + assembly);
            var assembled = physical.withPhysics(assembly.provider(), assembly.physicsId(), assembly.runtimeId());
            repository.save(repository.peekById(id).withPhysical(assembled));
        });
        helper.runAtTickTime(8, () -> {
            helper.assertTrue(machine.flight().startedTick() < 0 && machine.beamLength() < 2, "Beam passed through an obstruction");
            level.removeBlock(obstruction, false);
        });
        helper.runAtTickTime(11, () -> {
            firstFlight.set(machine.flight());
            helper.assertTrue(firstFlight.get().active(level.getGameTime()) && barrel.isEmpty(),
                "Held power did not acquire cargo when line of sight opened");
            double contactZ = machine.beamStart().z + machine.beamLength();
            helper.assertTrue(machine.beamLength() > 3 && machine.beamLength() < 4.1
                && firstFlight.get().target().z > contactZ + .3 && firstFlight.get().target().z < contactZ + .8,
                "Flight did not aim at the nearest cargo's centre independently of the beam");
            var container = SubLevelContainer.getContainer(level);
            var body = (ServerSubLevel) container.getSubLevel(UUID.fromString(repository.peekById(id).physical().physicsId()));
            body.logicalPose().position().add(0, 0, 1);
            container.physicsSystem().getPhysicsHandle(body).teleport(new Vector3d(body.logicalPose().position()),
                new Quaterniond(body.logicalPose().orientation()));
        });
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(machine.beamLength() > 4.5 && machine.beamLength() < 5.4 && machine.flight().equals(firstFlight.get()),
                "Moving cargo did not update the beam independently of the frozen flight target");
            level.removeBlock(power, false);
            helper.assertTrue(!level.getBlockState(root).getValue(AutomaticCargoMachineBlock.POWERED)
                && machine.flight().active(level.getGameTime()), "Cutting power did not switch the model during the final flight");
        });
        helper.runAtTickTime(duration, () -> helper.assertTrue(barrel.isEmpty(), "Cargo transferred before the flight ended"));
        helper.runAtTickTime(duration + 13, () -> {
            helper.assertTrue(repository.peekById(id).load().units() == 70 && barrel.getItem(0).getCount() == 64
                && repository.peekById(fartherId).load().units() == 12,
                "One configured group did not unload exactly one stack from the first hit");
            helper.assertTrue(machine.flight().startedTick() < 0 && machine.beamLength() == 0,
                "Unloader kept running after the powered-off flight landed");

            // Leave one place for bread. It must not split a 64-item group.
            barrel.setItem(0, new ItemStack(Items.BREAD, 63));
            for (int i = 1; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.STONE, 64));
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(machine.flight().startedTick() < 0, "Insufficient room began a partial unload");
        });
        helper.runAtTickTime(duration + 17, () -> {
            barrel.setItem(0, new ItemStack(Items.BREAD, 64));
            barrel.setItem(1, ItemStack.EMPTY);
            barrel.setItem(2, ItemStack.EMPTY);
        });
        helper.runAtTickTime(duration + 29, () -> {
            helper.assertTrue(machine.flight().active(level.getGameTime())
                && machine.flight().target().z > firstFlight.get().target().z + .6,
                "Held power did not acquire a fresh flight target after storage became available");
            level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAtTickTime(duration + 31, () ->
            helper.assertTrue(machine.beamLength() < 2 && machine.flight().active(level.getGameTime()),
                "A newly placed block did not immediately clip the beam during the flight"));
        helper.runAtTickTime(2 * duration + 29, () -> {
            helper.assertTrue(machine.flight().startedTick() < 0 && repository.peekById(id).load().units() == 70
                && barrel.getItem(1).isEmpty(), "Landing transferred cargo through a blocker");
            level.removeBlock(obstruction, false);
        });
        helper.runAtTickTime(3 * duration + 33, () ->
            helper.assertTrue(repository.peekById(id).load().units() == 6 && barrel.getItem(1).getCount() == 64
                && machine.flight().active(level.getGameTime()), "Powered unloader did not start the remainder cycle"));
        helper.runAtTickTime(4 * duration + 33, () -> {
            helper.assertTrue(!repository.peekById(id).hasCargo() && barrel.getItem(2).getCount() == 6
                && machine.flight().startedTick() < 0 && repository.peekById(fartherId).load().units() == 12,
                "Final short group failed or the empty near cargo stopped occluding the far cargo");
            CargoPhysicsAdapters.current().removeContainer(level, id, repository.peekById(id).physical());
            level.removeBlock(farther, false);
            level.removeBlock(AutomaticCargoMachineBlock.cradle(root, state), false);
            helper.assertTrue(level.getBlockState(root).isAir(), "Breaking the cradle left a powered controller behind");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 200, batch = "automatic_loading")
    public static void loaderMovesOnlyTheSelectedStackAfterTheFlight(GameTestHelper helper) {
        var level = helper.getLevel();
        var root = helper.absolutePos(new BlockPos(10, 1, 9));
        var block = ModBlocks.AUTOMATIC_CARGO_LOADER.get();
        var state = block.defaultBlockState();
        level.setBlock(root, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var machine = (AutomaticCargoMachineBlockEntity) level.getBlockEntity(root);
        helper.assertTrue(machine.getType() == ModBlockEntities.AUTOMATIC_CARGO_LOADER.get()
            && machine.isStructureValid(), "Loader did not create its own controller and cradle");
        var barrelPos = root.north(6);
        level.setBlock(barrelPos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        var barrel = (BarrelBlockEntity) level.getBlockEntity(barrelPos);
        helper.assertTrue(PlayerTradeLogisticsTestFixture.link(machine, barrel), "Could not wire loader storage");
        barrel.setItem(0, new ItemStack(Items.STONE, 12));
        barrel.setItem(1, new ItemStack(Items.BREAD, 64));
        barrel.setItem(2, new ItemStack(Items.BREAD, 20));

        var point = root.south(5);
        level.setBlock(point, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var definition = CargoDataReloadListener.INSTANCE.get()
            .container(ResourceLocation.parse("cargoverse:aui/atlas_sd_l")).orElseThrow();
        var repository = CargoInstanceRepository.get(level);
        long id = repository.allocateId();
        var physical = new CargoPhysicalState(level.dimension().location().toString(), "", "", -1, "", point, 1, 1, 1, 1);
        var equipment = new CargoContainerSnapshot(definition.displayName(), "", definition.template().toString(),
            definition.manufacturer().toString(), "L", 4, 70, definition.emptyMass(), List.of("solid"), List.of(), "", 0);
        repository.save(new CargoContainerInstance(id, UUID.randomUUID(), "loader-test", definition.id().toString(),
            equipment, CargoLoad.EMPTY, physical, "active", "", 0, 0, root));

        var power = root.east();
        helper.runAtTickTime(5, () -> {
            var bread = CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.parse("minecraft:bread")).orElseThrow().identity();
            var settings = new AutomaticCargoLoading.Settings(bread, true, 1);
            helper.assertTrue(AutomaticCargoLoading.Settings.read(settings.write()).equals(settings), "Loader settings did not round-trip");
            machine.configureLoading(settings);
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            var flight = machine.flight();
            long now = level.getGameTime();
            helper.assertTrue(flight.active(now) && !flight.collecting() && flight.sample(root.getCenter(), now).boxVisible()
                && machine.beamLength() > 3, "Powered loader did not send a carton towards the optical target");
            level.removeBlock(power, false);
            helper.assertTrue(machine.flight().equals(flight), "Cutting power stopped the flight before landing");
        });
        helper.runAtTickTime(CargoDroneFlight.DURATION, () ->
            helper.assertTrue(!repository.peekById(id).hasCargo() && barrel.getItem(1).getCount() == 64,
                "Loader moved stock before the flight ended"));
        helper.runAtTickTime(CargoDroneFlight.DURATION + 8, () -> {
            helper.assertTrue(machine.flight().startedTick() < 0 && machine.beamLength() == 0
                && repository.peekById(id).load().goodId().equals("minecraft:bread")
                && repository.peekById(id).load().units() == 64
                && barrel.getItem(0).getCount() == 12 && barrel.getItem(1).isEmpty() && barrel.getItem(2).getCount() == 20,
                "Loader did not transfer exactly one stack of the selected variant");
            barrel.setItem(2, new ItemStack(Items.BREAD, 5));
            helper.assertTrue(!AutomaticCargoLoading.transfer(level, root, id, machine.loadingSettings(), false),
                "Fixed-amount mode accepted stock that could not fill the last six spaces");
            barrel.setItem(2, new ItemStack(Items.BREAD, 20));
            helper.assertTrue(AutomaticCargoLoading.transfer(level, root, id, machine.loadingSettings(), true)
                && repository.peekById(id).load().units() == 70 && barrel.getItem(2).getCount() == 14,
                "Fixed-amount mode did not fill the final six spaces");
            helper.succeed();
        });
    }

    private static CargoContainerSnapshot snapshot(cn.or15.cargoverse.cargo.data.CargoContainerDefinition definition) {
        return new CargoContainerSnapshot(definition.displayName(), "", definition.template().toString(),
            definition.manufacturer().toString(), "S", 1, definition.capacity(), definition.emptyMass(),
            definition.allowedCargoClasses().stream().map(CargoClass::id).toList(), List.of(), "", 0);
    }
}
