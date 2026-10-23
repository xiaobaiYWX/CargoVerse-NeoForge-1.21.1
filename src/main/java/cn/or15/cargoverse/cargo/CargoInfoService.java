package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.network.CargoInfoResponsePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class CargoInfoService {
    private CargoInfoService() {
    }

    public static void sendForBlock(ServerLevel level, ServerPlayer player, BlockPos pos, boolean showNotFound) {
        CargoContainerInstance instance = CargoInstanceRepository.get(level).findAt(pos);
        if (instance == null || instance.physical() == null) {
            if (showNotFound) {
                PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, List.of(
                    CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.not_found"),
                    CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.not_found_hint")
                )));
            } else {
                PacketDistributor.sendToPlayer(player, CargoInfoResponsePacket.empty());
            }
            return;
        }

        PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, buildInfoLines(level, instance)));
    }

    public static List<String> buildInfoLines(ServerLevel level, CargoContainerInstance instance) {
        List<String> lines = new ArrayList<>();
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(instance);
        List<String> affixKeys = info.affixNameKeys().isEmpty()
            ? List.of("item.cargoverse.cargo_info.affixes.none")
            : info.affixNameKeys();

        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.name", info.title()));
        lines.add(instance.load().isQuarantined()
            ? CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.quarantined")
            : info.hasCargo()
            ? CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.cargo", info.cargoName(), cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(instance.load().goodId(), info.cargoUnits()))
            : CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.empty_cargo"));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.purchase_price", info.purchasePrice()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.weight", CargoMassFormatter.format(info.mass())));
        lines.add("");
        lines.add(CargoInfoResponsePacket.trTicks("item.cargoverse.cargo_info.line.remaining_time",
            level == null ? -1L : info.remainingTimeTicks(level.getGameTime())));
        lines.add(CargoInfoResponsePacket.trList("item.cargoverse.cargo_info.line.affixes", affixKeys));
        lines.add("");
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.owner", CargoOwnerNameResolver.resolve(level, info.ownerId())));
        return lines;
    }

}

