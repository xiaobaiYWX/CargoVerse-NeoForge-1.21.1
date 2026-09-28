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
                                                            BlockPos triggerPos,
                                                            BlockPos terminalOffset) {
        if (level == null || offer == null || asset == null || asset.containerId() <= 0L || triggerPos == null)
            return CargoContainerSpawnResult.failure("Invalid empty container spawn request");
        ResourceLocation templateId = offer.container().template();
        Optional<StructureTemplate> optionalTemplate = level.getStructureManager().get(templateId);
        if (optionalTemplate.isEmpty())
            return CargoContainerSpawnResult.failure("Template not found: " + templateId);
        StructureTemplate template = optionalTemplate.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0)
            return CargoContainerSpawnResult.failure("Template has invalid size: " + templateId);

        BlockPos bottomCenter = triggerPos.offset(terminalOffset == null ? BlockPos.ZERO : terminalOffset);
        BlockPos origin = bottomCenter.offset(-size.getX() / 2, 0, -size.getZ() / 2);
        CargoSpawnAreaValidator.Result area = CargoSpawnAreaValidator.validate(
            level, origin, size);
        if (!area.clear()) {
            return CargoContainerSpawnResult.failure(area.failureCode());
        }
        if (!template.placeInWorld(level, origin, origin,
            new StructurePlaceSettings().setIgnoreEntities(true), level.random, Block.UPDATE_ALL))
            return CargoContainerSpawnResult.failure("Template placement failed: " + templateId);

        sanitizeTemplatePlacedBlocks(level, origin, size);
        resolveEmptyDecals(level, origin, size);
        List<BlockPos> placedBlocks = collectPlacedBlocks(level, origin, size);
        if (placedBlocks.isEmpty())
            return CargoContainerSpawnResult.failure("No cargo blocks found after placement: " + templateId);
        CargoMassPlaceholderHelper.MassAssignment mass = CargoMassPlaceholderHelper.assign(
            level, placedBlocks, offer.stats().emptyMass(), 0.0D);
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

        return CargoContainerSpawnResult.success(offer.container().id().toString(), templateId.toString(), origin,
            cargoBoxId, placedBlocks.size(), offer.displayName(), offer.cargoLevel(), mass.effectiveMass());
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

    private static void resolveEmptyDecals(ServerLevel level, BlockPos origin, Vec3i size) {
        for (int x = 0; x < size.getX(); x++) for (int y = 0; y < size.getY(); y++)
            for (int z = 0; z < size.getZ(); z++) {
                BlockPos pos = origin.offset(x, y, z);
                BlockState current = level.getBlockState(pos);
                BlockState resolved = CargoDecalMarkerResolver.resolve(current, CargoGood.NONE.id(), List.of());
                if (resolved != current) level.setBlock(pos, resolved, Block.UPDATE_ALL);
            }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
