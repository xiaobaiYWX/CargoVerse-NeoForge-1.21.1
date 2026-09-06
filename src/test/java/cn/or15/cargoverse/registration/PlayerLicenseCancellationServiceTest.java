package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoLoad;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerLicenseCancellationServiceTest {
    @Test
    void cancellationReclaimsOnlyProviderStarterContainers() {
        CargoContainerInstance purchased = container(20L, false);
        CargoContainerInstance starter = container(10L, true);

        assertEquals(List.of(10L),
            PlayerLicenseCancellationService.starterContainerIds(
                List.of(purchased, starter)));
    }

    private static CargoContainerInstance container(long id,
                                                    boolean starter) {
        return new CargoContainerInstance(id, UUID.randomUUID(),
            "test-" + id, "cargoverse:test",
            CargoContainerSnapshot.EMPTY, 0.0D, CargoLoad.EMPTY,
            null, "active", "", 0L, 0L, BlockPos.ZERO, starter);
    }
}
