package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.MassTrimBlockEntity;
import cn.or15.cargoverse.physics.MassTrimSettings;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateMassTrimSettingsPacket(GlobalPos target, MassTrimSettings settings) implements CustomPacketPayload {
    public static final Type<UpdateMassTrimSettingsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_mass_trim_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateMassTrimSettingsPacket> STREAM_CODEC = StreamCodec.composite(
        GlobalPos.STREAM_CODEC, UpdateMassTrimSettingsPacket::target,
        MassTrimSettings.STREAM_CODEC, UpdateMassTrimSettingsPacket::settings, UpdateMassTrimSettingsPacket::new);

    @Override public Type<UpdateMassTrimSettingsPacket> type() { return TYPE; }

    public static void handle(UpdateMassTrimSettingsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) packet.apply(player);
        });
    }

    private void apply(ServerPlayer player) {
        var level = player.serverLevel();
        var pos = target.pos();
        if (player.isSpectator() || !player.getAbilities().mayBuild || !level.dimension().equals(target.dimension())
            || !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) || !level.mayInteract(player, pos)
            || player.position().distanceToSqr(TradeMapWorldPosition.project(level, Vec3.atCenterOf(pos))) > 64.0D) return;
        if (level.getBlockEntity(pos) instanceof MassTrimBlockEntity trim) trim.setSettings(settings);
    }
}
