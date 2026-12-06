package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenNavigationGuideSettingsPacket(ResourceLocation dimension, BlockPos pos,
                                                NavigationPidSettings settings) implements CustomPacketPayload {
    public static final Type<OpenNavigationGuideSettingsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "open_navigation_guide_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenNavigationGuideSettingsPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeBlockPos(packet.pos);
            buffer.writeDouble(packet.settings.p());
            buffer.writeDouble(packet.settings.i());
            buffer.writeDouble(packet.settings.d());
            buffer.writeDouble(packet.settings.deadZone());
        }, buffer -> new OpenNavigationGuideSettingsPacket(buffer.readResourceLocation(), buffer.readBlockPos(),
            new NavigationPidSettings(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble())));

    public OpenNavigationGuideSettingsPacket { pos = pos.immutable(); }
    @Override public Type<OpenNavigationGuideSettingsPacket> type() { return TYPE; }
    public static void handle(OpenNavigationGuideSettingsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openNavigationGuideSettings(packet));
    }
}
