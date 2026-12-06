package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModFluids;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class IndustrialLiquidsGameTests {
    private IndustrialLiquidsGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "industrial_liquids")
    public static void sustainedLiquidContactAppliesPeriodicEffectsWithoutResettingThem(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = helper.absolutePos(new BlockPos(4, 2, 4));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var resin = ModFluids.PROCESS_LIQUIDS.stream().filter(liquid -> liquid.id().equals("resin_liquid"))
            .findFirst().orElseThrow().flowing();
        var resinState = resin.getFlowing(3, false).createLegacyBlock();
        level.setBlockAndUpdate(position, resinState);
        player.setPos(position.getX() + 0.5, position.getY() + 0.9, position.getZ() + 0.5);
        resinState.entityInside(level, position, player);
        helper.assertTrue(!player.hasEffect(MobEffects.POISON), "Resin affected a player above its surface");

        player.setPos(position.getX() + 0.5, position.getY() + 0.05, position.getZ() + 0.5);
        for (int tick = 0; tick < 80; tick++) {
            resinState.entityInside(level, position, player);
            player.baseTick();
        }
        helper.assertTrue(player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.CONFUSION)
            && player.getHealth() < player.getMaxHealth(), "Resin did not sustain poison damage and nausea");

        player.removeAllEffects();
        player.setHealth(10);
        var nutrient = BuiltInRegistries.FLUID.get(ResourceLocation.parse("cargoverse:nutrient_solution"));
        var nutrientState = nutrient.defaultFluidState().createLegacyBlock();
        level.setBlockAndUpdate(position, nutrientState);
        for (int tick = 0; tick < 110; tick++) {
            nutrientState.entityInside(level, position, player);
            player.baseTick();
        }
        var regeneration = player.getEffect(MobEffects.REGENERATION);
        helper.assertTrue(regeneration != null && regeneration.getAmplifier() == 0 && player.getHealth() >= 12,
            "Sustained nutrient contact did not heal at Regeneration I");

        var sealant = ModBlocks.INDUSTRIAL_SEALANT.get().defaultBlockState();
        level.setBlockAndUpdate(position, sealant);
        var sealantFluid = sealant.getFluidState();
        var input = new Vec3(0, 0, 1);
        player.setDeltaMovement(Vec3.ZERO);
        sealantFluid.getFluidType().move(sealantFluid, player, input, 0);
        double speedWithoutSlowness = player.getDeltaMovement().horizontalDistance();
        sealant.entityInside(level, position, player);
        var slowness = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        helper.assertTrue(slowness != null && slowness.getAmplifier() == 2, "Sealant did not apply Slowness III");
        player.setDeltaMovement(Vec3.ZERO);
        sealantFluid.getFluidType().move(sealantFluid, player, input, 0);
        helper.assertTrue(player.getDeltaMovement().horizontalDistance() < speedWithoutSlowness,
            "Slowness did not reduce the player's movement in sealant");
        int remaining = slowness.getDuration();
        level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
        for (int tick = 0; tick <= remaining; tick++) player.baseTick();
        helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Slowness persisted after leaving sealant");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "industrial_liquids")
    public static void coolantBuildsAndClearsVanillaPowderSnowFreezing(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = helper.absolutePos(new BlockPos(4, 2, 4));
        var coolant = BuiltInRegistries.FLUID.get(ResourceLocation.parse("cargoverse:coolant"));
        var coolantState = coolant.defaultFluidState().createLegacyBlock();
        level.setBlockAndUpdate(position, coolantState);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(position.getX() + 0.5, position.getY() + 0.05, position.getZ() + 0.5);
        player.setNoGravity(true);
        for (int tick = 0; tick < 10; tick++) {
            player.baseTick();
            coolantState.entityInside(level, position, player);
            player.aiStep();
        }
        int frozen = player.getTicksFrozen();
        helper.assertTrue(player.isFreezing() && frozen > 0, "Coolant did not advance the vanilla freezing clock");
        level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
        player.baseTick();
        player.aiStep();
        helper.assertTrue(player.getTicksFrozen() < frozen, "Vanilla thawing did not resume after leaving coolant");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "industrial_liquids")
    public static void processLiquidsPlaceAndReturnTheMatchingBucket(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = helper.absolutePos(new BlockPos(4, 2, 4));
        for (var liquid : ModFluids.PROCESS_LIQUIDS) {
            var bucket = liquid.bucket();
            var source = liquid.source();
            helper.assertTrue(source.getBucket() == bucket && source.isSame(liquid.flowing())
                && liquid.flowing().getSource() == source, "Incorrect fluid pair for " + liquid.id());
            helper.assertTrue(bucket.emptyContents(null, level, position, null, new ItemStack(bucket)),
                "Bucket could not place " + liquid.id());
            var block = level.getBlockState(position);
            helper.assertTrue(block.getFluidState().is(source) && block.getFluidState().isSource()
                && BuiltInRegistries.BLOCK.getKey(block.getBlock()).getPath().equals(liquid.id()),
                "Bucket placed an unexpected source for " + liquid.id());
            helper.assertTrue(block.getBlock() instanceof LiquidBlock, "Missing liquid block for " + liquid.id());
            var pickedUp = ((LiquidBlock) block.getBlock()).pickupBlock(null, level, position, block);
            helper.assertTrue(pickedUp.is(bucket) && level.getFluidState(position).isEmpty(),
                "Could not recover " + liquid.id());
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 50, batch = "industrial_sealant")
    public static void sealantFlowsAtLavaSpeedAllowsDrowningAndDoesNotBurnOrEmitLight(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(4, 2, 4));
        for (BlockPos floor : BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, -1, 2))) {
            level.setBlock(floor, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        var bucket = ModItems.INDUSTRIAL_SEALANT_BUCKET.get();
        helper.assertTrue(bucket.emptyContents(null, level, center, null, new ItemStack(bucket)),
            "The bucket could not place the sealant");
        var source = ModFluids.INDUSTRIAL_SEALANT.get();
        helper.assertTrue(level.getFluidState(center).is(source) && level.getFluidState(center).isSource(),
            "The bucket did not place a sealant source");
        helper.assertTrue(source.getTickDelay(level) == Fluids.LAVA.getTickDelay(level)
            && source.getDropOff(level) == ((LavaFluid) Fluids.LAVA).getDropOff(level),
            "Sealant differs from lava spread parameters");
        helper.assertTrue(level.getBlockState(center).getLightEmission(level, center) == 0
            && source.getFluidType().getLightLevel() == 0, "Sealant emitted light");

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(center.getX() + 0.5, center.getY() + 0.05, center.getZ() + 0.5);
        float health = player.getHealth();
        player.baseTick();
        player.baseTick();
        helper.assertTrue(player.isInFluidType(source.getFluidType()), "The test player was outside the sealant");
        helper.assertTrue(!player.isInLava() && !player.isOnFire() && player.getHealth() == health,
            "Sealant contact ignited or damaged the player");

        var upper = center.above();
        level.setBlockAndUpdate(upper, source.defaultFluidState().createLegacyBlock());
        player.setAirSupply(30);
        player.baseTick();
        helper.assertTrue(player.getAirSupply() < 30 && player.getHealth() == health,
            "A submerged player did not consume air normally");
        player.setAirSupply(-19);
        player.baseTick();
        helper.assertTrue(player.getHealth() < health && !player.isOnFire(),
            "A submerged player should take drowning damage without igniting");
        level.setBlockAndUpdate(upper, Blocks.AIR.defaultBlockState());

        helper.succeedWhen(() -> {
            var neighbor = level.getFluidState(center.east());
            helper.assertTrue(neighbor.is(ModFluids.FLOWING_INDUSTRIAL_SEALANT.get()) && !neighbor.isSource(),
                "Sealant has not yet flowed onto the neighboring block");
            helper.assertTrue(neighbor.getAmount() == 8 - source.getDropOff(level), "Unexpected flowing sealant level");
            helper.assertTrue(level.getBlockState(center.east()).getLightEmission(level, center.east()) == 0,
                "Flowing sealant emitted light");
            var pickedUp = ModBlocks.INDUSTRIAL_SEALANT.get().pickupBlock(null, level, center, level.getBlockState(center));
            helper.assertTrue(pickedUp.is(bucket) && level.getFluidState(center).isEmpty(),
                "An empty bucket could not collect the sealant source");
        });
    }
}
