package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Objects;

/** Ephemeral server acknowledgement used only for client-side button animation. */
public record WorldUiButtonPressPacket(WorldUiButtonKey key)
    implements CustomPacketPayload {
    private static final int MAX_RESOURCE_LOCATION_LENGTH = 256;
    private static final int MAX_ELEMENT_ID_LENGTH = 64;
    public static final Type<WorldUiButtonPressPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "world_ui_button_press"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        WorldUiButtonPressPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            WorldUiButtonPressPacket::decode);

    public WorldUiButtonPressPacket {
        Objects.requireNonNull(key, "key");
    }

    @Override
    public Type<WorldUiButtonPressPacket> type() {
        return TYPE;
    }

    private static void encode(WorldUiButtonPressPacket packet,
                               FriendlyByteBuf buffer) {
        WorldUiButtonKey key = packet.key;
        buffer.writeUtf(key.dimensionId().toString(), MAX_RESOURCE_LOCATION_LENGTH);
        buffer.writeUtf(key.definitionId().toString(), MAX_RESOURCE_LOCATION_LENGTH);
        buffer.writeBlockPos(key.controllerPos());
        buffer.writeUtf(key.surfaceId(), MAX_ELEMENT_ID_LENGTH);
        buffer.writeUtf(key.elementId(), MAX_ELEMENT_ID_LENGTH);
    }

    private static WorldUiButtonPressPacket decode(FriendlyByteBuf buffer) {
        return new WorldUiButtonPressPacket(new WorldUiButtonKey(
            ResourceLocation.parse(buffer.readUtf(MAX_RESOURCE_LOCATION_LENGTH)),
            ResourceLocation.parse(buffer.readUtf(MAX_RESOURCE_LOCATION_LENGTH)),
            buffer.readBlockPos(), buffer.readUtf(MAX_ELEMENT_ID_LENGTH),
            buffer.readUtf(MAX_ELEMENT_ID_LENGTH)));
    }

    public static void handle(WorldUiButtonPressPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .pressWorldUiButton(packet));
    }
}
