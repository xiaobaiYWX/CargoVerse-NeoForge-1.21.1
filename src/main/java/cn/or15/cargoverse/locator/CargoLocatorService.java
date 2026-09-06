package cn.or15.cargoverse.locator;

import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Resolves explicit and generated-structure locator bindings without terminal fallbacks. */
public final class CargoLocatorService {
    private static final int MAX_BINDINGS = 64;

    private CargoLocatorService() {
    }

    public static List<String> parseBindings(String value,
                                             CargoLocatorType expectedType) {
        if (value == null || value.isBlank()) return List.of();
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String token : value.split("[,;\\r\\n\\t ]+")) {
            CargoLocatorId.parse(token).filter(id -> id.type() == expectedType)
                .map(CargoLocatorId::value).ifPresent(ids::add);
            if (ids.size() >= MAX_BINDINGS) break;
        }
        return List.copyOf(ids);
    }

    public static String serializeBindings(List<String> ids,
                                           CargoLocatorType expectedType) {
        if (ids == null || ids.isEmpty()) return "";
        return String.join(",", ids.stream()
            .flatMap(id -> CargoLocatorId.parse(id).stream())
            .filter(id -> id.type() == expectedType)
            .map(CargoLocatorId::value).distinct().limit(MAX_BINDINGS).toList());
    }

    public static List<ResolvedLocator> resolveAll(ServerLevel level,
                                                    CargoLocatorType type,
                                                    List<String> explicitIds,
                                                    String tradePointId) {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        if (explicitIds != null && !explicitIds.isEmpty()) {
            ids.addAll(explicitIds);
        } else {
            ids.addAll(CargoLocatorSavedData.get(level).idsFor(type,
                level.dimension().location().toString(), tradePointId));
        }
        List<ResolvedLocator> result = new ArrayList<>();
        for (String id : ids) {
            resolve(level, type, id).ifPresent(result::add);
            if (result.size() >= MAX_BINDINGS) break;
        }
        return List.copyOf(result);
    }

    public static java.util.Optional<ResolvedLocator> resolveSpawn(
        ServerLevel level, String explicitId, String tradePointId) {
        if (explicitId != null && !explicitId.isBlank()) {
            return resolve(level, CargoLocatorType.SPAWN, explicitId);
        }
        return resolveAll(level, CargoLocatorType.SPAWN, List.of(), tradePointId)
            .stream().findFirst();
    }

    private static java.util.Optional<ResolvedLocator> resolve(
        ServerLevel level, CargoLocatorType expectedType, String value) {
        var parsed = CargoLocatorId.parse(value);
        if (parsed.isEmpty() || parsed.get().type() != expectedType
            || !parsed.get().dimension().equals(level.dimension().location())) {
            return java.util.Optional.empty();
        }
        BlockPos pos = parsed.get().pos();
        if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
            || !(level.getBlockEntity(pos) instanceof CargoLocatorBlockEntity point)
            || point.locatorType() != expectedType
            || !point.locatorId().equals(parsed.get().value())) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new ResolvedLocator(parsed.get().value(),
            point.areaBounds(), point.areaCenter(), point.offsetOrigin()));
    }

    public record ResolvedLocator(String id, AABB bounds, Vec3 center,
                                  BlockPos offsetOrigin) {
    }
}
