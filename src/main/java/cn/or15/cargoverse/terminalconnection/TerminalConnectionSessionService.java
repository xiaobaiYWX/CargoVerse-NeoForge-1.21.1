package cn.or15.cargoverse.terminalconnection;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.network.TerminalConnectionSelectionPacket;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.session.PlayerSessionStore;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-authoritative controller selections held by the connection tool. */
public final class TerminalConnectionSessionService {
    public static final double PLAYER_BINDING_RANGE = 32.0D;
    public static final double PLAYER_BINDING_RANGE_SQUARED = PLAYER_BINDING_RANGE * PLAYER_BINDING_RANGE;
    public static final double REGULAR_BINDING_RANGE = 128.0D;
    public static final double REGULAR_BINDING_RANGE_SQUARED = REGULAR_BINDING_RANGE * REGULAR_BINDING_RANGE;
    private static final PlayerSessionStore<Selection> SESSIONS = new PlayerSessionStore<>();

    public static void registerGameEvents(IEventBus bus) { SESSIONS.registerGameEvents(bus); }

    public static void selectPlayer(ServerPlayer player, PlayerTradePointBlockEntity core) {
        if (core == null || !core.requireAvailable(player)) return;
        select(player, new Selection(new WeakReference<>(core), core.tradePointId().toString()));
    }

    public static PlayerTradePointBlockEntity selectedPlayerCore(ServerPlayer player) {
        var controller = selected(player);
        return controller instanceof PlayerTradePointBlockEntity core ? core : null;
    }

    public static void selectRegular(ServerPlayer player, TradePointInformationCabinetBlockEntity core) {
        select(player, new Selection(new WeakReference<>(core), core.tradePointId()));
    }

    public static TradePointInformationCabinetBlockEntity selectedRegularCore(ServerPlayer player) {
        var controller = selected(player);
        return controller instanceof TradePointInformationCabinetBlockEntity core ? core : null;
    }

    public static boolean clear(ServerPlayer player) {
        if (SESSIONS.remove(player) == null) return false;
        PacketDistributor.sendToPlayer(player, TerminalConnectionSelectionPacket.clear());
        return true;
    }

    public static void tick(MinecraftServer server) {
        SESSIONS.removeIf(server, (player, selection) -> {
            if (valid(player, selection)) return false;
            PacketDistributor.sendToPlayer(player, TerminalConnectionSelectionPacket.clear());
            return true;
        });
    }

    public static double distanceSquared(Vec3 point, BlockPos block) {
        return point.distanceToSqr(Vec3.atCenterOf(block));
    }

    private static void select(ServerPlayer player, Selection selection) {
        if (!valid(player, selection)) return;
        SESSIONS.put(player, selection);
        var core = selection.controller().get();
        PacketDistributor.sendToPlayer(player, new TerminalConnectionSelectionPacket(true,
            player.serverLevel().dimension().location(), core.getBlockPos()));
    }

    private static BlockEntity selected(ServerPlayer player) {
        var selection = SESSIONS.get(player);
        if (selection == null) return null;
        if (!valid(player, selection)) {
            clear(player);
            return null;
        }
        return selection.controller().get();
    }

    private static boolean valid(ServerPlayer player, Selection selection) {
        var core = selection.controller().get();
        if (core == null || core.isRemoved() || core.getLevel() != player.serverLevel()
            || !player.isAlive() || player.isSpectator()
            || !player.getMainHandItem().is(ModItems.TERMINAL_CONNECTION_TOOL.get())) return false;
        var level = player.serverLevel();
        var pos = core.getBlockPos();
        // Selection checks never load a chunk or retarget a replacement at the same coordinates.
        if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
            || level.getBlockEntity(pos) != core) return false;
        if (core instanceof PlayerTradePointBlockEntity point) {
            return point.tradePointId().toString().equals(selection.coreId()) && point.isOwner(player)
                && distanceSquared(player.position(), pos) <= PLAYER_BINDING_RANGE_SQUARED;
        }
        return core instanceof TradePointInformationCabinetBlockEntity point
            && CargoVerseAdminModeSavedData.get(level).isEnabled(player.getUUID())
            && selection.coreId().equals(point.tradePointId()) && !point.isStructureLocked()
            && distanceSquared(player.position(), pos) <= REGULAR_BINDING_RANGE_SQUARED;
    }

    private record Selection(WeakReference<BlockEntity> controller, String coreId) {}
    private TerminalConnectionSessionService() {}
}
