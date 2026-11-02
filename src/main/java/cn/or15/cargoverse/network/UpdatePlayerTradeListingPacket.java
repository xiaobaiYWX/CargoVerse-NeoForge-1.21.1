package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies one owner-authorized quotation from the warehouse terminal's goods editor. */
public record UpdatePlayerTradeListingPacket(BlockPos pos, String cargoGoodId,
                                              boolean saleMode, int unitPrice,
                                              boolean enabled)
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
        if (unitPrice < 0 || cargoGoodId.isBlank() || cargoGoodId.length() > MAX_ID_LENGTH || ResourceLocation.tryParse(cargoGoodId) == null)
            throw new IllegalArgumentException("Invalid item quotation");
        if (!enabled) unitPrice = 0;
    }

    @Override public Type<UpdatePlayerTradeListingPacket> type() { return TYPE; }

    private static void encode(UpdatePlayerTradeListingPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.cargoGoodId, MAX_ID_LENGTH);
        buffer.writeBoolean(packet.saleMode);
        buffer.writeVarInt(packet.unitPrice);
        buffer.writeBoolean(packet.enabled);
    }

    private static UpdatePlayerTradeListingPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdatePlayerTradeListingPacket(buffer.readBlockPos(),
            buffer.readUtf(MAX_ID_LENGTH), buffer.readBoolean(),
            buffer.readVarInt(), buffer.readBoolean());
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
            var core = menu.core();
            ResourceLocation id = ResourceLocation.tryParse(packet.cargoGoodId);
            if (id != null && cn.or15.cargoverse.cargo.content.CargoSelectors.kind(id.toString()) != menu.warehouseType().cargoKind()) return;
            Object good = id == null ? null : menu.warehouseType()==cn.or15.cargoverse.playertrade.PlayerWarehouseType.LIVING
                ? CargoDataReloadListener.INSTANCE.get().entityProperties(cn.or15.cargoverse.cargo.content.CargoSelectors.entityId(id.toString())).orElse(null)
                : menu.warehouseType().cargoKind().isFluid()
                ? CargoDataReloadListener.INSTANCE.get().fluid(id).orElse(null)
                : CargoDataReloadListener.INSTANCE.get().good(id).orElse(null);
            if (!menu.stillValid(player) || !menu.editingImplementedWarehouse() || core == null || !core.isOwner(player) || good == null) return;
            try {
                core.configureListingOffer(id.toString(),
                    packet.saleMode, packet.unitPrice, packet.enabled);
                core.refreshWarehouseSnapshot();
            } catch (IllegalArgumentException | IllegalStateException rejected) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.cargoverse.player_trade_point.offer_rejected"), true);
            }
        });
    }
}
