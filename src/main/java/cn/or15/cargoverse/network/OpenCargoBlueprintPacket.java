package cn.or15.cargoverse.network;

import cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenCargoBlueprintPacket(CargoBlueprintDetails details)
        implements CustomPacketPayload {
    public static final Type<OpenCargoBlueprintPacket> TYPE =
            new Type<>(ResourceLocation.parse("cargoverse:open_cargo_blueprint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenCargoBlueprintPacket>
            STREAM_CODEC =
                    StreamCodec.of(
                            (b, p) -> p.details.write(b),
                            b -> new OpenCargoBlueprintPacket(CargoBlueprintDetails.read(b)));

    @Override
    public Type<OpenCargoBlueprintPacket> type() {
        return TYPE;
    }

    public static void handle(OpenCargoBlueprintPacket p, IPayloadContext c) {
        c.enqueueWork(() -> ClientPacketDispatcher.openCargoBlueprint(p));
    }
}
