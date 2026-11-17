package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerCargoUnloaderDisplayTest {
    @Test
    void acquisitionPanelShowsExplicitMessageWithoutHidingContainerData() {
        var snapshot = new CargoUnloaderDisplaySnapshot(3L, "货柜 A",
            "cargoverse:test/ore", "测试矿石", 9, 40, 0.8D,
            1.0D, 0, "终币", 4, false);
        assertEquals(Component.translatable(
                "display.cargoverse.cargo_unloader.cannot_sell").getString(),
            PlayerCargoUnloaderDisplay.acquisitionName(snapshot));
        assertEquals("货柜 A", snapshot.containerName());
        assertEquals(9, snapshot.currentUnits());
        assertEquals("", PlayerCargoUnloaderDisplay.acquisitionPrice(snapshot));
    }

    @Test
    void sellableCargoFormatsAcquisitionPrice() {
        var snapshot = new CargoUnloaderDisplaySnapshot(3L, "货柜 A",
            "cargoverse:test/ore", "测试矿石", 9, 40, 0.8D,
            1.0D, 123, "终币", 4, true);
        assertEquals("123终币", PlayerCargoUnloaderDisplay.acquisitionPrice(snapshot));
    }
}
