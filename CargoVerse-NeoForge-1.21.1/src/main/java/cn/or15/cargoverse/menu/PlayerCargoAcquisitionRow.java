package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.content.CargoName;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record PlayerCargoAcquisitionRow(String key, int remaining, int operationStep, int acquisitionPrice, boolean unlimited, Component name) {
    public PlayerCargoAcquisitionRow {
        if (ResourceLocation.tryParse(key)==null || remaining<0 || operationStep<1 || acquisitionPrice<0)
            throw new IllegalArgumentException("Invalid player acquisition quote");
    }
    public boolean soldOut() { return !unlimited && remaining==0; }
    public static List<PlayerCargoAcquisitionRow> project(PlayerCargoTerminalBlockEntity core) {
        if (core==null || core.isRemoved()) return List.of();
        var rows = new ArrayList<PlayerWarehouseRow>();
        core.inventory().listingSnapshot().stream().map(PlayerWarehouseRow::fromListing).forEach(rows::add);
        rows.addAll(core.inventory().fluidWarehouseRows());rows.addAll(core.inventory().livingWarehouseRows());
        return rows.stream().filter(PlayerWarehouseRow::purchasesEnabled)
            .sorted(Comparator.comparing(PlayerWarehouseRow::cargoGoodId))
            .map(row -> new PlayerCargoAcquisitionRow(row.cargoGoodId(),row.purchasableUnits(),row.operationStep(),row.purchasePrice(),
                cn.or15.cargoverse.cargo.content.CargoSelectors.kind(row.cargoGoodId())==cn.or15.cargoverse.cargo.content.CargoKind.LIVING && row.capacity()==Integer.MAX_VALUE, row.displayName())).toList();
    }
    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(key,256).writeVarInt(remaining).writeVarInt(operationStep).writeVarInt(acquisitionPrice).writeBoolean(unlimited);
        CargoName.write(buffer, name);
    }
    public static PlayerCargoAcquisitionRow read(FriendlyByteBuf buffer) {
        return new PlayerCargoAcquisitionRow(buffer.readUtf(256),buffer.readVarInt(),buffer.readVarInt(),buffer.readVarInt(),buffer.readBoolean(),CargoName.read(buffer));
    }
}
