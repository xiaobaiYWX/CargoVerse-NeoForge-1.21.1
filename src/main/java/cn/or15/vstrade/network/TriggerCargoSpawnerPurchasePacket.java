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
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "trigger_cargo_spawner_purchase"));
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
    }
}
