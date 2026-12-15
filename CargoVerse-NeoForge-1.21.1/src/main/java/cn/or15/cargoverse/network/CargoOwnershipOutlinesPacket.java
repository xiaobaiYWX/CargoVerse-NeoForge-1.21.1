package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Nearby, loaded cargo owned by the receiving player. */
public record CargoOwnershipOutlinesPacket(ResourceLocation dimension, List<UUID> subLevels)
        implements CustomPacketPayload {
    public static final int MAX_BOXES = 256;
    public static final Type<CargoOwnershipOutlinesPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "cargo_ownership_outlines"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoOwnershipOutlinesPacket> STREAM_CODEC =
        StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, CargoOwnershipOutlinesPacket::dimension,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BOXES)), CargoOwnershipOutlinesPacket::subLevels,
            CargoOwnershipOutlinesPacket::new);

    public CargoOwnershipOutlinesPacket {
        subLevels = List.copyOf(subLevels);
    }

    @Override
    public Type<CargoOwnershipOutlinesPacket> type() { return TYPE; }

    public static void handle(CargoOwnershipOutlinesPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.showCargoOwnershipOutlines(packet));
    }

}
