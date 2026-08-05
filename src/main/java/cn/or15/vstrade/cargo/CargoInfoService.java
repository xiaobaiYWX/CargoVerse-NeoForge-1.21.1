package cn.or15.vstrade.cargo;

import cn.or15.vstrade.network.CargoInfoResponsePacket;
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
        CargoInstanceRepository.CargoInstance instance = CargoInstanceRepository.get(level).findAt(pos);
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

    public static List<String> buildInfoLines(ServerLevel level, CargoInstanceRepository.CargoInstance instance) {
        List<String> lines = new ArrayList<>();
        CargoBoxSavedData.CargoBoxEntry entry = instance.physical();
        CargoRuntimeSavedData.Entry runtimeEntry = instance.runtime();
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(level, instance.shipId(), entry, runtimeEntry);
        List<String> affixKeys = info.affixNameKeys().isEmpty()
            ? List.of("item.cargoverse.cargo_info.affixes.none")
            : info.affixNameKeys();

        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.name", info.title()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.level", info.cargoLevel()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.cargo_units", info.cargoUnits()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.purchase_price", info.purchasePriceText()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.currency", info.definitionCurrencyText()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.max_owned", info.maxOwned()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.weight", CargoMassFormatter.format(info.mass())));
        lines.add("");
        if (info.hasIntegrity()) {
            lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.integrity", info.integrityText()));
        }
        lines.add(CargoInfoResponsePacket.trTicks("item.cargoverse.cargo_info.line.remaining_time", info.remainingTimeTicks(level, runtimeEntry)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.status", info.statusArg()));
        lines.add(CargoInfoResponsePacket.trList("item.cargoverse.cargo_info.line.affixes", affixKeys));
        lines.add("");
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.owner", CargoOwnerNameResolver.resolve(level, entry.ownerId())));
        return lines;
    }

}

