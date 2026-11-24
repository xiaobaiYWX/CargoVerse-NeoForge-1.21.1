package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.block.CargoLocatorBlock;
import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.block.ItemVendingMachineBlock;
import cn.or15.cargoverse.block.LicenseRegistrationTerminalPlaceholderBlock;
import cn.or15.cargoverse.block.TradePointInformationCabinetBlock;
import cn.or15.cargoverse.block.TradePointDisplayPanelBlock;
import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.terminalconnection.TerminalConnectionSessionService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Connector authority for manually placed, non-player trade-point terminals. */
public final class TradePointTerminalBindingService {
    public static boolean recognizes(BlockState state) {
        return state.getBlock() instanceof TradePointInformationCabinetBlock
            || state.getBlock() instanceof TradePointDisplayPanelBlock
            || state.getBlock() instanceof ContainerLoaderBlock
            || state.getBlock() instanceof CargoUnloaderBlock
            || state.getBlock() instanceof CargoLocatorBlock
            || state.getBlock() instanceof WarehouseInformationCabinetBlock
            || state.getBlock() instanceof ItemVendingMachineBlock
            || state.getBlock() instanceof CargoManufacturingPlatformBlock
            || state.getBlock()
                instanceof LicenseRegistrationTerminalPlaceholderBlock;
    }

    public static void use(ServerPlayer player, BlockPos clickedPos,
                           BlockState clickedState) {
        ServerLevel level = player.serverLevel();
        if (!CargoVerseAdminModeSavedData.get(level)
            .isEnabled(player.getUUID())) {
            message(player, "admin_only");
            return;
        }
        BlockEntity resolved = resolve(level, clickedPos, clickedState);
        if (resolved instanceof TradePointInformationCabinetBlockEntity core) {
            useCore(player, core);
            return;
        }
        if (!(resolved instanceof TradePointInstanceBindingTarget target)) {
            message(player, "invalid_target");
            return;
        }
        if (player.isShiftKeyDown()) unbind(player, resolved, target);
        else bind(player, resolved, target);
    }

    private static void useCore(ServerPlayer player,
        TradePointInformationCabinetBlockEntity core) {
        if (player.isShiftKeyDown()) {
            if (core.isStructureLocked()) {
                message(player, "structure_locked");
                return;
            }
            core.unbindAllManualTerminals();
            message(player, "all_unbound");
            return;
        }
        TerminalConnectionSessionService.selectRegular(player, core);
        message(player, "core_selected", core.tradePointDisplayName().isBlank()
            ? core.tradePointId() : core.tradePointDisplayName());
    }

    private static void bind(ServerPlayer player, BlockEntity blockEntity,
                             TradePointInstanceBindingTarget target) {
        TradePointInformationCabinetBlockEntity core =
            TerminalConnectionSessionService.selectedRegularCore(player);
        if (core == null) {
            message(player, "no_core_selected");
            return;
        }
        boolean supply = blockEntity instanceof CargoUnloaderBlockEntity unloader && unloader.isSupply();
        String current = target.boundTradePointInstanceId();
        if ((core.isStructureLocked() && !supply) || isStructureLocked(player.serverLevel(), current)) {
            message(player, "structure_locked");
            return;
        }
        if (!current.isBlank()) {
            if (current.equals(core.tradePointId())) {
                core.addManuallyBoundTerminal(blockEntity.getBlockPos());
                message(player, "already_bound_current");
            } else {
                message(player, "already_bound_other");
            }
            return;
        }
        if (blockEntity.getBlockPos().distSqr(core.getBlockPos())
            > TerminalConnectionSessionService
                .REGULAR_BINDING_RANGE_SQUARED) {
            message(player, "too_far");
            return;
        }
        target.bindTradePointInstance(core.tradePointId());
        if (!core.tradePointId().equals(target.boundTradePointInstanceId())) {
            message(player, "bind_failed");
            return;
        }
        if (!core.addManuallyBoundTerminal(blockEntity.getBlockPos())) {
            target.unbindTradePointInstance();
            message(player, "bind_failed");
            return;
        }
        message(player, "bound");
    }

    private static void unbind(ServerPlayer player, BlockEntity blockEntity,
                               TradePointInstanceBindingTarget target) {
        String current = target.boundTradePointInstanceId();
        if (current.isBlank()) {
            message(player, "not_bound");
            return;
        }
        if (isStructureLocked(player.serverLevel(), current)) {
            message(player, "structure_locked");
            return;
        }
        TradePointInformationCabinetBlockEntity core = resolveCore(
            player.serverLevel(), current);
        target.unbindTradePointInstance();
        if (core != null) {
            core.removeManuallyBoundTerminal(blockEntity.getBlockPos());
        }
        message(player, "unbound");
    }

    private static boolean isStructureLocked(ServerLevel level, String id) {
        return !id.isBlank() && TradePointStructureInstanceSavedData.get(level)
            .isGeneratedStructureInstance(id);
    }

    private static TradePointInformationCabinetBlockEntity resolveCore(
        ServerLevel level, String tradePointId) {
        TradePointRegistration registration = TradePointEconomySavedData.get(level)
            .registrationFor(TradePointIds.effective(tradePointId));
        if (registration == null
            || !level.dimension().location().toString().equals(
                registration.dimensionId())) return null;
        return level.getBlockEntity(registration.pos())
            instanceof TradePointInformationCabinetBlockEntity core ? core : null;
    }

    private static BlockEntity resolve(ServerLevel level, BlockPos pos,
                                       BlockState state) {
        BlockPos controller = switch (state.getBlock()) {
            case TradePointInformationCabinetBlock ignored ->
                TradePointInformationCabinetBlock.controllerPosition(pos, state);
            case TradePointDisplayPanelBlock ignored ->
                TradePointDisplayPanelBlock.findController(level, pos, state);
            case ContainerLoaderBlock ignored ->
                ContainerLoaderBlock.controllerPosition(pos, state);
            case CargoUnloaderBlock ignored ->
                CargoUnloaderBlock.controllerPosition(pos, state);
            case WarehouseInformationCabinetBlock ignored ->
                WarehouseInformationCabinetBlock.controllerPosition(pos, state);
            case ItemVendingMachineBlock ignored ->
                ItemVendingMachineBlock.controllerPosition(pos, state);
            case CargoManufacturingPlatformBlock ignored ->
                CargoManufacturingPlatformBlock.controllerPosition(pos, state);
            case LicenseRegistrationTerminalPlaceholderBlock ignored ->
                LicenseRegistrationTerminalPlaceholderBlock.controllerPosition(
                    pos, state);
            case CargoLocatorBlock ignored -> pos;
            default -> null;
        };
        return controller == null ? null : level.getBlockEntity(controller);
    }

    private static void message(ServerPlayer player, String suffix,
                                Object... arguments) {
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.terminal_connector." + suffix, arguments), true);
    }

    private TradePointTerminalBindingService() {}
}
