package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies one row from the owner-only player warehouse configuration screen. */
public record UpdatePlayerTradeListingPacket(BlockPos pos, String cargoGoodId,
                                              boolean saleMode, int unitPrice,
                                              int thresholdUnits,
                                              int minimumIntegrity)
    implements CustomPacketPayload {
    private static final int MAX_ID_LENGTH = 256;
    public static final Type<UpdatePlayerTradeListingPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_player_trade_listing"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdatePlayerTradeListingPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdatePlayerTradeListingPacket::decode);

    public UpdatePlayerTradeListingPacket {
        pos = pos.immutable();
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId.trim();
        unitPrice = Math.max(0, unitPrice);
        thresholdUnits = Math.clamp(thresholdUnits, 0,
            PlayerTradeListing.MAX_CAPACITY);
        minimumIntegrity = Math.clamp(minimumIntegrity, 0, 100);
    }

    @Override public Type<UpdatePlayerTradeListingPacket> type() { return TYPE; }

    private static void encode(UpdatePlayerTradeListingPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.cargoGoodId, MAX_ID_LENGTH);
        buffer.writeBoolean(packet.saleMode);
        buffer.writeVarInt(packet.unitPrice);
        buffer.writeVarInt(packet.thresholdUnits);
        buffer.writeVarInt(packet.minimumIntegrity);
    }

    private static UpdatePlayerTradeListingPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdatePlayerTradeListingPacket(buffer.readBlockPos(),
            buffer.readUtf(MAX_ID_LENGTH), buffer.readBoolean(),
            buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(UpdatePlayerTradeListingPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof PlayerTradeInventoryMenu menu)
                || !menu.blockPos().equals(packet.pos)
                || !ServerPacketValidation.loaded(player, packet.pos)
                || !(player.level().getBlockEntity(packet.pos)
                    instanceof PlayerTradePointAuxiliaryBlockEntity terminal)) {
                return;
            }
            var core = terminal.core();
            ResourceLocation id = ResourceLocation.tryParse(packet.cargoGoodId);
            var good = id == null ? null : CargoDataReloadListener.INSTANCE
                .get().good(id).orElse(null);
            if (core == null || !core.canManage(player) || good == null) return;
            core.configureListingOffer(id.toString(), good.baseValue(),
                packet.saleMode, packet.unitPrice, packet.thresholdUnits,
                packet.minimumIntegrity);
            terminal.refreshWarehouseSnapshot();
        });
    }
}
