package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.physics.MassTrimSettings;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenMassTrimSettingsPacket(GlobalPos target, MassTrimSettings settings) implements CustomPacketPayload {
    public static final Type<OpenMassTrimSettingsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "open_mass_trim_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMassTrimSettingsPacket> STREAM_CODEC = StreamCodec.composite(
        GlobalPos.STREAM_CODEC, OpenMassTrimSettingsPacket::target,
        MassTrimSettings.STREAM_CODEC, OpenMassTrimSettingsPacket::settings, OpenMassTrimSettingsPacket::new);

    @Override public Type<OpenMassTrimSettingsPacket> type() { return TYPE; }

    public static void handle(OpenMassTrimSettingsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openMassTrimSettings(packet));
    }
}
