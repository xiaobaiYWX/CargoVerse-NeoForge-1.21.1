package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Bounded same-height square search: exactly one terminal's ground anchor and three passive rods. */
public final class PlayerTradeAreaFormationService {
    public static final int MIN_SIDE = 2, MAX_SIDE = 18;

    public static Result form(ServerLevel level, BlockPos clicked) { return form(level, clicked, null); }
    public static Result form(ServerLevel level, BlockPos clicked, UUID player) {
        if (!PlayerTradeFacilityAccess.isStatic(level, clicked)) return Result.MOVING_STRUCTURE;
        var first = at(level, clicked);
        if (first == null && (level.getBlockState(clicked).getBlock() instanceof PlayerCargoTerminalBlock
            || level.getBlockState(clicked).getBlock() instanceof PlayerWarehouseTerminalBlock)) {
            var root = PlayerTradeLogisticsEndpoints.controller(clicked, level.getBlockState(clicked));
            if (PlayerTradeLogisticsEndpoints.loaded(level, root)
                && level.getBlockEntity(root) instanceof PlayerTradeAreaController terminal) first = terminalCorner(terminal);
        }
        if (first == null) return Result.INVALID_MARKER;
        if (first.formed()) return Result.ALREADY_FORMED;
        var candidates = new ArrayList<List<Corner>>();
        boolean rodsOnly = false;
        var directions = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int i = 0; i < 4; i++) {
            var a = nearest(level, first, directions[i]); var b = nearest(level, first, directions[(i + 1) % 4]);
            if (a == null || b == null) continue;
            int side = first.pos.distManhattan(a.pos);
            if (side != first.pos.distManhattan(b.pos)) continue;
            var fourth = at(level, a.pos.offset(b.pos.getX() - first.pos.getX(), 0, b.pos.getZ() - first.pos.getZ()));
            if (!eligible(first, fourth)) continue;
            var corners = List.of(first, a, b, fourth);
            long terminals = corners.stream().filter(c -> c.terminal != null).count();
            if (terminals == 0) { rodsOnly = true; continue; }
            if (terminals == 1) candidates.add(corners);
        }
        if (candidates.isEmpty()) return rodsOnly ? Result.REQUIRES_TERMINAL : Result.NO_SQUARE;
        if (candidates.size() != 1) return Result.AMBIGUOUS;
        var selected = candidates.getFirst();
        var main = selected.stream().filter(c -> c.terminal != null).findFirst().orElseThrow();
        if (player != null && main.terminal.ownerId() != null && !player.equals(main.terminal.ownerId())) return Result.FORBIDDEN;
        for (var corner : selected) if (!PlayerTradeFacilityAccess.isStatic(level, corner.pos)) return Result.MOVING_STRUCTURE;
        var positions = new ArrayList<BlockPos>(); positions.add(main.pos);
        selected.stream().filter(c -> c.terminal == null).map(c -> c.pos).forEach(positions::add);
        var corners = positions.toArray(BlockPos[]::new);
        if (PlayerTradeAreaSavedData.get(level).overlaps(level, PlayerTradeAreaGeometry.bounds(corners))) return Result.OVERLAPS;
        var id = UUID.randomUUID();
        PlayerTradeAreaSavedData.get(level).register(id, main.type(), level, main.terminal.getBlockPos(), corners);
        main.terminal.formArea(id, corners);
        for (var corner : selected) if (corner.marker != null) corner.marker.form(id, main.terminal.getBlockPos());
        return Result.SUCCESS;
    }
    private static Corner nearest(ServerLevel level, Corner origin, Direction direction) {
        for (int distance = MIN_SIDE; distance <= MAX_SIDE; distance++) {
            var corner = at(level, origin.pos.relative(direction, distance));
            if (eligible(origin, corner)) return corner;
        }
        return null;
    }
    private static boolean eligible(Corner origin, Corner other) {
        return other != null && !other.formed() && origin.type() == other.type() && origin.pos.getY() == other.pos.getY();
    }
    private static Corner at(ServerLevel level, BlockPos pos) {
        if (!PlayerTradeLogisticsEndpoints.loaded(level, pos)) return null;
        if (level.getBlockEntity(pos) instanceof PlayerTradeAreaMarkerBlockEntity marker) return new Corner(pos.immutable(), null, marker);
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PlayerCargoTerminalBlock)
            && !(state.getBlock() instanceof PlayerWarehouseTerminalBlock)) return null;
        var root = PlayerTradeLogisticsEndpoints.controller(pos, state);
        return PlayerTradeLogisticsEndpoints.loaded(level, root) && level.getBlockEntity(root) instanceof PlayerTradeAreaController terminal
            && terminal.markerGroundPosition().equals(pos) ? terminalCorner(terminal) : null;
    }
    private static Corner terminalCorner(PlayerTradeAreaController terminal) {
        return new Corner(terminal.markerGroundPosition(), terminal, null);
    }
    /** Fail closed without mutating topology from transaction/readiness queries. */
    public static boolean usable(PlayerTradeAreaController terminal) {
        var corners = terminal.areaCorners();
        if (!terminal.isAreaFormed() || terminal.isRemoved() || terminal.getLevel() == null
            || !terminal.isWorldUiStructureValid()
            || !corners[0].equals(terminal.markerGroundPosition())
            || !PlayerTradeFacilityAccess.isStatic(terminal.getLevel(), terminal.getBlockPos())) return false;
        if (!(terminal.getLevel() instanceof ServerLevel level)) return true;
        var entry = PlayerTradeAreaSavedData.get(level).entry(terminal.areaId());
        if (entry == null || entry.type() != terminal.areaType() || !entry.terminal().equals(terminal.getBlockPos())
            || !Arrays.equals(entry.corners(), corners)) return false;
        for (var corner : corners) {
            if (!PlayerTradeLogisticsEndpoints.loaded(level, corner) || !PlayerTradeFacilityAccess.isStatic(level, corner)) return false;
            if (corner.equals(terminal.markerGroundPosition())) continue;
            if (!(level.getBlockEntity(corner) instanceof PlayerTradeAreaMarkerBlockEntity marker)
                || !terminal.areaId().equals(marker.areaId()) || !terminal.getBlockPos().equals(marker.terminalPosition())
                || terminal.areaType() != marker.areaType()) return false;
        }
        return true;
    }
    /** Reconcile loaded missing members, but never dissolve an area merely because a chunk unloaded. */
    public static void reconcile(PlayerTradeAreaController terminal) {
        if (!(terminal.getLevel() instanceof ServerLevel level) || !terminal.isAreaFormed()) return;
        if (PlayerTradeAreaSavedData.get(level).entry(terminal.areaId()) == null) { terminal.clearArea(terminal.areaId()); return; }
        if (Arrays.stream(terminal.areaCorners()).allMatch(pos -> PlayerTradeLogisticsEndpoints.loaded(level, pos)) && !usable(terminal))
            dissolve(level, terminal.areaId());
    }
    public static void dissolve(ServerLevel level, UUID id) {
        var data = PlayerTradeAreaSavedData.get(level); var entry = data.entry(id);
        if (entry == null) return;
        data.remove(id);
        if (PlayerTradeLogisticsEndpoints.loaded(level, entry.terminal())
            && level.getBlockEntity(entry.terminal()) instanceof PlayerTradeAreaController terminal) terminal.clearArea(id);
        for (var pos : entry.corners()) if (PlayerTradeLogisticsEndpoints.loaded(level, pos)
            && level.getBlockEntity(pos) instanceof PlayerTradeAreaMarkerBlockEntity marker) marker.clearArea(id);
    }
    private record Corner(BlockPos pos, PlayerTradeAreaController terminal, PlayerTradeAreaMarkerBlockEntity marker) {
        PlayerTradeAreaType type() { return terminal == null ? marker.areaType() : terminal.areaType(); }
        boolean formed() { return terminal == null ? marker.isFormed() : terminal.isAreaFormed(); }
    }
    public enum Result {
        SUCCESS("formed"), INVALID_MARKER("invalid_marker"), ALREADY_FORMED("already_formed"), NO_SQUARE("no_square"),
        REQUIRES_TERMINAL("requires_terminal"), FORBIDDEN("forbidden"), AMBIGUOUS("ambiguous"), OVERLAPS("overlaps"),
        MOVING_STRUCTURE("moving_structure");
        private final String suffix;
        Result(String suffix) { this.suffix = suffix; }
        public String translationKey() { return "message.cargoverse.player_trade_area." + suffix; }
    }
    private PlayerTradeAreaFormationService() {}
}
