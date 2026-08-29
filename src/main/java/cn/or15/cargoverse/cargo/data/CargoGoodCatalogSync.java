package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.network.CargoGoodCatalogPacket;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Login and /reload both replace the client's complete catalog, including removals. */
public final class CargoGoodCatalogSync {
    private CargoGoodCatalogSync() {}

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        var players = event.getPlayer() == null ? event.getPlayerList().getPlayers() : List.of(event.getPlayer());
        List<CargoGoodDefinition> goods = new ArrayList<>(CargoDataReloadListener.INSTANCE.get().goods());
        for (int offset = 0; offset < Math.max(1, goods.size()); offset += CargoGoodCatalogPacket.CHUNK_SIZE) {
            int end = Math.min(goods.size(), offset + CargoGoodCatalogPacket.CHUNK_SIZE);
            Map<String, CargoGoodPresentation> entries = new LinkedHashMap<>();
            for (int i = offset; i < end; i++) entries.put(goods.get(i).id().toString(), goods.get(i).presentation());
            var packet = new CargoGoodCatalogPacket(entries, offset == 0, end == goods.size());
            for (var player : players) PacketDistributor.sendToPlayer(player, packet);
        }
    }
}
