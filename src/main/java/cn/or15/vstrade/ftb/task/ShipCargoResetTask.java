package cn.or15.vstrade.ftb.task;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.mission.CargoSpawnHelper;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.Set;

public class ShipCargoResetTask extends AbstractBooleanTask {
    private String cargoDefinitionId = "";
    private String resetTaskIds = "";

    public ShipCargoResetTask(long id, dev.ftb.mods.ftbquests.quest.Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return SkylandTaskTypes.SHIP_CARGO_RESET;
    }

    @Override
    public void writeData(CompoundTag tag, HolderLookup.Provider provider) {
        super.writeData(tag, provider);
        tag.putString("CargoDefinitionId", this.cargoDefinitionId);
        tag.putString("ResetTaskIds", this.resetTaskIds);
    }

    @Override
    public void readData(CompoundTag tag, HolderLookup.Provider provider) {
        super.readData(tag, provider);
        this.cargoDefinitionId = safeString(tag.getString("CargoDefinitionId"));
        this.resetTaskIds = safeString(tag.getString("ResetTaskIds"));
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(this.cargoDefinitionId);
        buffer.writeUtf(this.resetTaskIds);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        this.cargoDefinitionId = safeString(buffer.readUtf(32767));
        this.resetTaskIds = safeString(buffer.readUtf(32767));
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("cargo_definition_id", this.cargoDefinitionId, value -> this.cargoDefinitionId = safeString(value), "")
            .setNameKey("ftbquests.task.create_cargoverse.ship_cargo_reset.cargo_definition_id");
        config.addString("reset_task_ids", this.resetTaskIds, value -> this.resetTaskIds = safeString(value), "")
            .setNameKey("ftbquests.task.create_cargoverse.ship_cargo_reset.reset_task_ids");
    }

    @Override
    public Component getAltTitle() {
        String suffix = this.cargoDefinitionId;
        if (suffix.isBlank()) {
            suffix = getCodeString();
        }
        return Component.translatable("ftbquests.task.create_cargoverse.ship_cargo_reset.title", suffix);
    }

    @Override
    public boolean canSubmit(TeamData teamData, ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel)) {
            return false;
        }
        return !this.cargoDefinitionId.isBlank();
    }

    @Override
    public void submitTask(TeamData teamData, ServerPlayer player, ItemStack stack) {
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(serverLevel);
        var entry = resolveRuntimeEntry(runtime, teamData.getTeamId());
        if (entry == null) {
            player.sendSystemMessage(Component.translatable("message.create_cargoverse.cargo_reset.runtime_missing"));
            return;
        }

        boolean deleted = entry.shipId() > 0L && CargoSpawnHelper.deleteShipById(serverLevel, entry.shipId());
        var blockEntity = serverLevel.getBlockEntity(new net.minecraft.core.BlockPos(entry.spawnerX(), entry.spawnerY(), entry.spawnerZ()));
        if (blockEntity instanceof cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity spawner) {
            spawner.clearLastSpawnedData(deleted ? "reset" : "reset_no_ship");
        }
        runtime.clearByShipId(teamData.getTeamId(), entry.shipId());

        Set<Long> resetIds = new LinkedHashSet<>();

        for (Task task : getQuest().getTasks()) {
            if (task == this) {
                continue;
            }
            if (task instanceof ShipCargoSpawnTask spawnTask
                && matchesCargoDefinition(spawnTask.getCargoDefinitionId(), spawnTask.getCargoPresetId())) {
                hardResetTask(teamData, spawnTask);
                resetIds.add(spawnTask.getId());
                continue;
            }
            if (task instanceof ShipDeliveryTask deliveryTask
                && matchesCargoDefinition(deliveryTask.getCargoDefinitionId(), deliveryTask.getCargoPresetId())) {
                hardResetTask(teamData, deliveryTask);
                resetIds.add(deliveryTask.getId());
                continue;
            }
            if (matchesResetTarget(task)) {
                hardResetTask(teamData, task);
                resetIds.add(task.getId());
            }
        }

        for (Task task : resolveAdditionalResetTasks()) {
            if (task == this || resetIds.contains(task.getId())) {
                continue;
            }
            hardResetTask(teamData, task);
            resetIds.add(task.getId());
        }

        teamData.clearCachedProgress();

        player.sendSystemMessage(Component.translatable(deleted ? "message.create_cargoverse.cargo_reset.deleted" : "message.create_cargoverse.cargo_reset.no_ship"));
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
        return Component.translatable("ftbquests.task.create_cargoverse.ship_cargo_reset.button.reset");
    }

    @Override
    public boolean hideProgressNumbers() {
        return true;
    }

    @Override
    public boolean consumesResources() {
        return false;
    }

    @Override
    public void addMouseOverText(dev.ftb.mods.ftblibrary.util.TooltipList tooltip, TeamData teamData) {
        super.addMouseOverText(tooltip, teamData);
        tooltip.add(Component.translatable("ftbquests.task.create_cargoverse.ship_cargo_reset.tooltip"));
    }

    private boolean matchesResetTarget(Task task) {
        for (String raw : this.resetTaskIds.split("[,\\s]+")) {
            String token = safeString(raw);
            if (token.isBlank()) {
                continue;
            }
            String decimalId = Long.toString(task.getId());
            String hexId = Long.toHexString(task.getId());
            String prefixedHexId = "0x" + hexId;
            if (token.equalsIgnoreCase(task.getCodeString())
                || token.equals(decimalId)
                || token.equalsIgnoreCase(hexId)
                || token.equalsIgnoreCase(prefixedHexId)) {
                return true;
            }
        }
        return false;
    }

    private Set<Task> resolveAdditionalResetTasks() {
        Set<Task> tasks = new LinkedHashSet<>();
        var questFile = getQuest().getQuestFile();
        for (String raw : this.resetTaskIds.split("[,\\s]+")) {
            String token = safeString(raw);
            if (token.isBlank()) {
                continue;
            }
            long parsedId = parseTaskId(token);
            if (parsedId <= 0L) {
                continue;
            }
            Task task = questFile.getTask(parsedId);
            if (task != null) {
                tasks.add(task);
            }
        }
        return tasks;
    }

    private long parseTaskId(String token) {
        try {
            return QuestObjectBase.parseCodeString(token);
        } catch (Exception ignored) {
        }
        try {
            if (token.startsWith("0x") || token.startsWith("0X")) {
                return Long.parseUnsignedLong(token.substring(2), 16);
            }
            return Long.parseLong(token);
        } catch (NumberFormatException ignored) {
        }
        return -1L;
    }

    private static void hardResetTask(TeamData teamData, Task task) {
        teamData.resetProgress(task);
        teamData.setStarted(task.getId(), null);
        teamData.setCompleted(task.getId(), null);
    }

    private boolean matchesCargoDefinition(String definitionId, String presetId) {
        if (!this.cargoDefinitionId.equals(definitionId)) {
            return false;
        }
        return this.cargoDefinitionId.equals(definitionId);
    }

    private ShipTaskRuntimeSavedData.Entry resolveRuntimeEntry(ShipTaskRuntimeSavedData runtime, java.util.UUID teamId) {
        if (runtime == null || this.cargoDefinitionId.isBlank()) {
            return null;
        }
        return runtime.findByCargoDefinition(teamId, this.cargoDefinitionId);
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}


