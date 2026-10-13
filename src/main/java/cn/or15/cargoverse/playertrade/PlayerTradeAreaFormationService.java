package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Validates four equal-sided marker corners and forms an unbound area. */
public final class PlayerTradeAreaFormationService {
    public static final int MIN_SIDE = 2;
    public static final int MAX_SIDE = 18;

    public static Result form(ServerLevel level, BlockPos origin) {
        PlayerTradeAreaMarkerBlockEntity first = marker(level, origin);
        if (first == null) return Result.INVALID_MARKER;
        if (first.isFormed()) return Result.ALREADY_FORMED;

        List<Candidate> candidates = new ArrayList<>();
        Direction[] horizontal = { Direction.NORTH, Direction.EAST,
            Direction.SOUTH, Direction.WEST };
        for (int i = 0; i < horizontal.length; i++) {
            PlayerTradeAreaMarkerBlockEntity a = nearest(level, first,
                horizontal[i]);
            PlayerTradeAreaMarkerBlockEntity b = nearest(level, first,
                horizontal[(i + 1) % horizontal.length]);
            if (a == null || b == null) continue;
            int sideA = axisDistance(origin, a.getBlockPos());
            int sideB = axisDistance(origin, b.getBlockPos());
            if (sideA != sideB || sideA < MIN_SIDE || sideA > MAX_SIDE) continue;
            BlockPos fourthPos = a.getBlockPos().offset(
                b.getBlockPos().getX() - origin.getX(), 0,
                b.getBlockPos().getZ() - origin.getZ());
            PlayerTradeAreaMarkerBlockEntity fourth = marker(level, fourthPos);
            if (!eligible(first, fourth)) continue;
            candidates.add(new Candidate(sideA, new BlockPos[] {
                origin, a.getBlockPos(), b.getBlockPos(), fourthPos
            }));
        }
        candidates.sort(Comparator.comparingInt(Candidate::side));
        if (candidates.isEmpty()) return Result.NO_SQUARE;
        if (candidates.size() > 1) return Result.AMBIGUOUS;

        Candidate selected = candidates.getFirst();
        if (PlayerTradeAreaSavedData.get(level).overlaps(level,
            bounds(selected.corners()))) return Result.OVERLAPS;
        UUID areaId = UUID.randomUUID();
        for (BlockPos corner : selected.corners()) {
            PlayerTradeAreaMarkerBlockEntity marker = marker(level, corner);
            if (marker == null || marker.isFormed()) return Result.INVALID_MARKER;
            marker.form(areaId, selected.corners());
        }
        PlayerTradeAreaSavedData.get(level).register(areaId,
            first.areaType(), level, selected.corners());
        return Result.SUCCESS;
    }

    private static PlayerTradeAreaMarkerBlockEntity nearest(ServerLevel level,
        PlayerTradeAreaMarkerBlockEntity origin, Direction direction) {
        for (int distance = MIN_SIDE; distance <= MAX_SIDE; distance++) {
            PlayerTradeAreaMarkerBlockEntity found = marker(level,
                origin.getBlockPos().relative(direction, distance));
            if (eligible(origin, found)) return found;
        }
        return null;
    }

    private static boolean eligible(PlayerTradeAreaMarkerBlockEntity origin,
                                    PlayerTradeAreaMarkerBlockEntity other) {
        return other != null && !other.isFormed()
            && other.areaType() == origin.areaType()
            && other.getBlockPos().getY() == origin.getBlockPos().getY();
    }

    private static PlayerTradeAreaMarkerBlockEntity marker(ServerLevel level,
                                                            BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock()
            instanceof PlayerTradeAreaMarkerBlock)) return null;
        return level.getBlockEntity(pos)
            instanceof PlayerTradeAreaMarkerBlockEntity marker ? marker : null;
    }

    private static int axisDistance(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getX() - b.getX()),
            Math.abs(a.getZ() - b.getZ()));
    }

    private static net.minecraft.world.phys.AABB bounds(BlockPos[] corners) {
        int minX = java.util.Arrays.stream(corners).mapToInt(BlockPos::getX)
            .min().orElse(0);
        int maxX = java.util.Arrays.stream(corners).mapToInt(BlockPos::getX)
            .max().orElse(0);
        int minZ = java.util.Arrays.stream(corners).mapToInt(BlockPos::getZ)
            .min().orElse(0);
        int maxZ = java.util.Arrays.stream(corners).mapToInt(BlockPos::getZ)
            .max().orElse(0);
        int y = corners[0].getY();
        int side = maxX - minX;
        int height = (side + 1) / 2;
        return new net.minecraft.world.phys.AABB(minX + 0.5D, y,
            minZ + 0.5D, maxX + 0.5D, y + height, maxZ + 0.5D);
    }

    private record Candidate(int side, BlockPos[] corners) {}

    public enum Result {
        SUCCESS("formed"), INVALID_MARKER("invalid_marker"),
        ALREADY_FORMED("already_formed"), NO_SQUARE("no_square"),
        AMBIGUOUS("ambiguous"), OVERLAPS("overlaps");

        private final String translationSuffix;
        Result(String translationSuffix) {
            this.translationSuffix = translationSuffix;
        }
        public String translationKey() {
            return "message.cargoverse.player_trade_area."
                + translationSuffix;
        }
    }

    private PlayerTradeAreaFormationService() {}
}
