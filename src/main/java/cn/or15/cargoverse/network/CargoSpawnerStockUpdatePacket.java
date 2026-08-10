package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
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
import java.util.LinkedHashMap;
import java.util.Map;

public record CargoSpawnerStockUpdatePacket(BlockPos pos, Map<String, Integer> remainingStocks) implements CustomPacketPayload {
    public static final Type<CargoSpawnerStockUpdatePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "cargo_spawner_stock_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoSpawnerStockUpdatePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), CargoSpawnerStockUpdatePacket::decode);

    @Override
    public Type<CargoSpawnerStockUpdatePacket> type() {
        return TYPE;
    }

    public static void encode(CargoSpawnerStockUpdatePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        Map<String, Integer> safe = packet.remainingStocks() == null ? Map.of() : packet.remainingStocks();
        buf.writeVarInt(Math.min(64, safe.size()));
        int written = 0;
        for (Map.Entry<String, Integer> entry : safe.entrySet()) {
            if (written >= 64) {
                break;
            }
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 256);
            buf.writeVarInt(Math.max(-1, entry.getValue() == null ? 0 : entry.getValue()));
            written++;
        }
    }

    public static CargoSpawnerStockUpdatePacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int size = Math.max(0, Math.min(64, buf.readVarInt()));
        Map<String, Integer> stocks = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String cargoDefinitionId = buf.readUtf(256);
            int stock = Math.max(-1, buf.readVarInt());
            if (!cargoDefinitionId.isBlank()) {
                stocks.put(cargoDefinitionId, stock);
            }
        }
        return new CargoSpawnerStockUpdatePacket(pos, stocks);
    }

    public static void handle(CargoSpawnerStockUpdatePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                handleClient(packet);
            }
        });
    }

    private static void handleClient(CargoSpawnerStockUpdatePacket packet) {
        try {
            Class<?> screenClass = Class.forName("cn.or15.cargoverse.client.screen.CargoSpawnerScreen");
            Method handle = screenClass.getMethod("handleStockUpdate", BlockPos.class, Map.class);
            handle.invoke(null, packet.pos(), packet.remainingStocks());
        } catch (ReflectiveOperationException ignored) {
            // Client-only screen code is intentionally resolved lazily.
        }
    }
}
