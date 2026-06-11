package cn.or15.vstrade.network;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.ftb.TaskPanelTaskResolver;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

public record TriggerCargoSpawnerPurchasePacket(BlockPos pos, long taskId) {
    public static void encode(TriggerCargoSpawnerPurchasePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeVarLong(packet.taskId());
    }

    public static TriggerCargoSpawnerPurchasePacket decode(FriendlyByteBuf buf) {
        return new TriggerCargoSpawnerPurchasePacket(buf.readBlockPos(), buf.readVarLong());
    }

    public static void handle(TriggerCargoSpawnerPurchasePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            var player = context.getSender();
            if (player == null) {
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
                player.sendSystemMessage(Component.literal("该货柜定义不在当前出售点的可购买列表中"));
                return;
            }

            Task task = TaskPanelTaskResolver.resolveServerTask(packet.taskId());
            if (task == null) {
                player.sendSystemMessage(Component.literal("未找到对应的 FTB 货柜定义"));
                return;
            }

            TeamData teamData = ServerQuestFile.INSTANCE.getOrCreateTeamData(player);
            if (teamData == null) {
                player.sendSystemMessage(Component.literal("未能读取当前队伍任务数据"));
                return;
            }

            if (task instanceof ShipCargoSpawnTask cargoDefinitionTask) {
                ServerQuestFile.INSTANCE.withPlayerContext(player, () -> cargoDefinitionTask.purchaseFromSpawner(teamData, player, spawner));
                return;
            }

            player.sendSystemMessage(Component.literal("当前仅支持货柜定义任务作为出售条目"));
        });
        context.setPacketHandled(true);
    }
}
