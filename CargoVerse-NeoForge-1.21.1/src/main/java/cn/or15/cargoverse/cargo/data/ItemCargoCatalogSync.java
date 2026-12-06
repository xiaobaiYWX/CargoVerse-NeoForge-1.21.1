package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.network.ItemCargoCatalogPacket;
import cn.or15.cargoverse.network.ItemCargoClassificationsPacket;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Login and /reload both replace the client's complete catalog, including removals. */
public final class ItemCargoCatalogSync {
    private ItemCargoCatalogSync() {}

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        var players = event.getPlayer() == null ? event.getPlayerList().getPlayers() : List.of(event.getPlayer());
        var classifications = CargoDataReloadListener.INSTANCE.get().rules().classifications();
        var items = new ArrayList<>(classifications.overrides().entrySet());
        for (int offset = 0; offset < Math.max(1, items.size()); offset += ItemCargoClassificationsPacket.CHUNK_SIZE) {
            int end = Math.min(items.size(), offset + ItemCargoClassificationsPacket.CHUNK_SIZE);
            var entries = new LinkedHashMap<ResourceLocation, CargoClass>();
            var details = new LinkedHashMap<ResourceLocation, ItemCargoClassifications.Detail>();
            for (int i = offset; i < end; i++) entries.put(items.get(i).getKey(), items.get(i).getValue());
            entries.keySet().forEach(id -> {
                var detail = classifications.details().get(id);
                if (detail != null) details.put(id, detail);
            });
            var packet = new ItemCargoClassificationsPacket(
                new ItemCargoClassifications(classifications.defaultClass(), entries, details), offset == 0, end == items.size());
            for (var player : players) PacketDistributor.sendToPlayer(player, packet);
        }
        List<ItemCargoOption> goods = new ArrayList<>(CargoDataReloadListener.INSTANCE.get().knownVariants());
        for (int offset = 0; offset < Math.max(1, goods.size()); offset += ItemCargoCatalogPacket.CHUNK_SIZE) {
            int end = Math.min(goods.size(), offset + ItemCargoCatalogPacket.CHUNK_SIZE);
            Map<String, ItemCargoPresentation> entries = new LinkedHashMap<>();
            for (int i = offset; i < end; i++) entries.put(goods.get(i).id().toString(), goods.get(i).presentation());
            var packet = new ItemCargoCatalogPacket(entries, offset == 0, end == goods.size());
            for (var player : players) PacketDistributor.sendToPlayer(player, packet);
        }
    }
}
