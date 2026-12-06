package cn.or15.cargoverse.client.trademap;

/** Stable, compact biome climate representation stored in the client map cache. */
final class TradeMapClimate {
    static final int MAX_QUANTIZED = 0xFFFF;
    static final int DEFAULT_BAND = 2;
    private static final int[] BAND_UPPER_EXCLUSIVE = {
        quantize(0.15F), quantize(0.35F), quantize(0.60F), quantize(0.80F)
    };

    private TradeMapClimate() {
    }

    static int quantize(float value) {
        if (!Float.isFinite(value)) return 0;
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return Math.round(clamped * MAX_QUANTIZED);
    }

    static int band(int quantized) {
        int value = Math.max(0, Math.min(MAX_QUANTIZED, quantized));
        for (int band = 0; band < BAND_UPPER_EXCLUSIVE.length; band++) {
            if (value < BAND_UPPER_EXCLUSIVE[band]) return band;
        }
        return 4;
    }

    static int pack(int temperature, int downfall) {
        return (temperature & MAX_QUANTIZED) << 16 | downfall & MAX_QUANTIZED;
    }

    static int temperature(int packed) {
        return packed >>> 16;
    }

    static int downfall(int packed) {
        return packed & MAX_QUANTIZED;
    }
}
