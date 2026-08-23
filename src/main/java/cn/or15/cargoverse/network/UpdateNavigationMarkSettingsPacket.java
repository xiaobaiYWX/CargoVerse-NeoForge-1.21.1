package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;
import cn.or15.cargoverse.trademap.marker.TradeMapNavigationMarkSync;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Saves a navigation beacon's name and sharing mode when its screen closes. */
public record UpdateNavigationMarkSettingsPacket(BlockPos pos, String name,
                                                  boolean shared)
    implements CustomPacketPayload {
    private static final double MAX_INTERACTION_DISTANCE_SQUARED = 64.0D;
    public static final Type<UpdateNavigationMarkSettingsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_navigation_mark_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateNavigationMarkSettingsPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateNavigationMarkSettingsPacket::decode);

    public UpdateNavigationMarkSettingsPacket {
        name = NavigationMarkBlockEntity.normalizeName(name);
    }

    @Override
    public Type<UpdateNavigationMarkSettingsPacket> type() {
        return TYPE;
    }

    private static void encode(UpdateNavigationMarkSettingsPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.name, NavigationMarkBlockEntity.MAX_NAME_LENGTH);
        buffer.writeBoolean(packet.shared);
    }

    private static UpdateNavigationMarkSettingsPacket decode(FriendlyByteBuf buffer) {
        return new UpdateNavigationMarkSettingsPacket(buffer.readBlockPos(),
            buffer.readUtf(NavigationMarkBlockEntity.MAX_NAME_LENGTH),
            buffer.readBoolean());
    }

    public static void handle(UpdateNavigationMarkSettingsPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.loaded(player, packet.pos)) return;
            Vec3 worldPosition = TradeMapTableWorldPosition.project(level,
                Vec3.atCenterOf(packet.pos));
            if (player.position().distanceToSqr(worldPosition)
                > MAX_INTERACTION_DISTANCE_SQUARED) return;
            if (!(level.getBlockEntity(packet.pos)
                instanceof NavigationMarkBlockEntity beacon)) return;
            if (!beacon.mayEdit(player.getUUID()) && !player.hasPermissions(2)) return;
            beacon.updateNavigationSettings(packet.name, packet.shared,
                player.getUUID());
            TradeMapNavigationMarkSync.update(level, beacon);
        });
    }
}
