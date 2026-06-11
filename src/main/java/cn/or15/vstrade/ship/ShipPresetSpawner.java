package cn.or15.vstrade.ship;

import cn.or15.vstrade.vs.VsJsApi;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ShipPresetSpawner {
    private static final VsJsApi VS = new VsJsApi();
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

        ShipPreset preset = ShipPresetReloadListener.INSTANCE.get(presetId);
        if (preset == null) {
            return SpawnResult.failure("Preset not found: " + presetId);
        }

        ResourceLocation templateId = preset.template();
        if (templateId == null) {
            return SpawnResult.failure("Invalid template id: " + presetId);
        }

        Optional<StructureTemplate> optionalTemplate = level.getStructureManager().get(templateId);
        if (optionalTemplate.isEmpty()) {
            return SpawnResult.failure("Template not found: " + templateId);
        }

        StructureTemplate template = optionalTemplate.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return SpawnResult.failure("Template has invalid size: " + templateId);
        }

        BlockPos offset = extraOffset == null ? BlockPos.ZERO : extraOffset;
        BlockPos origin = triggerPos.offset(preset.offsetX(), preset.offsetY(), preset.offsetZ()).offset(offset);

        if (hasShipInSpawnArea(level, origin, size)) {
            return SpawnResult.failure("生成区域存在VS物理结构，请先清理交付区");
        }

        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);

        boolean placed = template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_ALL);
        if (!placed) {
            return SpawnResult.failure("Template placement failed: " + templateId);
        }

        sanitizeTemplatePlacedBlocks(level, origin, size);

        Set<BlockPos> shipBlocks = new LinkedHashSet<>();
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    if (!ShipAssembler.INSTANCE.isValidShipBlock(state)) {
                        continue;
                    }
                    shipBlocks.add(pos.immutable());
                }
            }
        }

        if (shipBlocks.isEmpty()) {
            return SpawnResult.failure("No valid ship blocks found after placement: " + templateId);
        }

        ServerShip ship = ShipAssembler.assembleToShip(level, shipBlocks, 1.0D);
        if (ship == null) {
            return SpawnResult.failure("VS ship assembly returned null");
        }

        String resolvedName = normalize(customName);
        if (resolvedName.isBlank()) {
            resolvedName = preset.defaultName();
        }

        String resolvedCargoType = normalize(cargoTypeOverride);
        if (resolvedCargoType.isBlank()) {
            resolvedCargoType = preset.cargoType();
        }

        ShipMetadataSavedData metadata = ShipMetadataSavedData.get(level);
        if (metadata != null) {
            metadata.put(
                ship.getId(),
                new ShipMetadataSavedData.ShipMetadataEntry(
                    normalize(runtimeId),
                    normalize(ownerTeamId),
                    preset.id().toString(),
                    resolvedName,
                    normalize(resolvedCargoType),
                    normalize(missionId),
                    CargoAffixHelper.serializeAffixIds(CargoAffixHelper.parseAffixIds(affixIdsRaw)),
                    "active",
                    ""
                )
            );
        }

        return SpawnResult.success(
            preset.id().toString(),
            templateId.toString(),
            origin,
            ship,
            shipBlocks.size(),
            resolvedName,
            normalize(resolvedCargoType),
            normalize(missionId)
        );
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean hasShipInSpawnArea(ServerLevel level, BlockPos origin, Vec3i size) {
        if (level == null || origin == null || size == null) {
            return false;
        }
        double minX = origin.getX();
        double minY = origin.getY();
        double minZ = origin.getZ();
        double maxX = origin.getX() + size.getX();
        double maxY = origin.getY() + size.getY();
        double maxZ = origin.getZ() + size.getZ();
        return !VS.getShipsInBoxBroad(level, minX, minY, minZ, maxX, maxY, maxZ).isEmpty();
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
                    // Force a fresh block entity instead of reusing transient data captured in the template NBT.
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
        long shipId,
        int blockCount,
        String customName,
        String cargoType,
        String missionId
    ) {
        public static SpawnResult failure(String message) {
            return new SpawnResult(false, message, "", "", BlockPos.ZERO, -1L, 0, "", "", "");
        }

        public static SpawnResult success(String presetId,
                                          String templateId,
                                          BlockPos origin,
                                          ServerShip ship,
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
                ship.getId(),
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
            data.put("shipId", shipId);
            data.put("blockCount", blockCount);
            data.put("customName", customName);
            data.put("cargoType", cargoType);
            data.put("missionId", missionId);
            return data;
        }
    }
}
