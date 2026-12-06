package cn.or15.cargoverse.cargo.transport;

import java.util.Locale;

/** The authored per-item mass tiers. Saved loads retain their original numeric mass. */
public enum ItemTransportMassTier {
    MASSLESS(0), LIGHT(0.01), MEDIUM(0.05), HEAVY(0.1), VERY_HEAVY(0.2);

    private static final ItemTransportMassTier[] TIERS = values();
    private final double massPerItem;
    private final String translationKey;

    ItemTransportMassTier(double massPerItem) {
        this.massPerItem = massPerItem;
        this.translationKey = "tooltip.cargoverse.transport_mass." + name().toLowerCase(Locale.ROOT);
    }

    public double massPerItem() { return massPerItem; }

    public String translationKey() { return translationKey; }

    public static ItemTransportMassTier fromMass(double massPerItem) {
        for (var tier : TIERS) {
            if (tier.massPerItem == massPerItem) return tier;
        }
        throw new IllegalArgumentException("Unsupported item transport mass: " + massPerItem);
    }

    public static ItemTransportMassTier byNetworkId(int id) {
        if (id < 0 || id >= TIERS.length) throw new IllegalArgumentException("Invalid item transport mass tier: " + id);
        return TIERS[id];
    }
}
