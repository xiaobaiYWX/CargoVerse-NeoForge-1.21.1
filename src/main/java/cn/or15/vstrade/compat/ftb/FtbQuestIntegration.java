package cn.or15.vstrade.compat.ftb;

import cn.or15.vstrade.VsKubeBridgeMod;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class FtbQuestIntegration {
    public static TaskType CARGO_PURCHASE;
    public static TaskType CARGO_SALE;

    private FtbQuestIntegration() {
    }

    public static void initialize() {
        if (CARGO_PURCHASE != null) {
            return;
        }
        CARGO_PURCHASE = TaskTypes.register(
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "cargo_purchase"),
            CargoPurchaseTask::new,
            () -> Icon.getIcon("minecraft:textures/item/chest.png")
        ).setDisplayName(Component.translatable("ftbquests.task.cargoverse.cargo_purchase"));
        CARGO_SALE = TaskTypes.register(
            ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "cargo_sale"),
            CargoSaleTask::new,
            () -> Icon.getIcon("minecraft:textures/item/emerald.png")
        ).setDisplayName(Component.translatable("ftbquests.task.cargoverse.cargo_sale"));
    }

    public static void recordPurchase(ServerPlayer player, String cargoDefinitionId) {
        record(player, cargoDefinitionId, CargoPurchaseTask.class);
    }

    public static void recordSale(ServerPlayer player, String cargoDefinitionId) {
        record(player, cargoDefinitionId, CargoSaleTask.class);
    }

    private static void record(ServerPlayer player, String cargoDefinitionId, Class<? extends CargoTradeCountTask> taskClass) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        if (file == null || player == null || cargoDefinitionId == null || cargoDefinitionId.isBlank()) {
            return;
        }
        TeamData teamData = file.getOrCreateTeamData(player);
        file.withPlayerContext(player, () -> {
            for (Task task : file.getAllTasks()) {
                if (taskClass.isInstance(task)
                    && task instanceof CargoTradeCountTask cargoTask
                    && cargoDefinitionId.equals(cargoTask.getCargoDefinitionId())) {
                    teamData.addProgress(task, 1L);
                }
            }
        });
        teamData.clearCachedProgress();
    }
}
