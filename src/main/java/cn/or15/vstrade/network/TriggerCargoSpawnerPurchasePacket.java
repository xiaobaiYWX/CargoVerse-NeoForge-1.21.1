package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.ftb.TaskPanelTaskResolver;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record TriggerCargoSpawnerPurchasePacket(BlockPos pos, long taskId) implements CustomPacketPayload {
    public static final Type<TriggerCargoSpawnerPurchasePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "trigger_buy_terminal_purchase"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerCargoSpawnerPurchasePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerCargoSpawnerPurchasePacket::decode);

    @Override
    public Type<TriggerCargoSpawnerPurchasePacket> type() {
        return TYPE;
    }

    public static void encode(TriggerCargoSpawnerPurchasePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeVarLong(packet.taskId());
    }

    public static TriggerCargoSpawnerPurchasePacket decode(FriendlyByteBuf buf) {
        return new TriggerCargoSpawnerPurchasePacket(buf.readBlockPos(), buf.readVarLong());
    }

    public static void handle(TriggerCargoSpawnerPurchasePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            ServerLevel level = player.serverLevel();
            if (!(level.getBlockEntity(packet.pos()) instanceof CargoSpawnerBlockEntity spawner)) {
                return;
            }

            List<Long> configuredTaskIds = TaskPanelTaskResolver.findPurchasableCargoTaskIds(level, packet.pos(), spawner);
            List<Long> displayedTaskIds = TaskPanelTaskResolver.pickDailyDisplayedCargoTaskIds(
                spawner,
                configuredTaskIds,
                level.getDayTime() / 24000L
            );
            if (!displayedTaskIds.contains(packet.taskId())) {
                player.sendSystemMessage(Component.translatable("message.create_cargoverse.purchase.not_in_list"));
                return;
            }

            Task task = TaskPanelTaskResolver.resolveServerTask(packet.taskId());
            if (task == null) {
                player.sendSystemMessage(Component.translatable("message.create_cargoverse.purchase.task_not_found"));
                return;
            }

            TeamData teamData = ServerQuestFile.INSTANCE.getOrCreateTeamData(player);
            if (teamData == null) {
                player.sendSystemMessage(Component.translatable("message.create_cargoverse.purchase.team_data_missing"));
                return;
            }

            if (task instanceof ShipCargoSpawnTask cargoDefinitionTask) {
                ServerQuestFile.INSTANCE.withPlayerContext(player, () -> cargoDefinitionTask.purchaseFromSpawner(teamData, player, spawner));
                return;
            }

            player.sendSystemMessage(Component.translatable("message.create_cargoverse.purchase.unsupported_task"));
        });
    }
}

