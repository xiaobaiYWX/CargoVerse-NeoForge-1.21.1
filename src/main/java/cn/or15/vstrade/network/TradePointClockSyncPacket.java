package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.menu.TradePointTerminalMenu;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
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

public record TradePointClockSyncPacket(BlockPos pos, TradePointEconomyHelper.TradePointSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<TradePointClockSyncPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "trade_point_clock_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TradePointClockSyncPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TradePointClockSyncPacket::decode);

    @Override
    public Type<TradePointClockSyncPacket> type() {
        return TYPE;
    }

    public static void encode(TradePointClockSyncPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        TradePointTerminalMenu.writeSnapshotData(buf, packet.snapshot());
    }

    public static TradePointClockSyncPacket decode(FriendlyByteBuf buf) {
        return new TradePointClockSyncPacket(buf.readBlockPos(), TradePointTerminalMenu.readSnapshot(buf));
    }

    public static void handle(TradePointClockSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                handleClient(packet);
            }
        });
    }

    private static void handleClient(TradePointClockSyncPacket packet) {
        try {
            Class<?> screenClass = Class.forName("cn.or15.vstrade.client.screen.TradePointTerminalScreen");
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
