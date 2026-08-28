package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.trade.CargoPurchaseHelper;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record TriggerCargoSpawnerPurchasePacket(BlockPos pos, String cargoDefinitionId) implements CustomPacketPayload {
    public static final Type<TriggerCargoSpawnerPurchasePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_cargo_assembly_terminal_purchase"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerCargoSpawnerPurchasePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerCargoSpawnerPurchasePacket::decode);

    @Override
    public Type<TriggerCargoSpawnerPurchasePacket> type() {
        return TYPE;
    }

    public static void encode(TriggerCargoSpawnerPurchasePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.cargoDefinitionId() == null ? "" : packet.cargoDefinitionId(), 320);
    }

    public static TriggerCargoSpawnerPurchasePacket decode(FriendlyByteBuf buf) {
        return new TriggerCargoSpawnerPurchasePacket(buf.readBlockPos(), buf.readUtf(320));
    }

    public static void handle(TriggerCargoSpawnerPurchasePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), CargoSpawnerMenu.class)) return;
            if (!(level.getBlockEntity(packet.pos()) instanceof CargoSpawnerBlockEntity spawner)) {
                return;
            }

            List<String> displayedCargoDefinitionIds = spawner.currentDisplayedCargoDefinitionIds();
            if (!displayedCargoDefinitionIds.contains(packet.cargoDefinitionId())) {
                return;
            }
            CargoPurchaseHelper.purchase(player, spawner, packet.cargoDefinitionId());
        });
    }
}

