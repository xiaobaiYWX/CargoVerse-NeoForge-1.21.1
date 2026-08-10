package cn.or15.cargoverse.compat.ftb;

import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.network.chat.Component;

public final class CargoSaleTask extends CargoTradeCountTask {
    public CargoSaleTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return FtbQuestIntegration.CARGO_SALE;
    }

    @Override
    public Component getAltTitle() {
        return Component.translatable("ftbquests.task.cargoverse.cargo_sale.title", getCargoDefinitionId(), getMaxProgress());
    }
}
