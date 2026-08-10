package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import cn.or15.cargoverse.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Method;

public record TradePointStateSyncPacket(BlockPos pos, TradePointEconomyHelper.TradePointSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<TradePointStateSyncPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trade_point_state_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TradePointStateSyncPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TradePointStateSyncPacket::decode);

    @Override
    public Type<TradePointStateSyncPacket> type() {
        return TYPE;
    }

    public static void encode(TradePointStateSyncPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        TradePointTerminalMenu.writeSnapshotData(buf, packet.snapshot());
    }

    public static TradePointStateSyncPacket decode(FriendlyByteBuf buf) {
        return new TradePointStateSyncPacket(buf.readBlockPos(), TradePointTerminalMenu.readSnapshot(buf));
    }

    public static void handle(TradePointStateSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                handleClient(packet);
            }
        });
    }

    private static void handleClient(TradePointStateSyncPacket packet) {
        try {
            Class<?> screenClass = Class.forName("cn.or15.cargoverse.client.screen.TradePointTerminalScreen");
            Method handle = screenClass.getMethod(
                "handleStateSync",
                BlockPos.class,
                TradePointEconomyHelper.TradePointSnapshot.class
            );
            handle.invoke(null, packet.pos(), packet.snapshot());
        } catch (ReflectiveOperationException ignored) {
            // Client-only screen code is intentionally resolved lazily.
        }
    }
}
