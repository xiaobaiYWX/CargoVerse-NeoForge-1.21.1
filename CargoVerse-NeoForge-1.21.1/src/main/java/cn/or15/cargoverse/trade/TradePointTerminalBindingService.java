package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.CargoLocatorBlock;
import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.block.LicenseRegistrationTerminalPlaceholderBlock;
import cn.or15.cargoverse.block.TradePointDisplayPanelBlock;
import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.network.ServerPacketValidation;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.worldui.WorldUiController;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Discovers and binds static natural trade-point terminals for the administrator menu. */
public final class TradePointTerminalBindingService {
    public static final int RANGE = 128;
    public static final int MAX_STATIONS = 64;
    private static final int RANGE_SQUARED = RANGE * RANGE;
    private static final String INITIALIZED = "CargoVerseTradeBindingInitialized";

    public static boolean recognizes(BlockState state) {
        return state.getBlock() instanceof TradePointDisplayPanelBlock
            || state.getBlock() instanceof ContainerLoaderBlock
            || state.getBlock() instanceof CargoUnloaderBlock
            || state.getBlock() instanceof CargoLocatorBlock
            || state.getBlock() instanceof WarehouseInformationCabinetBlock
            || state.getBlock() instanceof CargoManufacturingPlatformBlock
            || (state.getBlock() instanceof LicenseRegistrationTerminalPlaceholderBlock registration
                && !registration.creativeOnly());
    }

    public static BlockEntity resolve(ServerPlayer player, BlockPos clicked, BlockState state) {
        if (!player.isAlive() || !ServerPacketValidation.canEditAdministrativeBlock(player, clicked)) return null;
        BlockEntity terminal = resolve(player.serverLevel(), clicked, state);
        return canEdit(player, terminal) ? terminal : null;
    }

    public static boolean canEdit(ServerPlayer player, BlockEntity terminal) {
        if (!(terminal instanceof TradePointInstanceBindingTarget)
            || !player.isAlive() || terminal.isRemoved() || terminal.getLevel() != player.serverLevel()) return false;
        if (terminal instanceof LicenseRegistrationTerminalBlockEntity registration
            && registration.creativeOnly()) return false;
        ServerLevel level = player.serverLevel();
        BlockPos pos = terminal.getBlockPos();
        if (!ServerPacketValidation.canEditAdministrativeBlock(player, pos)
            || level.getBlockEntity(pos) != terminal
            || !PlayerTradeFacilityAccess.isStatic(level, pos)) return false;
        if (terminal instanceof WorldUiController controller
            && !controller.isWorldUiStructureValid()) return false;
        return true;
    }

    public static List<Station> nearby(ServerLevel level, BlockEntity terminal) {
        BlockPos origin = terminal.getBlockPos();
        var data = TradePointEconomySavedData.get(level);
        List<Station> stations = new ArrayList<>();
        for (int x = (origin.getX() - RANGE) >> 4; x <= ((origin.getX() + RANGE) >> 4); x++) {
            for (int z = (origin.getZ() - RANGE) >> 4; z <= ((origin.getZ() + RANGE) >> 4); z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof TradePointInformationCabinetBlockEntity core)
                        || !canBindTo(level, terminal, core, data.registrationFor(core.tradePointId()))) continue;
                    var definition = TradePointDefinitionReloadListener.INSTANCE.get(core.tradePointDefinitionId());
                    stations.add(new Station(core.tradePointId(), definition.displayName(),
                        (int) origin.distSqr(core.getBlockPos())));
                }
            }
        }
        return stations.stream().sorted(Comparator.comparingInt(Station::distanceSquared)
            .thenComparing(Station::id)).limit(MAX_STATIONS).toList();
    }

    public static boolean setBinding(ServerPlayer player, BlockEntity terminal, String id) {
        if (!canEdit(player, terminal)) return false;
        var level = player.serverLevel();
        if (!id.isBlank()) {
            var newCore = loadedCore(level, id);
            var registration = TradePointEconomySavedData.get(level).registrationFor(id);
            if (newCore == null || !canBindTo(level, terminal, newCore, registration)) return false;
        }
        return writeBinding(terminal, id);
    }

    public static boolean needsInitialization(BlockEntity terminal) {
        return terminal instanceof TradePointInstanceBindingTarget target
            && !(terminal instanceof LicenseRegistrationTerminalBlockEntity registration
                && registration.creativeOnly())
            && !terminal.getPersistentData().getBoolean(INITIALIZED)
            && target.boundTradePointInstanceId().isBlank();
    }

    /** Fills a freshly placed structure part. World generation only edits its own block entity. */
    public static boolean initializeGenerated(BlockEntity terminal, String id) {
        return !id.isBlank() && needsInitialization(terminal) && writeBinding(terminal, id);
    }

    private static boolean writeBinding(BlockEntity terminal, String id) {
        var target = (TradePointInstanceBindingTarget) terminal;
        String previous = target.boundTradePointInstanceId();
        var data = terminal.getLevel() instanceof ServerLevel level ? TradePointEconomySavedData.get(level) : null;
        var pos = terminal.getBlockPos();
        if (data != null && !id.isBlank() && !data.addTerminal(id, pos)) return false;
        if (!previous.equals(id)) {
            target.bindTradePointInstance(id);
            if (!id.equals(target.boundTradePointInstanceId())) {
                if (data != null) data.removeTerminal(id, pos);
                return false;
            }
            if (data != null) data.removeTerminal(previous, pos);
        }
        terminal.getPersistentData().putBoolean(INITIALIZED, true);
        terminal.setChanged();
        return true;
    }

    public static void trackLoaded(BlockEntity terminal) {
        if (!(terminal.getLevel() instanceof ServerLevel level)
            || !(terminal instanceof TradePointInstanceBindingTarget target)) return;
        String id = target.boundTradePointInstanceId();
        if (id.isBlank()) return;
        var data = TradePointEconomySavedData.get(level);
        var registration = data.registrationFor(id);
        if (registration != null && registration.dimensionId().equals(level.dimension().location().toString()))
            data.addTerminal(id, terminal.getBlockPos());
    }

    public static void removeLoadedTerminal(BlockEntity terminal) {
        if (terminal.getLevel() instanceof ServerLevel level
            && terminal instanceof TradePointInstanceBindingTarget target) {
            TradePointEconomySavedData.get(level).removeTerminal(target.boundTradePointInstanceId(), terminal.getBlockPos());
        }
    }

    public static void unbindLoadedTerminals(ServerLevel level, String id) {
        for (BlockPos pos : TradePointEconomySavedData.get(level).boundTerminals(id)) {
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockEntity terminal = level.getBlockEntity(pos);
            if (terminal instanceof TradePointInstanceBindingTarget target && id.equals(target.boundTradePointInstanceId()))
                writeBinding(terminal, "");
        }
    }

    private static boolean canBindTo(ServerLevel level, BlockEntity terminal,
                                     TradePointInformationCabinetBlockEntity core,
                                     TradePointRegistration registration) {
        ResourceLocation definition = ResourceLocation.tryParse(core.tradePointDefinitionId());
        return !core.isRemoved() && core.isWorldUiStructureValid()
            && terminal.getBlockPos().distSqr(core.getBlockPos()) <= RANGE_SQUARED
            && registration != null && core.getBlockPos().equals(registration.pos())
            && core.tradePointDefinitionId().equals(registration.definitionId())
            && level.dimension().location().toString().equals(registration.dimensionId())
            && definition != null && TradePointDefinitionReloadListener.INSTANCE.contains(definition)
            && PlayerTradeFacilityAccess.isStatic(level, core.getBlockPos());
    }


    private static TradePointInformationCabinetBlockEntity loadedCore(ServerLevel level, String id) {
        if (id.isBlank()) return null;
        var registration = TradePointEconomySavedData.get(level).registrationFor(id);
        if (registration == null || !level.dimension().location().toString().equals(registration.dimensionId())
            || !level.hasChunk(registration.pos().getX() >> 4, registration.pos().getZ() >> 4)) return null;
        return level.getBlockEntity(registration.pos()) instanceof TradePointInformationCabinetBlockEntity core
            && id.equals(core.tradePointId()) ? core : null;
    }

    public record Station(String id, String name, int distanceSquared) {}

    private static BlockEntity resolve(ServerLevel level, BlockPos pos,
                                       BlockState state) {
        BlockPos controller = switch (state.getBlock()) {
            case TradePointDisplayPanelBlock ignored ->
                TradePointDisplayPanelBlock.findController(level, pos, state);
            case ContainerLoaderBlock ignored ->
                ContainerLoaderBlock.controllerPosition(pos, state);
            case CargoUnloaderBlock ignored ->
                CargoUnloaderBlock.controllerPosition(pos, state);
            case WarehouseInformationCabinetBlock ignored ->
                WarehouseInformationCabinetBlock.controllerPosition(pos, state);
            case CargoManufacturingPlatformBlock ignored ->
                CargoManufacturingPlatformBlock.controllerPosition(pos, state);
            case LicenseRegistrationTerminalPlaceholderBlock ignored ->
                LicenseRegistrationTerminalPlaceholderBlock.controllerPosition(
                    pos, state);
            case CargoLocatorBlock ignored -> pos;
            default -> null;
        };
        return controller == null || !level.hasChunk(controller.getX() >> 4, controller.getZ() >> 4)
            ? null : level.getBlockEntity(controller);
    }

    private TradePointTerminalBindingService() {}
}
