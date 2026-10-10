package cn.or15.cargoverse.ship;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoDecalMarkerResolver;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.physics.CargoMassPlaceholderHelper;
import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.trade.CargoContainerOfferService;
import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Places a new, owned, empty container from the refactored container definition. */
public final class CargoContainerSpawner {
    private static final ResourceLocation REDSTONE_MAGNET_ID = ResourceLocation.parse("createpropulsion:redstone_magnet");

    private CargoContainerSpawner() {}

    public static CargoContainerSpawnResult spawn(ServerLevel level,
                                                   CargoContainerOfferService.Offer offer,
                                                   CargoContainerInstance asset,
                                                   BlockPos bottomCenter) {
        if (level == null || offer == null || asset == null || asset.containerId() <= 0L || bottomCenter == null)
            return CargoContainerSpawnResult.failure("Invalid empty container spawn request");
        return spawnResolved(level, asset, bottomCenter, offer.container().template(),
            CargoGood.NONE.id(), List.of(), offer.container().id().toString(),
            offer.displayName(), offer.cargoLevel());
    }

    public static CargoContainerSpawnResult spawnSpecial(ServerLevel level,
                                                          CargoContainerInstance asset,
                                                          BlockPos bottomCenter,
                                                          ResourceLocation templateId,
                                                          String cargoClassId,
                                                          List<String> affixIds) {
        String goodId = "cargoverse:" + safe(cargoClassId)
            + "/special_order";
        return spawnResolved(level, asset, bottomCenter, templateId, goodId,
            affixIds, asset.containerDefinitionId(),
            asset.container().displayName(), "SP");
    }

    private static CargoContainerSpawnResult spawnResolved(ServerLevel level,
                                                             CargoContainerInstance asset,
                                                             BlockPos bottomCenter,
                                                             ResourceLocation templateId,
                                                             String cargoGoodId,
                                                             List<String> affixIds,
                                                             String definitionId,
                                                             String displayName,
                                                             String sizeClass) {
        if (level == null || asset == null || asset.containerId() <= 0L
            || bottomCenter == null || templateId == null) {
            return CargoContainerSpawnResult.failure("Invalid container spawn request");
        }
        Optional<StructureTemplate> optionalTemplate = level.getStructureManager().get(templateId);
        if (optionalTemplate.isEmpty())
            return CargoContainerSpawnResult.failure("Template not found: " + templateId);
        StructureTemplate template = optionalTemplate.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0)
            return CargoContainerSpawnResult.failure("Template has invalid size: " + templateId);

        CargoSpawnAreaValidator.BlockVolume volume =
            CargoSpawnAreaValidator.templateVolume(bottomCenter, size);
        BlockPos origin = volume.origin();
        CargoSpawnAreaValidator.Result area =
            CargoSpawnAreaValidator.validate(level, origin, volume.size());
        if (!area.clear()) {
            return CargoContainerSpawnResult.failure(area.failureCode());
        }
        if (!template.placeInWorld(level, origin, origin,
            new StructurePlaceSettings().setIgnoreEntities(true), level.random, Block.UPDATE_ALL))
            return CargoContainerSpawnResult.failure("Template placement failed: " + templateId);

        sanitizeTemplatePlacedBlocks(level, origin, size);
        resolveDecals(level, origin, size, cargoGoodId, affixIds);
        List<BlockPos> placedBlocks = collectPlacedBlocks(level, origin, size);
        if (placedBlocks.isEmpty())
            return CargoContainerSpawnResult.failure("No cargo blocks found after placement: " + templateId);
        CargoMassPlaceholderHelper.MassAssignment mass = CargoMassPlaceholderHelper.assign(
            level, placedBlocks, asset.container().emptyMass(), 0.0D);
        CargoContainerInstance resolvedAsset = asset.withContainer(
            asset.container().withEmptyMass(mass.containerMass()));

        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoPhysicalState entry = new CargoPhysicalState(
            level.dimension().location().toString(), "", "", 0, templateId.toString(), origin.immutable(),
            size.getX(), size.getY(), size.getZ(), placedBlocks.size());
        long cargoBoxId = asset.containerId();
        CargoPhysicsAdapter.AssemblyResult physics = CargoPhysicsAdapters.current().assembleContainer(
            level, cargoBoxId, entry, placedBlocks);
        if (physics.assembled()) entry = entry.withPhysics(physics.provider(), physics.physicsId(), physics.runtimeId());
        repository.save(resolvedAsset.withPhysical(entry));

        return CargoContainerSpawnResult.success(definitionId, templateId.toString(), origin,
            cargoBoxId, placedBlocks.size(), displayName, sizeClass, mass.effectiveMass());
    }

    private static List<BlockPos> collectPlacedBlocks(ServerLevel level, BlockPos origin, Vec3i size) {
        List<BlockPos> positions = new ArrayList<>();
        for (int x = 0; x < size.getX(); x++) for (int y = 0; y < size.getY(); y++)
            for (int z = 0; z < size.getZ(); z++) {
                BlockPos pos = origin.offset(x, y, z);
                if (!level.getBlockState(pos).isAir()) positions.add(pos.immutable());
            }
        return positions;
    }

    private static void sanitizeTemplatePlacedBlocks(ServerLevel level, BlockPos origin, Vec3i size) {
        for (int x = 0; x < size.getX(); x++) for (int y = 0; y < size.getY(); y++)
            for (int z = 0; z < size.getZ(); z++) {
                BlockPos pos = origin.offset(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (!state.isAir() && REDSTONE_MAGNET_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                }
            }
    }

    private static void resolveDecals(ServerLevel level, BlockPos origin, Vec3i size,
                                      String cargoGoodId, List<String> affixIds) {
        for (int x = 0; x < size.getX(); x++) for (int y = 0; y < size.getY(); y++)
            for (int z = 0; z < size.getZ(); z++) {
                BlockPos pos = origin.offset(x, y, z);
                BlockState current = level.getBlockState(pos);
                BlockState resolved = CargoDecalMarkerResolver.resolve(current,
                    cargoGoodId, affixIds);
                if (resolved != current) level.setBlock(pos, resolved, Block.UPDATE_ALL);
            }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
