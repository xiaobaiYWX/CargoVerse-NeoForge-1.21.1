package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Registration-time module choice persisted independently of later data-pack reloads. */
public record TradePointModuleBinding(int minProsperityLevel,
                                      ResourceLocation definition,
                                      List<String> selectedOffers) {
    public TradePointModuleBinding {
        if (minProsperityLevel < 0) throw new IllegalArgumentException("Negative module prosperity level");
        if (definition == null) throw new IllegalArgumentException("Missing module definition");
        selectedOffers = selectedOffers == null ? List.of()
            : selectedOffers.stream().map(value -> value == null ? "" : value.trim())
                .filter(value -> value.matches("[a-z0-9_.-]+"))
                .limit(256).toList();
    }

    public TradePointModuleBinding(int minProsperityLevel,
                                   ResourceLocation definition) {
        this(minProsperityLevel, definition, List.of());
    }
}
