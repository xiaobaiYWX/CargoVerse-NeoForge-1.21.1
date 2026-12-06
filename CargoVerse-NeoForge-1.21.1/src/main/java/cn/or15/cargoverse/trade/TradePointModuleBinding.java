package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;

/** Registration-time module choice persisted independently of later data-pack reloads. */
public record TradePointModuleBinding(int minProsperityLevel,
                                      ResourceLocation definition) {
    public TradePointModuleBinding {
        if (minProsperityLevel < 0) throw new IllegalArgumentException("Negative module prosperity level");
        if (definition == null) throw new IllegalArgumentException("Missing module definition");
    }
}
