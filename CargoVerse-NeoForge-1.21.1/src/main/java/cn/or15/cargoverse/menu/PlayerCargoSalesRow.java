package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.content.CargoName;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.trade.PlayerCargoSalesCatalogue;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Configured player quote per operation, with physical warehouse stock in native units. */
public record PlayerCargoSalesRow(String key, int stock, int operationStep, int currentPrice, Component name) {
    public PlayerCargoSalesRow {
        if (ResourceLocation.tryParse(key) == null || stock < 0 || operationStep <= 0 || currentPrice < 0)
            throw new IllegalArgumentException("Invalid player sales row");
    }
    public boolean soldOut() { return stock == 0; }
    public boolean unlimited() { return false; }
    public static PlayerCargoSalesRow from(PlayerCargoSalesCatalogue.Offer offer) {
        return new PlayerCargoSalesRow(offer.key(), offer.stock(), offer.operationStep(), offer.price(), offer.name());
    }
    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(key,256).writeVarInt(stock).writeVarInt(operationStep).writeVarInt(currentPrice);
        CargoName.write(buffer, name);
    }
    public static PlayerCargoSalesRow read(FriendlyByteBuf buffer) {
        return new PlayerCargoSalesRow(buffer.readUtf(256),buffer.readVarInt(),buffer.readVarInt(),buffer.readVarInt(),CargoName.read(buffer));
    }
}
