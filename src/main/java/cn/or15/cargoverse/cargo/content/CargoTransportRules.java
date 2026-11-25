package cn.or15.cargoverse.cargo.content;

import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.resources.ResourceLocation;

/** Read-only projection of frozen native transport rules, not a shared JSON schema. */
public interface CargoTransportRules {
    CargoClass cargoClass();
    ResourceLocation decal();
    /** Declared mass per item, per 1000 mB, or per entity. Use massFor for frozen cargo, including older snapshots. */
    double unitMass();
    double massFor(int nativeAmount);
    cn.or15.cargoverse.cargo.transport.model.TransportProperties properties();
    String affixIdsRaw();
    String affixDefinitionsJson();
}
