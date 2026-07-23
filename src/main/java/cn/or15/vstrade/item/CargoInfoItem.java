package cn.or15.vstrade.item;

import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoOwnerNameResolver;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoMassFormatter;
import cn.or15.vstrade.network.CargoInfoResponsePacket;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CargoInfoItem extends Item {
    public CargoInfoItem(Properties properties) {
        super(properties);
    }

    public static void sendForBlock(ServerLevel level, ServerPlayer player, BlockPos pos, boolean showNotFound) {
        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> entry = CargoPhysicsAdapters.current().findCargoBoxAt(level, metadata, pos);
        if (entry == null) {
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

        PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, buildInfoLines(level, entry.getKey(), entry.getValue())));
    }

    public static List<String> buildInfoLines(ServerLevel level, long cargoBoxId, CargoBoxSavedData.CargoBoxEntry entry) {
        List<String> lines = new ArrayList<>();
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(entry.presetId());
        CargoRuntimeSavedData.Entry runtimeEntry = findRuntimeEntry(level, cargoBoxId);
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(level, cargoBoxId, entry, runtimeEntry);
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
        lines.add(CargoInfoResponsePacket.trTicks("item.cargoverse.cargo_info.line.remaining_time", info.remainingTimeTicks(level, definition, entry, runtimeEntry)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.status", info.statusArg()));
        lines.add(CargoInfoResponsePacket.trList("item.cargoverse.cargo_info.line.affixes", affixKeys));
        lines.add("");
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.owner", CargoOwnerNameResolver.resolve(level, entry.ownerId())));
        return lines;
    }

    private static CargoRuntimeSavedData.Entry findRuntimeEntry(ServerLevel level, long cargoBoxId) {
        return CargoRuntimeSavedData.get(level).findByShipId(cargoBoxId);
    }
}

