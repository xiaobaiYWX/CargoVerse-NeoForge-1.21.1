package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class ServerPacketValidation {
    private ServerPacketValidation() {}

    public static boolean loaded(ServerPlayer player, BlockPos pos) {
        return player != null && pos != null && player.serverLevel().hasChunk(
            SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public static boolean menu(ServerPlayer player, BlockPos pos, Class<? extends AbstractContainerMenu> type) {
        if (!loaded(player, pos) || !type.isInstance(player.containerMenu) || !player.containerMenu.stillValid(player)) {
            return false;
        }
        BlockPos menuPos = position(player.containerMenu);
        return pos.equals(menuPos);
    }

    private static BlockPos position(AbstractContainerMenu menu) {
        if (menu instanceof TradePointTerminalMenu value) return value.getBlockPos();
        if (menu instanceof ShopTerminalMenu value) return value.getBlockPos();
        if (menu instanceof ShipIdentifierMenu value) return value.getBlockPos();
        if (menu instanceof ShipSensorMenu value) return value.getBlockPos();
        if (menu instanceof ShippingTerminalMenu value) return value.getBlockPos();
        if (menu instanceof CargoHandlingTerminalMenu value) return value.getBlockPos();
        if (menu instanceof CargoLoadingTerminalMenu value) return value.getBlockPos();
        if (menu instanceof CargoSpawnerMenu value) return value.getBlockPos();
        return null;
    }
}
