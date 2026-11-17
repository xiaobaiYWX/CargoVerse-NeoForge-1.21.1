package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record PlayerCargoAcquisitionRow(String key, int remaining, int operationStep, int acquisitionPrice, boolean unlimited) {
    public PlayerCargoAcquisitionRow {
        if (ResourceLocation.tryParse(key)==null || remaining<0 || operationStep<1 || acquisitionPrice<0)
            throw new IllegalArgumentException("Invalid player acquisition quote");
    }
    public boolean soldOut() { return !unlimited && remaining==0; }
    public static List<PlayerCargoAcquisitionRow> project(PlayerTradePointBlockEntity core) {
        if (core==null || !core.isAvailable()) return List.of();
        var rows = new ArrayList<PlayerWarehouseRow>();
        core.listingSnapshot().stream().map(PlayerWarehouseRow::fromListing).forEach(rows::add);
        rows.addAll(core.fluidWarehouseRows());rows.addAll(core.livingWarehouseRows());
        return rows.stream().filter(PlayerWarehouseRow::purchasesEnabled)
            .sorted(Comparator.comparing(PlayerWarehouseRow::cargoGoodId))
            .map(row -> new PlayerCargoAcquisitionRow(row.cargoGoodId(),row.purchasableUnits(),row.operationStep(),row.purchasePrice(),
                cn.or15.cargoverse.cargo.content.CargoSelectors.kind(row.cargoGoodId())==cn.or15.cargoverse.cargo.content.CargoKind.LIVING && row.capacity()==Integer.MAX_VALUE)).toList();
    }
    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(key,256).writeVarInt(remaining).writeVarInt(operationStep).writeVarInt(acquisitionPrice).writeBoolean(unlimited);
    }
    public static PlayerCargoAcquisitionRow read(FriendlyByteBuf buffer) {
        return new PlayerCargoAcquisitionRow(buffer.readUtf(256),buffer.readVarInt(),buffer.readVarInt(),buffer.readVarInt(),buffer.readBoolean());
    }
}
