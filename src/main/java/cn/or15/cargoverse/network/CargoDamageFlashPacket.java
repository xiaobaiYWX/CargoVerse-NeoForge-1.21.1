package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Method;

public record CargoDamageFlashPacket(
    long shipId,
    String physicsId
) implements CustomPacketPayload {
    public static final Type<CargoDamageFlashPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "cargo_damage_flash"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoDamageFlashPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), CargoDamageFlashPacket::decode);

    @Override
    public Type<CargoDamageFlashPacket> type() {
        return TYPE;
    }

    private static void encode(CargoDamageFlashPacket packet, FriendlyByteBuf buf) {
        buf.writeVarLong(packet.shipId());
        buf.writeUtf(packet.physicsId(), 64);
    }

    private static CargoDamageFlashPacket decode(FriendlyByteBuf buf) {
        return new CargoDamageFlashPacket(
            buf.readVarLong(),
            buf.readUtf(64)
        );
    }

    public static void handle(CargoDamageFlashPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist != Dist.CLIENT) {
                return;
            }
            try {
                Class<?> renderer = Class.forName("cn.or15.cargoverse.client.CargoDamageFlashRenderer");
                Method receive = renderer.getMethod("receive", CargoDamageFlashPacket.class);
                receive.invoke(null, packet);
            } catch (ReflectiveOperationException ignored) {
                // Client-only rendering is resolved lazily on dedicated servers.
            }
        });
    }
}
