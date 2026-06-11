package cn.or15.vstrade.ftb.task;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.mission.CargoSpawnHelper;
import cn.or15.vstrade.mission.DeliveryMatchHelper;
import cn.or15.vstrade.mission.DeliveryMatchHelper.DeliveryCriteria;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public class ShipDeliveryTask extends AbstractBooleanTask {
    private String cargoDefinitionId = "";
    private String deliveryPointId = "";
    private String cargoPresetId = "";
    private int searchRange = 64;
    private boolean clearCargoOnSubmit = true;

    public ShipDeliveryTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return SkylandTaskTypes.SHIP_DELIVERY;
    }

    @Override
    public void writeData(CompoundTag tag, HolderLookup.Provider provider) {
        super.writeData(tag, provider);
        tag.putString("CargoDefinitionId", this.cargoDefinitionId);
        tag.putString("DeliveryPointId", this.deliveryPointId);
        tag.putString("CargoPresetId", this.cargoPresetId);
        tag.putInt("SearchRange", this.searchRange);
        tag.putBoolean("ClearCargoOnSubmit", this.clearCargoOnSubmit);
    }

    @Override
    public void readData(CompoundTag tag, HolderLookup.Provider provider) {
        super.readData(tag, provider);
        this.cargoDefinitionId = safeString(tag.getString("CargoDefinitionId"));
        this.deliveryPointId = safeString(tag.getString("DeliveryPointId"));
        this.cargoPresetId = safeString(tag.getString("CargoPresetId"));
        this.searchRange = clampRange(tag.contains("SearchRange") ? tag.getInt("SearchRange") : 64);
        this.clearCargoOnSubmit = !tag.contains("ClearCargoOnSubmit") || tag.getBoolean("ClearCargoOnSubmit");
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(this.cargoDefinitionId);
        buffer.writeUtf(this.deliveryPointId);
        buffer.writeUtf(this.cargoPresetId);
        buffer.writeInt(this.searchRange);
        buffer.writeBoolean(this.clearCargoOnSubmit);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        this.cargoDefinitionId = safeString(buffer.readUtf(32767));
        this.deliveryPointId = safeString(buffer.readUtf(32767));
        this.cargoPresetId = safeString(buffer.readUtf(32767));
        this.searchRange = clampRange(buffer.readInt());
        this.clearCargoOnSubmit = buffer.readBoolean();
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("cargo_definition_id", this.cargoDefinitionId, value -> this.cargoDefinitionId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_delivery.cargo_definition_id");
        config.addString("delivery_point_id", this.deliveryPointId, value -> this.deliveryPointId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_delivery.delivery_point_id");
        config.addString("cargo_preset_id", this.cargoPresetId, value -> this.cargoPresetId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_delivery.cargo_preset_id");
        config.addInt("search_range", this.searchRange, value -> this.searchRange = clampRange(value), 64, 1, 64)
            .setNameKey("ftbquests.task.vs_trade.ship_delivery.search_range");
        config.addBool("clear_cargo_on_submit", this.clearCargoOnSubmit, value -> this.clearCargoOnSubmit = value, true)
            .setNameKey("ftbquests.task.vs_trade.ship_delivery.clear_cargo_on_submit");
    }

    @Override
    public Component getAltTitle() {
        String suffix = this.cargoPresetId.isBlank() ? this.cargoDefinitionId : this.cargoPresetId;
        if (suffix.isBlank()) {
            suffix = getCodeString();
        }
        return Component.literal("交付任务: " + suffix);
    }

    @Override
    public boolean canSubmit(TeamData teamData, ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (this.cargoDefinitionId.isBlank() || this.deliveryPointId.isBlank()) {
            return false;
        }

        ShipTaskRuntimeSavedData.Entry runtimeEntry = ShipTaskRuntimeSavedData.get(serverLevel)
            .findByCargoDefinitionAndPreset(teamData.getTeamId(), this.cargoDefinitionId, this.cargoPresetId);
        if (runtimeEntry == null || runtimeEntry.shipId() <= 0L) {
            return false;
        }
        if (runtimeEntry.isInvalid()) {
            return false;
        }

        AbstractShipSensorBlockEntity sensor = DeliveryMatchHelper.findNearestShipSensor(
            serverLevel,
            player.blockPosition(),
            this.searchRange,
            targetDeliveryPointId()
        );
        if (sensor == null) {
            return false;
        }

        sensor.scanNearbyShips(serverLevel);
        sensor.markUpdated();

        DeliveryCriteria criteria = new DeliveryCriteria(
            this.cargoDefinitionId,
            targetDeliveryPointId(),
            runtimeEntry.shipId(),
            runtimeEntry.runtimeId(),
            teamData.getTeamId().toString(),
            this.cargoPresetId,
            "",
            "",
            ""
        );
        return DeliveryMatchHelper.matchesDelivery(sensor, criteria);
    }

    @Override
    public void submitTask(TeamData teamData, ServerPlayer player, ItemStack stack) {
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(serverLevel);
        if (this.cargoDefinitionId.isBlank() || this.deliveryPointId.isBlank()) {
            player.sendSystemMessage(Component.literal("货柜定义ID、交付点ID不能为空"));
            return;
        }

        ShipTaskRuntimeSavedData.Entry runtimeEntry = runtime.findByCargoDefinitionAndPreset(teamData.getTeamId(), this.cargoDefinitionId, this.cargoPresetId);
        if (runtimeEntry == null) {
            player.sendSystemMessage(Component.literal("未找到当前队伍的货柜运行记录"));
            return;
        }
        if (runtimeEntry.isInvalid()) {
            CargoSpawnHelper.deleteShipById(serverLevel, runtimeEntry.shipId());
            var blockEntity = serverLevel.getBlockEntity(new net.minecraft.core.BlockPos(runtimeEntry.spawnerX(), runtimeEntry.spawnerY(), runtimeEntry.spawnerZ()));
            if (blockEntity instanceof cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity spawner
                && spawner.getLastSpawnedShipId() == runtimeEntry.shipId()) {
                spawner.clearLastSpawnedData("invalid_" + runtimeEntry.invalidReason());
            }
            runtime.clearByShipId(teamData.getTeamId(), runtimeEntry.shipId());
            resetRelatedTasks(teamData);
            player.sendSystemMessage(Component.literal("货柜已失效(" + runtimeEntry.invalidReason() + ")，已清除并重置相关任务"));
            return;
        }
        if (!canSubmit(teamData, player)) {
            player.sendSystemMessage(Component.literal("附近没有匹配的交付检测结果"));
            return;
        }

        if (this.clearCargoOnSubmit) {
            CargoSpawnHelper.deleteShipById(serverLevel, runtimeEntry.shipId());
            var blockEntity = serverLevel.getBlockEntity(new net.minecraft.core.BlockPos(runtimeEntry.spawnerX(), runtimeEntry.spawnerY(), runtimeEntry.spawnerZ()));
            if (blockEntity instanceof cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity spawner
                && spawner.getLastSpawnedShipId() == runtimeEntry.shipId()) {
                spawner.clearLastSpawnedData("delivered");
            }
            runtime.clearByShipId(teamData.getTeamId(), runtimeEntry.shipId());
            resetGeneratedDefinitionTasks(teamData);
        }
        teamData.setProgress(this, 1L);
    }

    @Override
    public boolean checkOnLogin() {
        return false;
    }

    @Override
    public int autoSubmitOnPlayerTick() {
        return 0;
    }

    @Override
    public MutableComponent getButtonText() {
        return Component.literal("提交");
    }

    public String getCargoDefinitionId() {
        return cargoDefinitionId;
    }

    public String getCargoPresetId() {
        return cargoPresetId;
    }

    public String getDeliveryPointId() {
        return deliveryPointId;
    }

    private void resetRelatedTasks(TeamData teamData) {
        for (var task : getQuest().getTasks()) {
            if (task == this) {
                teamData.resetProgress(task);
                teamData.setStarted(task.getId(), null);
                teamData.setCompleted(task.getId(), null);
                continue;
            }
            if (task instanceof ShipCargoSpawnTask spawnTask
                && this.cargoDefinitionId.equals(spawnTask.getCargoDefinitionId())
                && this.cargoPresetId.equals(spawnTask.getCargoPresetId())) {
                teamData.resetProgress(task);
                teamData.setStarted(task.getId(), null);
                teamData.setCompleted(task.getId(), null);
            }
        }
        teamData.clearCachedProgress();
    }

    private void resetGeneratedDefinitionTasks(TeamData teamData) {
        for (var task : getQuest().getTasks()) {
            if (task instanceof ShipCargoSpawnTask spawnTask
                && matchesCargoDefinition(spawnTask.getCargoDefinitionId(), spawnTask.getCargoPresetId())) {
                teamData.resetProgress(task);
                teamData.setStarted(task.getId(), null);
                teamData.setCompleted(task.getId(), null);
            }
        }
        teamData.clearCachedProgress();
    }

    private boolean matchesCargoDefinition(String definitionId, String presetId) {
        if (!this.cargoDefinitionId.equals(definitionId)) {
            return false;
        }
        return this.cargoPresetId.isBlank() || this.cargoPresetId.equals(presetId);
    }

    private static int clampRange(int value) {
        return Math.max(1, Math.min(64, value));
    }

    private String targetDeliveryPointId() {
        return this.deliveryPointId;
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}

