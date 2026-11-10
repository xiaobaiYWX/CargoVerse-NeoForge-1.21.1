package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.block.NavigationGuideBlock;
import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Live Create networks: sign changes, dead zone, input loss and absence of extra capacity. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class NavigationGuideGameTests {
    private static final BlockPos GUIDE = new BlockPos(4, 2, 4);

    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void independentMapDestinationValidatesReachAndDoesNotChangeHandbook(GameTestHelper helper) {
        var level = helper.getLevel();
        var dimension = level.dimension().location();
        var pos = helper.absolutePos(GUIDE);
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState());
        helper.setBlock(GUIDE.east(2), ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState());
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        NavigationGuideBlockEntity other = helper.getBlockEntity(GUIDE.east(2));
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
            java.util.UUID.randomUUID(), "GuideMap"));
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, 2));
        var handbook = new NavigationTarget(dimension, pos.west(100), "Handbook");
        PlayerNavigationService.select(player, handbook);
        var target = new NavigationTarget(dimension, pos.east(100), "Independent guide");
        helper.assertTrue(NavigationGuideConfiguration.setDestination(player, dimension, pos, target),
            "Nearby empty-handed map edit failed");
        helper.assertTrue(target.equals(guide.destination()) && other.destination() == null,
            "Map edit leaked into another instrument");
        helper.assertTrue(handbook.equals(PlayerNavigationService.target(level, player.getUUID())),
            "Instrument map changed personal navigation");
        var restored = new NavigationGuideBlockEntity(pos, guide.getBlockState());
        restored.loadWithComponents(guide.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(target.equals(restored.destination()), "Independent target did not persist");
        var otherDimension = net.minecraft.resources.ResourceLocation.parse("minecraft:the_nether");
        helper.assertTrue(!NavigationGuideConfiguration.setDestination(player, otherDimension, pos, null)
            && !NavigationGuideConfiguration.setDestination(player, dimension, pos,
                new NavigationTarget(otherDimension, pos, "wrong dimension"))
            && !NavigationGuideConfiguration.setDestination(player, dimension, pos,
                new NavigationTarget(dimension, new BlockPos(31_000_000, 80, 0), "out of bounds"))
            && !NavigationGuideConfiguration.setDestination(player, dimension, pos.above(3), target),
            "Invalid destination edit was accepted");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        helper.assertTrue(!NavigationGuideConfiguration.setDestination(player, dimension, pos, null),
            "Spectator cleared an instrument");
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, 100));
        helper.assertTrue(!NavigationGuideConfiguration.setDestination(player, dimension, pos, null)
            && target.equals(guide.destination()), "Remote player cleared the destination");
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, 2));
        helper.assertTrue(NavigationGuideConfiguration.setDestination(player, dimension, pos, null)
            && guide.destination() == null, "Nearby map clear failed");
        helper.assertTrue(handbook.equals(PlayerNavigationService.target(level, player.getUUID())),
            "Map clear erased the handbook selection");
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(8, 0, 0));
        helper.assertTrue(NavigationGuideConfiguration.accessibleGuide(player, dimension, pos) == guide,
            "The eight-block access boundary was excluded");
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(8.01, 0, 0));
        helper.assertTrue(NavigationGuideConfiguration.accessibleGuide(player, dimension, pos) == null,
            "Access was allowed beyond the boundary");
        var unloadedPos = pos.offset(16000, 0, 16000);
        int chunkX = net.minecraft.core.SectionPos.blockToSectionCoord(unloadedPos.getX());
        int chunkZ = net.minecraft.core.SectionPos.blockToSectionCoord(unloadedPos.getZ());
        helper.assertTrue(!level.hasChunk(chunkX, chunkZ), "Expected an unloaded test location");
        helper.assertTrue(NavigationGuideConfiguration.accessibleGuide(player, dimension, unloadedPos) == null
            && !level.hasChunk(chunkX, chunkZ), "Access checking force-loaded a chunk");
        PlayerNavigationService.select(player, null);
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 160)
    public static void passiveGuideChangesFourOutputsAndStops(GameTestHelper helper) {
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState()
            .setValue(NavigationGuideBlock.HORIZONTAL_FACING, Direction.NORTH));
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        helper.setBlock(GUIDE.below(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL)
            helper.setBlock(GUIDE.relative(side), AllBlocks.COGWHEEL.get().defaultBlockState()
                .setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        var dimension = helper.getLevel().dimension().location();
        BlockPos center = helper.absolutePos(GUIDE);
        guide.setDestination(new NavigationTarget(dimension, center.east(100)));
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(guide.getSpeed() != 0, "Bottom motor did not power the guide");
            helper.assertTrue(guide.calculateStressApplied() == 0 && guide.calculateAddedStressCapacity() == 0,
                "Guide created stress impact or free capacity");
            outputs(helper, -Math.abs(guide.getSpeed()));
            guide.setDestination(new NavigationTarget(dimension, center.west(100)));
        });
        helper.runAtTickTime(30, () -> {
            outputs(helper, Math.abs(guide.getSpeed()));
            CreativeMotorBlockEntity motor = helper.getBlockEntity(GUIDE.below());
            motor.generatedSpeed.setValue(-64);
        });
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(guide.getSpeed() < 0, "Motor reversal did not reach bottom input");
            outputs(helper, Math.abs(guide.getSpeed()));
            guide.setDestination(new NavigationTarget(dimension, center.south(100)));
        });
        helper.runAtTickTime(60, () -> {
            outputs(helper, -guide.getSpeed());
            guide.setDestination(new NavigationTarget(dimension, center.north(100).east(2)));
        });
        helper.runAtTickTime(75, () -> {
            outputs(helper, 0);
            guide.setDestination(new NavigationTarget(dimension, center.east(100)));
        });
        helper.runAtTickTime(90, () -> {
            outputs(helper, -Math.abs(guide.getSpeed()));
            guide.setDestination(null);
        });
        helper.runAtTickTime(105, () -> {
            outputs(helper, 0);
            guide.setDestination(new NavigationTarget(dimension, center.east(100)));
        });
        helper.runAtTickTime(120, () -> {
            outputs(helper, -Math.abs(guide.getSpeed()));
            helper.setBlock(GUIDE.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
        helper.runAtTickTime(135, () -> {
            helper.assertTrue(guide.getSpeed() == 0, "Input removal retained speed");
            outputs(helper, 0);
            guide.setDestination(null);
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 50)
    public static void guideRejectsSideAndTopInput(GameTestHelper helper) {
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState());
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        var player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(
            java.util.UUID.randomUUID(), "GuidePorts"));
        var target = new NavigationTarget(helper.getLevel().dimension().location(),
            helper.absolutePos(GUIDE).east(100));
        PlayerNavigationService.select(player, target);
        guide.setDestination(target);
        // A powered horizontal gear must not become an alternative input.
        helper.setBlock(GUIDE.east(), AllBlocks.COGWHEEL.get().defaultBlockState()
            .setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        helper.setBlock(GUIDE.east().below(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        helper.setBlock(GUIDE.above(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(guide.getSpeed() == 0 && !guide.hasSource(),
                "Side/top incorrectly powered the bottom-input-only guide");
            helper.assertTrue(target.equals(PlayerNavigationService.target(helper.getLevel(), player.getUUID())),
                "The placer's session target was lost");
            helper.assertTrue(PlayerNavigationService.target(helper.getLevel(), java.util.UUID.randomUUID()) == null,
                "A different player inherited the target");
            PlayerNavigationService.select(player, new NavigationTarget(
                net.minecraft.resources.ResourceLocation.parse("minecraft:the_nether"), BlockPos.ZERO));
            helper.assertTrue(target.equals(PlayerNavigationService.target(helper.getLevel(), player.getUUID())),
                "Cross-dimension target was accepted");
            PlayerNavigationService.select(player, null);
            helper.succeed();
        });
    }

    private static void outputs(GameTestHelper helper, float expected) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            KineticBlockEntity cog = helper.getBlockEntity(GUIDE.relative(side));
            helper.assertTrue(Math.abs(cog.getSpeed() - expected) < 0.001,
                "Unexpected " + side + " output: " + cog.getSpeed());
        }
    }

    @GameTest(template = "rail_empty", timeoutTicks = 60)
    public static void bottomInputHonorsCreateClutch(GameTestHelper helper) {
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState());
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        guide.setDestination(new NavigationTarget(helper.getLevel().dimension().location(),
            helper.absolutePos(GUIDE).east(100)));
        var clutch = AllBlocks.CLUTCH.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y)
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, true);
        helper.setBlock(GUIDE.below(), clutch);
        helper.setBlock(GUIDE.below(2), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        helper.setBlock(GUIDE.below().west(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL)
            helper.setBlock(GUIDE.relative(side), AllBlocks.COGWHEEL.get().defaultBlockState()
                .setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(helper.getBlockState(GUIDE.below()).getValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED),
                "Clutch fixture lost its redstone signal");
            helper.assertTrue(guide.getSpeed() == 0, "Guide bypassed the input clutch");
            outputs(helper, 0);
            helper.setBlock(GUIDE.below().west(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
        helper.runAtTickTime(35, () -> {
            helper.assertTrue(guide.getSpeed() != 0, "Released clutch did not restore input");
            outputs(helper, -Math.abs(guide.getSpeed()));
            guide.setDestination(null);
            helper.succeed();
        });
    }
    private NavigationGuideGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 100)
    public static void cachedSourceIndexFollowsLiveDownstreamAddRemoveAndReplacement(GameTestHelper helper) {
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState()
            .setValue(NavigationGuideBlock.HORIZONTAL_FACING, Direction.NORTH));
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        helper.setBlock(GUIDE.below(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL) helper.setBlock(GUIDE.relative(side),
            AllBlocks.COGWHEEL.get().defaultBlockState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        guide.setPidSettings(new NavigationPidSettings(0.05, 0.01, 0, 0.5));
        guide.setDestination(new NavigationTarget(helper.getLevel().dimension().location(),
            helper.absolutePos(GUIDE).north(1000).east(100)));
        var shaftState = AllBlocks.SHAFT.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y);
        BlockPos oldChild = GUIDE.east().above();
        BlockPos newChild = GUIDE.west().above();
        helper.runAtTickTime(20, () -> helper.setBlock(oldChild, shaftState));
        helper.runAtTickTime(35, () -> {
            KineticBlockEntity shaft = helper.getBlockEntity(oldChild);
            helper.assertTrue(Math.abs(shaft.getSpeed() + guide.outputSpeed()) < 0.001,
                "New downstream branch was not included in cached speed updates");
            helper.setBlock(oldChild, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            helper.setBlock(newChild, shaftState);
        });
        helper.runAtTickTime(55, () -> {
            KineticBlockEntity shaft = helper.getBlockEntity(newChild);
            helper.assertTrue(Math.abs(shaft.getSpeed() + guide.outputSpeed()) < 0.001,
                "Equal-size network replacement retained a stale subtree");
            outputs(helper, -guide.outputSpeed());
            helper.setBlock(GUIDE.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
        helper.runAtTickTime(75, () -> {
            KineticBlockEntity shaft = helper.getBlockEntity(newChild);
            helper.assertTrue(shaft.getSpeed() == 0, "Source loss left a cached branch rotating");
            outputs(helper, 0);
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 90)
    public static void pidSettingsPersistValidateAndDriveTheWholeOutputNetwork(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(GUIDE);
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState()
            .setValue(NavigationGuideBlock.HORIZONTAL_FACING, Direction.NORTH));
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        helper.setBlock(GUIDE.below(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL) helper.setBlock(GUIDE.relative(side),
            AllBlocks.COGWHEEL.get().defaultBlockState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        var target = new NavigationTarget(level.dimension().location(), pos.north(1000).east(100));
        guide.setDestination(target);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
            java.util.UUID.randomUUID(), "GuidePid"));
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, 2));
        helper.runAtTickTime(15, () -> {
            outputs(helper, -NavigationGuideOutputSpeed.quantize(Math.abs(guide.getSpeed())
                * (float) (0.05 * Math.toDegrees(Math.atan2(100, 1000))), guide.getSpeed()));
            var packet = new cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket(
                level.dimension().location(), pos, 0.1, 0, 0, 0.5);
            helper.assertTrue(cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket.apply(player, packet),
                "Nearby configuration update was rejected");
            var restored = new NavigationGuideBlockEntity(pos, guide.getBlockState());
            restored.loadWithComponents(guide.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            helper.assertTrue(restored.pidSettings().equals(guide.pidSettings()) && target.equals(restored.destination()),
                "Settings/destination did not persist independently of runtime PID history");
            for (var invalid : java.util.List.of(
                new cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket(level.dimension().location(), pos, 0.1, 0, 0, 0.49),
                new cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket(level.dimension().location(), pos, Double.NaN, 0, 0, 1),
                new cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket(
                    net.minecraft.resources.ResourceLocation.parse("minecraft:the_nether"), pos, 0.1, 0, 0, 1))) {
                helper.assertTrue(!cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket.apply(player, invalid),
                    "Invalid configuration update was accepted");
            }
            player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, 100));
            helper.assertTrue(!cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket.apply(player, packet),
                "Remote player changed configuration outside physical reach");
        });
        helper.runAtTickTime(30, () -> {
            outputs(helper, -NavigationGuideOutputSpeed.quantize(Math.abs(guide.getSpeed())
                * (float) (0.1 * Math.toDegrees(Math.atan2(100, 1000))), guide.getSpeed()));
            guide.setPidSettings(new NavigationPidSettings(0.1, 0, 0, 6));
        });
        helper.runAtTickTime(45, () -> {
            outputs(helper, 0);
            guide.setPidSettings(new NavigationPidSettings(0, 0.01, 0, 0.5));
        });
        helper.runAtTickTime(50, () -> {
            // Integral continues internally while demand is below the first integer RPM step.
            helper.assertTrue(guide.outputSpeed() >= 0 && guide.outputSpeed() == Math.rint(guide.outputSpeed()),
                "Integral-only output did not respect integer RPM quantization");
            outputs(helper, -guide.outputSpeed());
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(guide.outputSpeed() > Math.abs(guide.getSpeed()) * 0.02,
                "Integral output did not increase with time");
            outputs(helper, -guide.outputSpeed());
            guide.setDestination(null);
        });
        helper.runAtTickTime(75, () -> { outputs(helper, 0); helper.succeed(); });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 190)
    public static void continuousPidStepsUpdateDescendantsWithoutFlickerOrChangingInputBranch(GameTestHelper helper) {
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState()
            .setValue(NavigationGuideBlock.HORIZONTAL_FACING, Direction.NORTH));
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        var cogState = AllBlocks.COGWHEEL.get().defaultBlockState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y);
        var shaftState = AllBlocks.SHAFT.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y);
        helper.setBlock(GUIDE.below(), shaftState);
        helper.setBlock(GUIDE.below(2), cogState);
        helper.setBlock(GUIDE.below(3), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL) helper.setBlock(GUIDE.relative(side), cogState);
        // Leave a full block gap from the output cog; this branch must not feed it from below.
        BlockPos unrelated = GUIDE.below(2).west();
        helper.setBlock(unrelated, cogState);
        BlockPos descendant = GUIDE.east().above();
        helper.setBlock(descendant, AllBlocks.SHAFT.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        var dimension = helper.getLevel().dimension().location();
        BlockPos center = helper.absolutePos(GUIDE);
        guide.setDestination(new NavigationTarget(dimension, center.north(1000).east(200)));
        for (int step = 0; step < 50; step++) {
            int progress = step < 25 ? step : 49 - step;
            int east = (int) Math.round(25.0D + 152.0D * progress / 24.0D);
            int tick = 10 + step * 3;
            helper.runAtTickTime(tick, () -> guide.setDestination(
                new NavigationTarget(dimension, center.north(1000).east(east))));
            helper.runAtTickTime(tick + 2, () -> {
                helper.assertTrue(helper.getBlockState(GUIDE).is(ModBlocks.NAVIGATION_GUIDE.get()),
                    "Continuous ramp destroyed the guide");
                float expected = -NavigationGuideOutputSpeed.quantize(new NavigationPidController().outputSpeed(
                    Math.abs(guide.getSpeed()), true, Math.toDegrees(Math.atan2(east, 1000.0D)),
                    0.05D, guide.pidSettings()), guide.getSpeed());
                helper.assertTrue(guide.getSpeed() != 0, "Ramp changed bottom input speed");
                outputs(helper, expected);
                KineticBlockEntity shaft = helper.getBlockEntity(descendant);
                helper.assertTrue(Math.abs(shaft.getSpeed() - expected) < 0.001,
                    "Ramp did not reach downstream shaft: " + shaft.getSpeed() + " expected " + expected);
                KineticBlockEntity branch = helper.getBlockEntity(unrelated);
                helper.assertTrue(branch.getSpeed() == -guide.getSpeed(),
                    "Ramp changed an unrelated input branch");
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    KineticBlockEntity cog = helper.getBlockEntity(GUIDE.relative(side));
                    helper.assertTrue(cog.getFlickerScore() < 50,
                        "Same-direction ramp was counted as repeated stops/starts");
                }
            });
        }
        helper.runAtTickTime(164, () -> {
            outputs(helper, 0);
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 160)
    public static void nonzeroPidStepsNeverDropOutputSpeedOrSourceBetweenUpdates(GameTestHelper helper) {
        helper.setBlock(GUIDE, ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState()
            .setValue(NavigationGuideBlock.HORIZONTAL_FACING, Direction.NORTH));
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        helper.setBlock(GUIDE.below(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(DirectionalKineticBlock.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(GUIDE.relative(side), AllBlocks.COGWHEEL.get().defaultBlockState()
                .setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        }
        var dimension = helper.getLevel().dimension().location();
        BlockPos center = helper.absolutePos(GUIDE);
        guide.setDestination(new NavigationTarget(dimension, center.north(10000).east(300)));
        for (int step = 0; step < 120; step++) {
            int east = 275 + (step % 60 < 30 ? step % 30 : 29 - step % 30) * 40;
            helper.runAtTickTime(10 + step, () -> {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    KineticBlockEntity cog = helper.getBlockEntity(GUIDE.relative(side));
                    helper.assertTrue(cog.getSpeed() < 0 && cog.hasSource(),
                        "A nonzero same-direction ramp temporarily stopped/disconnected " + side);
                }
                guide.setDestination(new NavigationTarget(dimension, center.north(10000).east(east)));
            });
        }
        helper.runAtTickTime(132, helper::succeed);
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void handbookCopiesDestinationRightClickOpensMapAndSneakingConfigures(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(GUIDE);
        var state = ModBlocks.NAVIGATION_GUIDE.get().defaultBlockState();
        helper.setBlock(GUIDE, state);
        NavigationGuideBlockEntity guide = helper.getBlockEntity(GUIDE);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
            java.util.UUID.randomUUID(), "GuideHandbook"));
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, 2));
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var handbook = new net.minecraft.world.item.ItemStack(cn.or15.cargoverse.registry.ModItems.PLAYER_SHIPPING_PROFILE.get());
        player.setItemInHand(hand, handbook);
        var hit = new net.minecraft.world.phys.BlockHitResult(
            net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var target = new NavigationTarget(level.dimension().location(), pos.east(100), "云港集配站");
        PlayerNavigationService.select(player, target);
        var result = state.useItemOn(handbook, level, player, hand, hit);
        helper.assertTrue(result.consumesAction() && target.equals(guide.destination()),
            "Handbook click did not copy the player's named destination");
        helper.assertTrue(guide.destinationName().getString().equals(target.name()),
            "The instrument did not receive the destination name");

        PlayerNavigationService.select(player, new NavigationTarget(level.dimension().location(), pos.west(50), "新目标"));
        helper.assertTrue(target.equals(guide.destination()), "Guide still follows live player navigation");
        PlayerNavigationService.select(player, null);
        state.useItemOn(handbook, level, player, hand, hit);
        helper.assertTrue(target.equals(guide.destination()), "Empty handbook selection erased the guide");

        var restored = new NavigationGuideBlockEntity(pos, state);
        restored.loadWithComponents(guide.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(target.equals(restored.destination()), "Guide destination/name did not survive NBT restore");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        state.useWithoutItem(level, player, hit);
        helper.assertTrue(target.equals(guide.destination()), "Map click erased the destination");
        player.setShiftKeyDown(true);
        state.useWithoutItem(level, player, hit);
        helper.assertTrue(target.equals(guide.destination()), "PID settings click erased the destination");

        // Sneaking with a held handbook opens settings, not copying/clearing (vanilla sneak bypass).
        guide.setDestination(target);
        player.setItemInHand(hand, handbook);
        var sneakEvent = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
            player, hand, pos, hit);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(sneakEvent);
        helper.assertTrue(sneakEvent.isCanceled() && target.equals(guide.destination()),
            "Held-item settings click changed the destination");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);

        // Off-hand handbook is usable and must not be preempted by empty-main-hand clearing.
        player.setShiftKeyDown(false);
        PlayerNavigationService.select(player, target);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, handbook);
        state.useWithoutItem(level, player, hit);
        state.useItemOn(handbook, level, player, net.minecraft.world.InteractionHand.OFF_HAND, hit);
        helper.assertTrue(target.equals(guide.destination()), "Off-hand handbook did not set the destination");
        PlayerNavigationService.select(player, null);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(target.equals(guide.destination()), "Guide lost copied destination after player session ended");
            helper.succeed();
        });
    }
}
