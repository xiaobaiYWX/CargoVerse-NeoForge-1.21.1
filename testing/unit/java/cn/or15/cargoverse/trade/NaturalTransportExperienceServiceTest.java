package cn.or15.cargoverse.trade;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class NaturalTransportExperienceServiceTest {
    @Test void generatedDestinationAwardsEveryDeliveredItemWithoutOriginFiltering() {
        assertEquals(new NaturalTransportExperienceService.Award(10, 20, 30),
            NaturalTransportExperienceService.calculate(10, true, 2, 3));
    }
    @Test void playerOrManualDestinationNeverAwardsExperience() {
        assertEquals(NaturalTransportExperienceService.Award.NONE,
            NaturalTransportExperienceService.calculate(10, false, 2, 3));
    }
    @Test void partialDeliveriesUseOnlyTheActualTransferredCount() {
        int first = NaturalTransportExperienceService.calculate(3, true, 2, 3).licenseExperience();
        int second = NaturalTransportExperienceService.calculate(5, true, 2, 3).licenseExperience();
        assertEquals(16, first + second);
    }
    @Test void unconfiguredRatesDefaultToZeroAndOverflowSaturates() {
        assertEquals(new NaturalTransportExperienceService.Award(3, 0, 0),
            NaturalTransportExperienceService.calculate(3, true, 0, 0));
        assertEquals(Integer.MAX_VALUE,
            NaturalTransportExperienceService.calculate(3, true, Integer.MAX_VALUE, 0).licenseExperience());
    }
    @Test void invalidQuantitiesAndRatesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(0, true, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(-1, true, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(3, true, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> NaturalTransportExperienceService.calculate(3, true, 1, -1));
    }
}
