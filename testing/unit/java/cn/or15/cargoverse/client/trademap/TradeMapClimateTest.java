package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapClimateTest {
    @Test
    void classifiesTheFiveDeclaredIntervals() {
        assertEquals(0, band(0.00F));
        assertEquals(0, band(0.149F));
        assertEquals(1, band(0.15F));
        assertEquals(1, band(0.349F));
        assertEquals(2, band(0.35F));
        assertEquals(2, band(0.599F));
        assertEquals(3, band(0.60F));
        assertEquals(3, band(0.799F));
        assertEquals(4, band(0.80F));
        assertEquals(4, band(1.00F));
    }

    @Test
    void precipitationDirectlySelectsTheThreeGroundPatterns() {
        assertEquals(0, TradeMapPrecipitation.SNOW.groundBand());
        assertEquals(2, TradeMapPrecipitation.RAIN.groundBand());
        assertEquals(3, TradeMapPrecipitation.NONE.groundBand());
    }

    @Test
    void vegetationUsesDenseBlueNoiseCandidatesAndSeventyPercentFootprint() {
        assertEquals(2, TradeMapVegetationRenderer.CANDIDATE_STEP_SAMPLES);
        assertEquals(7, TradeMapVegetationRenderer.MIN_SPACING_SAMPLES);
        assertEquals(7, TradeMapVegetationRenderer.MOTIF_SCALE_NUMERATOR);
        assertEquals(10, TradeMapVegetationRenderer.MOTIF_SCALE_DENOMINATOR);
        assertEquals(42, TradeMapVegetationRenderer.scaledDimension(60));
        assertEquals(43, TradeMapVegetationRenderer.scaledDimension(61));
    }

    @Test
    void compatibleNeighboringClimateCellsCanShareVegetation() {
        TradeMapClimateProfile warmWet = TradeMapClimateProfile.forBands(3, 3);
        TradeMapClimateProfile hotWet = TradeMapClimateProfile.forBands(4, 3);
        assertEquals(true, warmWet.allows(TradeMapVegetationKind.GRASSLAND_TREES));
        assertEquals(true, hotWet.allows(TradeMapVegetationKind.GRASSLAND_TREES));
        assertEquals(false, hotWet.allows(TradeMapVegetationKind.ARBOR));
    }

    private static int band(float value) {
        return TradeMapClimate.band(TradeMapClimate.quantize(value));
    }
}
