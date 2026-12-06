package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.IdentityHashMap;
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
    private static final Map<MinecraftServer, State> STATES = new IdentityHashMap<>();

    private CargoTransferOrderService() {
    }

    public static boolean openLoading(ServerPlayer player,
                                      ContainerLoaderBlockEntity loader) {
        if (!canInteract(player, loader)) return false;
        ServerLevel level = player.serverLevel();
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
        if (!canInteract(player, unloader)) return false;
        ServerLevel level = player.serverLevel();
        CargoUnloaderDisplaySnapshot display = unloader.display();
        if (!display.hasContainer() || !display.hasCargo()) {
            player.displayClientMessage(Component.translatable(
                UNLOAD_REASON + "empty"), true);
            return false;
        }
        var operation = unloader.isSupply() ? CargoTransferOrderPacket.Operation.SUPPLY : CargoTransferOrderPacket.Operation.UNLOAD;
        var draft=CargoTransferOrderDraft.forSelection(operation,
            unloader.getBlockPos(),unloader.getTradePointId(),display.containerId(),display.cargoGood(),display.requestedUnits());
        var preview=CargoTransferPreviewService.create(player,level,draft);
        if(preview==null)return false;
        if(!preview.confirmable()) {
            player.displayClientMessage(preview.status(),true);
            return false;
        }
        return open(player,draft,level);
    }

    public static boolean openLoading(ServerPlayer player, PlayerCargoTerminalBlockEntity loader) {
        if (!canInteract(player, loader) || loader.core() == null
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
        if(!canInteract(player, terminal) || terminal.core()==null || !terminal.isWorldUiStructureValid()
            || !terminal.isWorldUiInteractionAllowed(player)) return false;
        var display=terminal.unloaderDisplay();
        if(!display.hasContainer() || !display.hasCargo()) return false;
        var draft = CargoTransferOrderDraft.forSelection(CargoTransferOrderPacket.Operation.UNLOAD,terminal.getBlockPos(),
            terminal.core().tradePointId().toString(),display.containerId(),display.cargoGood(),display.requestedUnits());
        var preview = CargoTransferPreviewService.create(player,player.serverLevel(),draft);
        if (preview == null) return false;
        if (!preview.confirmable()) {
            player.displayClientMessage(preview.status(),true);
            return false;
        }
        return open(player,draft,player.serverLevel());
    }

    /** Immediate management operations must not bypass a pending public confirmation, even for its owner. */
    public static boolean availableForImmediateTransfer(ServerLevel level, long containerId) {
        synchronized (SESSION_LOCK) {
            var state = STATES.get(level.getServer());
            if (state == null) return true;
            purgeExpired(state, System.currentTimeMillis());
            return !state.claims.containsKey(containerId);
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
        long assetKey = draft.containerId();
        BlockEntity terminal = level.getBlockEntity(draft.terminalPos());
        synchronized (SESSION_LOCK) {
            State state = STATES.computeIfAbsent(level.getServer(), ignored -> new State());
            purgeExpired(state, System.currentTimeMillis());
            removeSession(state, player.getUUID(), null);
            Claim existing = state.claims.get(assetKey);
            if (existing != null && !existing.playerId().equals(player.getUUID())) {
                player.displayClientMessage(Component.translatable(
                    LANG + "asset_busy"), true);
                return false;
            }
            Session session = new Session(token, player, player.connection, level, terminal, draft,
                preview, assetKey, expiresAt);
            state.sessions.put(player.getUUID(), session);
            if (preview.confirmable()) {
                state.claims.put(assetKey, new Claim(token, player.getUUID(), expiresAt));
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
            State state = STATES.get(player.getServer());
            if (state == null) return;
            purgeExpired(state, System.currentTimeMillis());
            session = state.sessions.get(player.getUUID());
        }
        if (!valid(player, terminalPos, token, session)) {
            expire(player, terminalPos, token, session);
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
        if (session.draft().operation() == CargoTransferOrderPacket.Operation.SUPPLY
            && !current.nativeFingerprint().equals(session.preview().nativeFingerprint())) {
            failAndRelease(player, session, Component.translatable("trade_point.cargoverse.supply.changed"));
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
        try {
            cn.or15.cargoverse.trade.visual.CargoDroneVisuals.committed(level,terminalPos,session.draft().containerId());
        } catch(RuntimeException exception) {
            // Cosmetic failure must never undo a committed transaction or request a retry.
            LOGGER.warn("Cargo transaction {} committed but drone receipt failed",token,exception);
        }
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
            State state = STATES.get(player.getServer());
            if (state != null) {
                Session session = state.sessions.get(player.getUUID());
                if (session != null && session.player() == player && session.connection() == player.connection)
                    removeSession(state, player.getUUID(), token);
            }
        }
    }

    private static void refresh(ServerPlayer player, Session old,
                                CargoTransferPreview preview) {
        long expiresAt = System.currentTimeMillis() + SESSION_LIFETIME_MILLIS;
        CargoTransferPreview delivered = preview;
        synchronized (SESSION_LOCK) {
            State state = STATES.get(player.getServer());
            if (state == null || state.sessions.get(player.getUUID()) != old) return;
            purgeExpired(state, System.currentTimeMillis());
            Claim existing = state.claims.get(old.assetKey());
            if (preview.confirmable() && existing != null
                && !existing.playerId().equals(old.player().getUUID())) {
                delivered = preview.unavailable(Component.translatable(
                    LANG + "asset_busy"));
            }
            Session updated = new Session(old.token(), old.player(), old.connection(), old.level(), old.terminal(),
                old.draft(), delivered, old.assetKey(), expiresAt);
            state.sessions.put(player.getUUID(), updated);
            if (delivered.confirmable()) {
                state.claims.put(updated.assetKey(), new Claim(updated.token(),
                    updated.player().getUUID(), expiresAt));
            } else {
                Claim owned = state.claims.get(updated.assetKey());
                if (owned != null && owned.token().equals(updated.token())) {
                    state.claims.remove(updated.assetKey());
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
            || session.player() != player || session.connection() != player.connection
            || session.level() != player.serverLevel()
            || !canInteract(player, session.terminal())
            || !session.draft().terminalPos().equals(terminalPos)
            || session.expiresAtMillis() < System.currentTimeMillis()) return false;
        ServerLevel level = player.serverLevel();
        BlockEntity blockEntity = level.getBlockEntity(terminalPos);
        if (session.draft().operation() == CargoTransferOrderPacket.Operation.SUPPLY) {
            return blockEntity instanceof CargoUnloaderBlockEntity terminal && terminal.isSupply()
                && matchesSelection(session, terminal.selectedContainer(level))
                && session.draft().tradePointId().equals(terminal.getTradePointId());
        }
        if (blockEntity instanceof PlayerCargoTerminalBlockEntity loader) {
            return (session.draft().operation() == CargoTransferOrderPacket.Operation.LOAD
                ? loader.terminalType() == cn.or15.cargoverse.playertrade.PlayerCargoTerminalType.LOADER
                : loader.terminalType() == cn.or15.cargoverse.playertrade.PlayerCargoTerminalType.UNLOADER)
                && loader.isWorldUiStructureValid() && loader.isWorldUiInteractionAllowed(player)
                && loader.core() != null
                && matchesSelection(session, loader.selectedContainer(level))
                && session.draft().tradePointId().equals(loader.core().tradePointId().toString());
        }
        if (session.draft().operation()
            == CargoTransferOrderPacket.Operation.LOAD) {
            return blockEntity instanceof ContainerLoaderBlockEntity loader
                && matchesSelection(session, loader.selectedContainer(level))
                && session.draft().tradePointId().equals(
                    TradePointIds.normalize(loader.tradePointId()));
        }
        return blockEntity instanceof CargoUnloaderBlockEntity unloader && !unloader.isSupply()
            && matchesSelection(session, unloader.selectedContainer(level))
            && session.draft().tradePointId().equals(
                TradePointIds.normalize(unloader.getTradePointId()));
    }

    private static boolean matchesSelection(Session session, cn.or15.cargoverse.cargo.CargoContainerInstance asset) {
        return asset != null && session.draft().containerId() == asset.containerId();
    }

    private static void expire(ServerPlayer player, BlockPos terminalPos, UUID token, Session expected) {
        synchronized (SESSION_LOCK) {
            State state = STATES.get(player.getServer());
            if (state != null) {
                Session session = state.sessions.get(player.getUUID());
                if (session != null && session.player() == player && session.connection() == player.connection)
                    removeSession(state, player.getUUID(), token);
            }
        }
        player.displayClientMessage(Component.translatable(LANG + "expired"),
            true);
        PacketDistributor.sendToPlayer(player, CargoTransferOrderPacket.unavailable(terminalPos, token,
            expected != null && expected.token().equals(token) ? expected.draft().operation()
                : player.serverLevel().getChunkSource().hasChunk(terminalPos.getX() >> 4, terminalPos.getZ() >> 4)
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
            State state = STATES.get(session.level().getServer());
            if (state != null) removeSession(state, session.player().getUUID(), session.token());
        }
    }

    private static void removeSession(State state, UUID playerId, UUID expectedToken) {
        Session removed = state.sessions.get(playerId);
        if (removed == null || expectedToken != null
            && !removed.token().equals(expectedToken)) return;
        state.sessions.remove(playerId);
        Claim claim = state.claims.get(removed.assetKey());
        if (claim != null && claim.token().equals(removed.token())) {
            state.claims.remove(removed.assetKey());
        }
    }

    private static void purgeExpired(State state, long now) {
        state.sessions.entrySet().removeIf(entry -> {
            Session session = entry.getValue();
            if (session.expiresAtMillis() >= now) return false;
            Claim claim = state.claims.get(session.assetKey());
            if (claim != null && claim.token().equals(session.token())) {
                state.claims.remove(session.assetKey());
            }
            return true;
        });
        state.claims.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis()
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

    /** Only loaded, live controller instances may create or redeem a confirmation. */
    private static boolean canInteract(ServerPlayer player, BlockEntity terminal) {
        if (player == null || terminal == null || !player.isAlive() || player.isSpectator()
            || terminal.isRemoved() || terminal.getLevel() != player.serverLevel()) return false;
        BlockPos pos = terminal.getBlockPos();
        var level = player.serverLevel();
        return player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= MAX_DISTANCE_SQUARED
            && level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
            && level.getBlockEntity(pos) == terminal;
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        clearPlayer(event);
    }

    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        clearPlayer(event);
    }

    private static void clearPlayer(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        synchronized (SESSION_LOCK) {
            State state = STATES.get(player.getServer());
            if (state == null) return;
            var session = state.sessions.get(player.getUUID());
            if (session != null && session.player() == player)
                removeSession(state, player.getUUID(), session.token());
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        synchronized (SESSION_LOCK) { STATES.remove(event.getServer()); }
    }

    /** Expired confirmations must release assets even when no player opens another GUI. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        synchronized (SESSION_LOCK) {
            var state = STATES.get(server);
            if (state != null) purgeExpired(state, System.currentTimeMillis());
        }
    }

    private record Session(UUID token, ServerPlayer player, ServerGamePacketListenerImpl connection,
                           ServerLevel level, BlockEntity terminal, CargoTransferOrderDraft draft,
                           CargoTransferPreview preview, long assetKey, long expiresAtMillis) {
    }

    private static final class State {
        private final Map<UUID, Session> sessions = new HashMap<>();
        private final Map<Long, Claim> claims = new HashMap<>();
    }

    private record Claim(UUID token, UUID playerId, long expiresAtMillis) {
    }

}
