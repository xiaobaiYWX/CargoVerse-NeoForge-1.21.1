package cn.or15.cargoverse.compat.ftb;

import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

public abstract class CargoTradeCountTask extends Task {
    private String cargoDefinitionId = "";
    private int requiredCount = 1;

    protected CargoTradeCountTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public long getMaxProgress() {
        return this.requiredCount;
    }

    @Override
    public void writeData(CompoundTag tag, HolderLookup.Provider provider) {
        super.writeData(tag, provider);
        tag.putString("CargoDefinitionId", this.cargoDefinitionId);
        tag.putInt("RequiredCount", this.requiredCount);
    }

    @Override
    public void readData(CompoundTag tag, HolderLookup.Provider provider) {
        super.readData(tag, provider);
        this.cargoDefinitionId = safe(tag.getString("CargoDefinitionId"));
        this.requiredCount = Math.max(1, tag.getInt("RequiredCount"));
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(this.cargoDefinitionId);
        buffer.writeVarInt(this.requiredCount);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        this.cargoDefinitionId = safe(buffer.readUtf(32767));
        this.requiredCount = Math.max(1, buffer.readVarInt());
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("cargo_definition_id", this.cargoDefinitionId, value -> this.cargoDefinitionId = safe(value), "")
            .setNameKey("ftbquests.task.cargoverse.cargo_trade.cargo_definition_id");
        config.addInt("required_count", this.requiredCount, value -> this.requiredCount = Math.max(1, value), 1, 1, 1_000_000)
            .setNameKey("ftbquests.task.cargoverse.cargo_trade.required_count");
    }

    public String getCargoDefinitionId() {
        return this.cargoDefinitionId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
