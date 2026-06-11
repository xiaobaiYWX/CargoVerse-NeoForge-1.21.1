package cn.or15.vstrade.ship;

import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ShipPresetSpawner {
    private static final ResourceLocation REDSTONE_MAGNET_ID = ResourceLocation.parse("createpropulsion:redstone_magnet");

    private ShipPresetSpawner() {
    }

    public static SpawnResult spawn(ServerLevel level,
                                    String presetId,
                                    BlockPos triggerPos,
                                    String customName,
                                    String cargoTypeOverride,
                                    String missionId) {
        return spawn(level, presetId, triggerPos, customName, cargoTypeOverride, missionId, "", "", "", BlockPos.ZERO);
    }

    public static SpawnResult spawn(ServerLevel level,
                                    String presetId,
                                    BlockPos triggerPos,
                                    String customName,
                                    String cargoTypeOverride,
                                    String missionId,
                                    String runtimeId,
                                    String ownerTeamId,
                                    String affixIdsRaw,
                                    BlockPos extraOffset) {
        if (level == null) {
            return SpawnResult.failure("Level is null");
        }
        if (presetId == null || presetId.isBlank()) {
            return SpawnResult.failure("Preset id is empty");
        }
        if (triggerPos == null) {
            return SpawnResult.failure("Trigger position is null");
        }

        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(presetId);
        ShipPreset preset = definition == null ? ShipPresetReloadListener.INSTANCE.get(presetId) : definition.asPreset();
        if (preset == null) {
            return SpawnResult.failure("Cargo definition or preset not found: " + presetId);
        }

        ResourceLocation templateId = preset.template();
        if (templateId == null) {
            return SpawnResult.failure("Invalid template id: " + presetId);
        }

        Optional<StructureTemplate> optionalTemplate = level.getStructureManager().get(templateId);
        if (optionalTemplate.isEmpty()) {
            return SpawnResult.failure("鏈壘鍒扮粨鏋勬ā鏉? " + templateId + "锛岃妫€鏌?data/" + templateId.getNamespace() + "/structure/" + templateId.getPath() + ".nbt");
        }

        StructureTemplate template = optionalTemplate.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return SpawnResult.failure("Template has invalid size: " + templateId);
        }

        BlockPos offset = extraOffset == null ? BlockPos.ZERO : extraOffset;
        BlockPos origin = triggerPos.offset(preset.offsetX(), preset.offsetY(), preset.offsetZ()).offset(offset);
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);

        boolean placed = template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_ALL);
        if (!placed) {
            return SpawnResult.failure("Template placement failed: " + templateId);
        }

        sanitizeTemplatePlacedBlocks(level, origin, size);

        List<BlockPos> placedBlocks = collectPlacedBlocks(level, origin, size);
        int blockCount = placedBlocks.size();
        if (blockCount <= 0) {
            return SpawnResult.failure("No cargo blocks found after placement: " + templateId);
        }

        String resolvedName = normalize(customName);
        if (resolvedName.isBlank()) {
            resolvedName = preset.defaultName();
        }

        String resolvedCargoType = normalize(cargoTypeOverride);
        if (resolvedCargoType.isBlank()) {
            resolvedCargoType = preset.cargoType();
        }

        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        long cargoBoxId = metadata == null ? -1L : metadata.allocateId();
        if (metadata != null) {
            CargoBoxSavedData.CargoBoxEntry entry = new CargoBoxSavedData.CargoBoxEntry(
                normalize(runtimeId),
                normalize(ownerTeamId),
                preset.id().toString(),
                resolvedName,
                normalize(resolvedCargoType),
                normalize(missionId),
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
                level.getGameTime()
            );
            metadata.put(cargoBoxId, entry);

            CargoPhysicsAdapter.AssemblyResult physicsResult = CargoPhysicsAdapters.current().assembleCargoBox(level, cargoBoxId, entry, placedBlocks);
            if (physicsResult.assembled()) {
                metadata.put(cargoBoxId, entry.withPhysicsState(physicsResult.provider(), physicsResult.physicsId(), physicsResult.runtimeId()));
            }
        }

        return SpawnResult.success(
            preset.id().toString(),
            templateId.toString(),
            origin,
            cargoBoxId,
            blockCount,
            resolvedName,
            normalize(resolvedCargoType),
            normalize(missionId)
        );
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
        String presetId,
        String templateId,
        BlockPos origin,
        long cargoBoxId,
        int blockCount,
        String customName,
        String cargoType,
        String missionId
    ) {
        public long shipId() {
            return cargoBoxId;
        }

        public static SpawnResult failure(String message) {
            return new SpawnResult(false, message, "", "", BlockPos.ZERO, -1L, 0, "", "", "");
        }

        public static SpawnResult success(String presetId,
                                          String templateId,
                                          BlockPos origin,
                                          long cargoBoxId,
                                          int blockCount,
                                          String customName,
                                          String cargoType,
                                          String missionId) {
            return new SpawnResult(
                true,
                "ok",
                presetId,
                templateId,
                origin.immutable(),
                cargoBoxId,
                blockCount,
                customName,
                cargoType,
                missionId
            );
        }

        public Map<String, Object> toMap() {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("success", success);
            data.put("message", message);
            data.put("presetId", presetId);
            data.put("templateId", templateId);
            data.put("originX", origin.getX());
            data.put("originY", origin.getY());
            data.put("originZ", origin.getZ());
            data.put("cargoBoxId", cargoBoxId);
            data.put("shipId", cargoBoxId);
            data.put("blockCount", blockCount);
            data.put("customName", customName);
            data.put("cargoType", cargoType);
            data.put("missionId", missionId);
            return data;
        }
    }
}
