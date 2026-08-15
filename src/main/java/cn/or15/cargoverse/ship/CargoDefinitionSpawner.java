package cn.or15.cargoverse.ship;

import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoBoxSavedData;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoDefinition;
import cn.or15.cargoverse.cargo.CargoDefinitionReloadListener;
import cn.or15.cargoverse.cargo.CargoDecalMarkerResolver;
import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.physics.CargoMassPlaceholderHelper;
import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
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

public final class CargoDefinitionSpawner {
    private static final ResourceLocation REDSTONE_MAGNET_ID = ResourceLocation.parse("createpropulsion:redstone_magnet");

    private CargoDefinitionSpawner() {
    }

    public static SpawnResult spawn(ServerLevel level,
                                    String cargoDefinitionId,
                                    BlockPos triggerPos,
                                    String customName,
                                    String cargoTypeOverride) {
        return spawn(level, cargoDefinitionId, triggerPos, customName, cargoTypeOverride, "", "", "", BlockPos.ZERO);
    }

    public static SpawnResult spawn(ServerLevel level,
                                    String cargoDefinitionId,
                                    BlockPos triggerPos,
                                    String customName,
                                    String cargoTypeOverride,
                                    String runtimeId,
                                    String ownerId,
                                    String affixIdsRaw,
                                    BlockPos terminalOffset) {
        if (level == null) {
            return SpawnResult.failure("Level is null");
        }
        if (cargoDefinitionId == null || cargoDefinitionId.isBlank()) {
            return SpawnResult.failure("Cargo definition id is empty");
        }
        if (triggerPos == null) {
            return SpawnResult.failure("Trigger position is null");
        }

        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
        if (definition == null) {
            return SpawnResult.failure("Cargo definition not found: " + cargoDefinitionId);
        }

        String resolvedCargoType = normalize(cargoTypeOverride);
        if (resolvedCargoType.isBlank()) resolvedCargoType = definition.cargoType();
        resolvedCargoType = CargoType.normalize(resolvedCargoType);

        ResourceLocation templateId = definition.template(resolvedCargoType);
        if (templateId == null) {
            return SpawnResult.failure("Invalid template id: " + cargoDefinitionId);
        }

        Optional<StructureTemplate> optionalTemplate = level.getStructureManager().get(templateId);
        if (optionalTemplate.isEmpty()) {
            return SpawnResult.failure("Template not found: " + templateId + " (expected data/" + templateId.getNamespace() + "/structure/" + templateId.getPath() + ".nbt)");
        }

        StructureTemplate template = optionalTemplate.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return SpawnResult.failure("Template has invalid size: " + templateId);
        }

        BlockPos bottomCenter = triggerPos.offset(terminalOffset == null ? BlockPos.ZERO : terminalOffset);
        BlockPos origin = bottomCenterOrigin(bottomCenter, size);
        if (CargoPhysicsAdapters.current().hasPhysicsStructureInArea(level, origin, size)) {
            return SpawnResult.failure("Cargo spawn area is occupied by a physics structure");
        }

        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);

        List<String> resolvedAffixes = CargoAffixHelper.parseAffixIds(affixIdsRaw);

        boolean placed = template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_ALL);
        if (!placed) {
            return SpawnResult.failure("Template placement failed: " + templateId);
        }

        sanitizeTemplatePlacedBlocks(level, origin, size);
        resolveDecalMarkers(level, origin, size, resolvedCargoType, resolvedAffixes);

        List<BlockPos> placedBlocks = collectPlacedBlocks(level, origin, size);
        int blockCount = placedBlocks.size();
        if (blockCount <= 0) {
            return SpawnResult.failure("No cargo blocks found after placement: " + templateId);
        }

        double configuredMass = definition.variant(resolvedCargoType).mass();
        CargoMassPlaceholderHelper.MassAssignment massAssignment =
            CargoMassPlaceholderHelper.assign(level, placedBlocks, configuredMass);

        String resolvedName = normalize(customName);
        if (resolvedName.isBlank()) {
            resolvedName = definition.displayName();
        }

        CargoInstanceRepository cargoRepository = CargoInstanceRepository.get(level);
        long cargoBoxId;
        {
            CargoBoxSavedData.CargoBoxEntry entry = new CargoBoxSavedData.CargoBoxEntry(
                normalize(runtimeId),
                normalize(ownerId),
                definition.id().toString(),
                resolvedName,
                CargoType.normalize(resolvedCargoType),
                definition.cargoLevel(),
                CargoAffixHelper.serializeAffixIds(CargoAffixHelper.parseAffixIds(affixIdsRaw)),
                "active",
                "",
                "",
                "",
                0,
                templateId.toString(),
                origin.immutable(),
                size.getX(),
                size.getY(),
                size.getZ(),
                blockCount,
                level.getGameTime(),
                "",
                0
            );
            cargoBoxId = cargoRepository.createPhysical(entry);

            CargoPhysicsAdapter.AssemblyResult physicsResult = CargoPhysicsAdapters.current().assembleCargoBox(
                level,
                cargoBoxId,
                entry,
                placedBlocks
            );
            if (physicsResult.assembled()) {
                cargoRepository.savePhysical(cargoBoxId, entry.withPhysicsState(physicsResult.provider(), physicsResult.physicsId(), physicsResult.runtimeId()));
            }
        }

        return SpawnResult.success(
            definition.id().toString(),
            templateId.toString(),
            origin,
            cargoBoxId,
            blockCount,
            resolvedName,
            CargoType.normalize(resolvedCargoType),
            definition.cargoLevel(),
            massAssignment.effectiveMass()
        );
    }

    private static BlockPos bottomCenterOrigin(BlockPos bottomCenter, Vec3i size) {
        return bottomCenter.offset(-size.getX() / 2, 0, -size.getZ() / 2);
    }

    private static List<BlockPos> collectPlacedBlocks(ServerLevel level, BlockPos origin, Vec3i size) {
        List<BlockPos> positions = new ArrayList<>();
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isAir()) {
                        positions.add(pos.immutable());
                    }
                }
            }
        }
        return positions;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static void sanitizeTemplatePlacedBlocks(ServerLevel level, BlockPos origin, Vec3i size) {
        if (level == null || origin == null || size == null) {
            return;
        }
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    if (!REDSTONE_MAGNET_ID.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
                        continue;
                    }
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                }
            }
        }
    }

    public record SpawnResult(
        boolean success,
        String message,
        String cargoDefinitionId,
        String templateId,
        BlockPos origin,
        long shipId,
        int blockCount,
        String customName,
        String cargoType,
        String cargoLevel,
        double mass
    ) {
        public static SpawnResult failure(String message) {
            return new SpawnResult(false, message, "", "", BlockPos.ZERO, -1L, 0, "", "", "", 0.0D);
        }

        public static SpawnResult success(String cargoDefinitionId,
                                          String templateId,
                                          BlockPos origin,
                                          long cargoBoxId,
                                          int blockCount,
                                          String customName,
                                          String cargoType,
                                          String cargoLevel,
                                          double mass) {
            return new SpawnResult(
                true,
                "ok",
                cargoDefinitionId,
                templateId,
                origin.immutable(),
                cargoBoxId,
                blockCount,
                customName,
                cargoType,
                cargoLevel,
                Math.max(0.0D, mass)
            );
        }

    }

    private static void resolveDecalMarkers(ServerLevel level, BlockPos origin, Vec3i size, String cargoType, List<String> affixIds) {
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState current = level.getBlockState(pos);
                    BlockState resolved = CargoDecalMarkerResolver.resolve(current, cargoType, affixIds);
                    if (resolved != current) level.setBlock(pos, resolved, Block.UPDATE_ALL);
                }
            }
        }
    }

}
