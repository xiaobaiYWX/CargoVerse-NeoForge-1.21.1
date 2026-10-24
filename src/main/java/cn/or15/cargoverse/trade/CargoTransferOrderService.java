package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Owns short-lived, player-bound loading and unloading confirmations. */
public final class CargoTransferOrderService {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final long SESSION_LIFETIME_MILLIS = 30_000L;
    private static final double MAX_DISTANCE_SQUARED = 64.0D;
    private static final String LOAD_REASON =
        "message.cargoverse.container_loader.reason.";
    private static final String UNLOAD_REASON =
        "message.cargoverse.cargo_unloader.reason.";
    private static final String LANG = "screen.cargoverse.cargo_transfer.";
    private static final Object SESSION_LOCK = new Object();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<AssetKey, Claim> CLAIMS = new HashMap<>();

    private CargoTransferOrderService() {
    }

    public static boolean openLoading(ServerPlayer player,
                                      ContainerLoaderBlockEntity loader) {
        if (player == null || loader == null
            || !(player.level() instanceof ServerLevel level)) return false;
        ContainerLoaderDisplaySnapshot display = loader.display();
        if (!display.hasContainer() || !display.hasCargo()) {
            player.displayClientMessage(Component.translatable(
                "display.cargoverse.container_loader.no_compatible_cargo"), true);
            return false;
        }
        if (display.hasLoadedCargo()
            && !display.loadedCargoGood().equals(display.cargoGood())) {
            player.displayClientMessage(Component.translatable(
                LOAD_REASON + "other_cargo_loaded"), true);
            return false;
        }
        if (display.capacityExceeded()) {
            player.displayClientMessage(Component.translatable(
                LOAD_REASON + "overload"), true);
            return false;
        }
        return open(player, CargoTransferOrderDraft.forSelection(
            CargoTransferOrderPacket.Operation.LOAD,
            loader.getBlockPos(), loader.tradePointId(), display.containerId(),
            display.cargoGood(), display.requestedUnits()), level);
    }

    public static boolean openUnloading(ServerPlayer player,
                                        CargoUnloaderBlockEntity unloader) {
        if (player == null || unloader == null
            || !(player.level() instanceof ServerLevel level)) return false;
        CargoUnloaderDisplaySnapshot display = unloader.display();
        if (!display.hasContainer() || !display.hasCargo()) {
            player.displayClientMessage(Component.translatable(
                UNLOAD_REASON + "empty"), true);
            return false;
        }
        return open(player, CargoTransferOrderDraft.forSelection(
            CargoTransferOrderPacket.Operation.UNLOAD,
            unloader.getBlockPos(), unloader.getTradePointId(),
            display.containerId(), display.cargoGood(),
            display.requestedUnits()), level);
    }

    public static boolean openLoading(ServerPlayer player, PlayerCargoTerminalBlockEntity loader) {
        if (player == null || loader == null || loader.core() == null
            || !loader.isWorldUiInteractionAllowed(player) || !loader.isWorldUiStructureValid()) return false;
        var display = loader.loaderDisplay();
        if (!display.hasContainer() || !display.hasCargo()) {
            player.displayClientMessage(Component.translatable(
                "display.cargoverse.container_loader.no_compatible_cargo"), true);
            return false;
        }
        return open(player, CargoTransferOrderDraft.forSelection(CargoTransferOrderPacket.Operation.LOAD,
            loader.getBlockPos(), loader.core().tradePointId().toString(), display.containerId(),
            display.cargoGood(), display.requestedUnits()), player.serverLevel());
    }

    public static boolean openUnloading(ServerPlayer player, PlayerCargoTerminalBlockEntity terminal) {
        if(player==null || terminal==null || terminal.core()==null || !terminal.isWorldUiStructureValid()
            || !terminal.isWorldUiInteractionAllowed(player)) return false;
        var display=terminal.unloaderDisplay();
        if(!display.hasContainer() || !display.hasCargo()) return false;
        return open(player,CargoTransferOrderDraft.forSelection(CargoTransferOrderPacket.Operation.UNLOAD,terminal.getBlockPos(),
            terminal.core().tradePointId().toString(),display.containerId(),display.cargoGood(),display.requestedUnits()),player.serverLevel());
    }

    /** Immediate management operations must not bypass a pending public confirmation, even for its owner. */
    public static boolean availableForImmediateTransfer(ServerLevel level, long containerId) {
        synchronized (SESSION_LOCK) {
            purgeExpired(System.currentTimeMillis());
            return !CLAIMS.containsKey(new AssetKey(level.dimension().location(), containerId));
        }
    }

    private static boolean open(ServerPlayer player,
                                CargoTransferOrderDraft draft,
                                ServerLevel level) {
        CargoTransferPreview preview = CargoTransferPreviewService.create(
            player, level, draft);
        if (preview == null) return false;
        UUID token = UUID.randomUUID();
        long expiresAt = System.currentTimeMillis() + SESSION_LIFETIME_MILLIS;
        AssetKey assetKey = new AssetKey(level.dimension().location(),
            draft.containerId());
        synchronized (SESSION_LOCK) {
            purgeExpired(System.currentTimeMillis());
            removeSession(player.getUUID(), null);
            Claim existing = CLAIMS.get(assetKey);
            if (existing != null && !existing.playerId().equals(player.getUUID())) {
                player.displayClientMessage(Component.translatable(
                    LANG + "asset_busy"), true);
                return false;
            }
            Session session = new Session(token, player.getUUID(), draft,
                preview, assetKey, expiresAt);
            SESSIONS.put(player.getUUID(), session);
            if (preview.confirmable()) {
                CLAIMS.put(assetKey, new Claim(token, player.getUUID(), expiresAt));
            }
        }
        PacketDistributor.sendToPlayer(player, preview.packet(draft.terminalPos(),
            token, CargoTransferOrderPacket.Phase.PREVIEW));
        return true;
    }

    public static void confirm(ServerPlayer player, BlockPos terminalPos,
                               UUID token) {
        if (player == null || terminalPos == null || token == null) return;
        Session session;
        synchronized (SESSION_LOCK) {
            purgeExpired(System.currentTimeMillis());
            session = SESSIONS.get(player.getUUID());
        }
        if (!valid(player, terminalPos, token, session)) {
            expire(player, terminalPos, token);
            return;
        }

        ServerLevel level = player.serverLevel();
        CargoTransferPreview current;
        try {
            current = CargoTransferPreviewService.create(player, level, session.draft());
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not refresh cargo confirmation {}", token, exception);
            failAndRelease(player, session, Component.translatable(LANG + "failed"));
            return;
        }
        if (current == null) {
            failAndRelease(player, session, Component.translatable(
                LANG + "expired"));
            return;
        }
        if (!current.confirmable()) {
            refresh(player, session, current);
            return;
        }
        if (!current.fingerprint().equals(session.preview().fingerprint())) {
            refresh(player, session, current.withStatus(Component.translatable(
                LANG + "conditions_changed")));
            return;
        }

        boolean success;
        Component message;
        try {
            var result = CargoTransferPreviewService.commit(player, level, session.draft());
            success = result.success();
            message = result.message();
        } catch (RuntimeException exception) {
            LOGGER.warn("Cargo confirmation {} did not complete normally", token, exception);
            failAndRelease(player, session, Component.translatable(LANG + "failed"));
            return;
        }

        if (!success) {
            failAndRelease(player, session, message);
            return;
        }
        release(session);
        CargoTransferOrderPacket resultPacket;
        try {
            resultPacket = CargoTransferPreviewService.resultPacket(player, level,
                session.draft(), session.token(), current, message);
        } catch (RuntimeException exception) {
            // The transaction is already committed. Never retry or report it as rolled back.
            LOGGER.warn("Cargo transaction {} committed but result projection failed", token, exception);
            resultPacket = current.withStatus(message).packet(terminalPos, token,
                CargoTransferOrderPacket.Phase.RESULT);
        }
        PacketDistributor.sendToPlayer(player, resultPacket);
        refreshTerminal(level, session);
    }

    public static void cancel(ServerPlayer player, UUID token) {
        if (player == null || token == null) return;
        synchronized (SESSION_LOCK) {
            removeSession(player.getUUID(), token);
        }
    }

    static UUID pendingToken(ServerPlayer player) {
        synchronized (SESSION_LOCK) {
            var session = SESSIONS.get(player.getUUID());
            return session == null ? null : session.token();
        }
    }

    private static void refresh(ServerPlayer player, Session old,
                                CargoTransferPreview preview) {
        long expiresAt = System.currentTimeMillis() + SESSION_LIFETIME_MILLIS;
        CargoTransferPreview delivered = preview;
        synchronized (SESSION_LOCK) {
            purgeExpired(System.currentTimeMillis());
            Claim existing = CLAIMS.get(old.assetKey());
            if (preview.confirmable() && existing != null
                && !existing.playerId().equals(old.playerId())) {
                delivered = preview.unavailable(Component.translatable(
                    LANG + "asset_busy"));
            }
            Session updated = new Session(old.token(), old.playerId(),
                old.draft(), delivered, old.assetKey(), expiresAt);
            SESSIONS.put(player.getUUID(), updated);
            if (delivered.confirmable()) {
                CLAIMS.put(updated.assetKey(), new Claim(updated.token(),
                    updated.playerId(), expiresAt));
            } else {
                Claim owned = CLAIMS.get(updated.assetKey());
                if (owned != null && owned.token().equals(updated.token())) {
                    CLAIMS.remove(updated.assetKey());
                }
            }
        }
        PacketDistributor.sendToPlayer(player, delivered.packet(
            old.draft().terminalPos(), old.token(),
            CargoTransferOrderPacket.Phase.PREVIEW));
    }

    private static boolean valid(ServerPlayer player, BlockPos terminalPos,
                                 UUID token, Session session) {
        if (session == null || !session.token().equals(token)
            || !session.draft().terminalPos().equals(terminalPos)
            || !session.assetKey().dimension().equals(
                player.serverLevel().dimension().location())
            || session.expiresAtMillis() < System.currentTimeMillis()
            || player.distanceToSqr(terminalPos.getX() + 0.5D,
                terminalPos.getY() + 0.5D, terminalPos.getZ() + 0.5D)
                > MAX_DISTANCE_SQUARED) return false;
        if (!player.serverLevel().getChunkSource().hasChunk(terminalPos.getX() >> 4, terminalPos.getZ() >> 4)) return false;
        BlockEntity blockEntity = player.serverLevel().getBlockEntity(terminalPos);
        if (blockEntity instanceof PlayerCargoTerminalBlockEntity loader) {
            return (session.draft().operation() == CargoTransferOrderPacket.Operation.LOAD
                ? loader.terminalType() == cn.or15.cargoverse.playertrade.PlayerCargoTerminalType.LOADER
                : loader.terminalType() == cn.or15.cargoverse.playertrade.PlayerCargoTerminalType.UNLOADER)
                && loader.isWorldUiStructureValid() && loader.isWorldUiInteractionAllowed(player)
                && loader.core() != null
                && session.draft().tradePointId().equals(loader.core().tradePointId().toString());
        }
        if (session.draft().operation()
            == CargoTransferOrderPacket.Operation.LOAD) {
            return blockEntity instanceof ContainerLoaderBlockEntity loader
                && session.draft().tradePointId().equals(
                    TradePointIds.normalize(loader.tradePointId()));
        }
        return blockEntity instanceof CargoUnloaderBlockEntity unloader
            && session.draft().tradePointId().equals(
                TradePointIds.normalize(unloader.getTradePointId()));
    }

    private static void expire(ServerPlayer player, BlockPos terminalPos, UUID token) {
        synchronized (SESSION_LOCK) {
            removeSession(player.getUUID(), token);
        }
        player.displayClientMessage(Component.translatable(LANG + "expired"),
            true);
        PacketDistributor.sendToPlayer(player, CargoTransferOrderPacket.unavailable(terminalPos, token,
            player.serverLevel().getChunkSource().hasChunk(terminalPos.getX() >> 4, terminalPos.getZ() >> 4)
                && player.serverLevel().getBlockEntity(terminalPos) instanceof CargoUnloaderBlockEntity
                ? CargoTransferOrderPacket.Operation.UNLOAD : CargoTransferOrderPacket.Operation.LOAD,
            Component.translatable(LANG + "expired")));
    }

    private static void failAndRelease(ServerPlayer player, Session session,
                                       Component message) {
        release(session);
        PacketDistributor.sendToPlayer(player, session.preview().unavailable(message).packet(
            session.draft().terminalPos(), session.token(),
            CargoTransferOrderPacket.Phase.FAILURE));
    }

    private static void release(Session session) {
        synchronized (SESSION_LOCK) {
            removeSession(session.playerId(), session.token());
        }
    }

    private static void removeSession(UUID playerId, UUID expectedToken) {
        Session removed = SESSIONS.get(playerId);
        if (removed == null || expectedToken != null
            && !removed.token().equals(expectedToken)) return;
        SESSIONS.remove(playerId);
        Claim claim = CLAIMS.get(removed.assetKey());
        if (claim != null && claim.token().equals(removed.token())) {
            CLAIMS.remove(removed.assetKey());
        }
    }

    private static void purgeExpired(long now) {
        SESSIONS.entrySet().removeIf(entry -> {
            Session session = entry.getValue();
            if (session.expiresAtMillis() >= now) return false;
            Claim claim = CLAIMS.get(session.assetKey());
            if (claim != null && claim.token().equals(session.token())) {
                CLAIMS.remove(session.assetKey());
            }
            return true;
        });
        CLAIMS.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis()
            < now);
    }

    private static void refreshTerminal(ServerLevel level, Session session) {
        BlockEntity blockEntity = level.getBlockEntity(
            session.draft().terminalPos());
        if (blockEntity instanceof ContainerLoaderBlockEntity loader) {
            loader.refreshTransferDisplay();
        } else if (blockEntity instanceof CargoUnloaderBlockEntity unloader) {
            unloader.refreshTransferDisplay();
        } else if (blockEntity instanceof PlayerCargoTerminalBlockEntity loader) {
            loader.refreshTransferDisplay();
        }
    }

    private record Session(UUID token, UUID playerId,
                           CargoTransferOrderDraft draft,
                           CargoTransferPreview preview, AssetKey assetKey,
                           long expiresAtMillis) {
    }

    private record AssetKey(ResourceLocation dimension, long containerId) {
    }

    private record Claim(UUID token, UUID playerId, long expiresAtMillis) {
    }

}
