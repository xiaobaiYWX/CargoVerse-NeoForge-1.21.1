package cn.or15.cargoverse.trade;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class NaturalTransportExperienceServiceTest {
    @Test void registeredDestinationAwardsEveryDeliveredItemWithoutOriginFiltering() {
        assertEquals(new NaturalTransportExperienceService.Award(10, 20),
            NaturalTransportExperienceService.calculate(10, true, 2, 1));
    }
    @Test void playerOrManualDestinationNeverAwardsExperience() {
        assertEquals(NaturalTransportExperienceService.Award.NONE,
            NaturalTransportExperienceService.calculate(10, false, 2, 1));
    }
    @Test void partialDeliveriesUseOnlyTheActualTransferredCount() {
        int first = NaturalTransportExperienceService.calculate(3, true, 2, 1).licenseExperience();
        int second = NaturalTransportExperienceService.calculate(5, true, 2, 1).licenseExperience();
        assertEquals(16, first + second);
    }
    @Test void unconfiguredRatesDefaultToZeroAndOverflowSaturates() {
        assertEquals(new NaturalTransportExperienceService.Award(3, 0),
            NaturalTransportExperienceService.calculate(3, true, 0, 1));
        assertEquals(Integer.MAX_VALUE,
            NaturalTransportExperienceService.calculate(3, true, Integer.MAX_VALUE, 1).licenseExperience());
    }
    @Test void partialOperationAwardsFractionalOperationExperienceRoundedDown() {
        assertEquals(new NaturalTransportExperienceService.Award(0.75, 2),
            NaturalTransportExperienceService.calculate(48, true, 3, 64));
    }
    @Test void invalidQuantitiesAndRatesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(0, true, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(-1, true, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(3, true, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(3, true, 1, -1));
    }
}
