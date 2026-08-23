package cn.or15.cargoverse.client.trademap;

import net.minecraft.world.level.biome.Biome;

/** The vanilla precipitation result recorded at the observed surface position. */
public enum TradeMapPrecipitation {
    NONE(0, 3),
    RAIN(1, 2),
    SNOW(2, 0);

    private final int persistentId;
    private final int groundBand;

    TradeMapPrecipitation(int persistentId, int groundBand) {
        this.persistentId = persistentId;
        this.groundBand = groundBand;
    }

    int persistentId() {
        return this.persistentId;
    }

    int groundBand() {
        return this.groundBand;
    }

    static TradeMapPrecipitation fromPersistentId(int id) {
        return switch (id) {
            case 0 -> NONE;
            case 2 -> SNOW;
            default -> RAIN;
        };
    }

    static TradeMapPrecipitation fromBiome(Biome.Precipitation precipitation) {
        return switch (precipitation) {
            case NONE -> NONE;
            case RAIN -> RAIN;
            case SNOW -> SNOW;
        };
    }
}
