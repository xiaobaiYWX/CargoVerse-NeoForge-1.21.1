package cn.or15.cargoverse.cargo.content;

import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.resources.ResourceLocation;

/** Read-only projection of frozen native transport rules, not a shared JSON schema. */
public interface CargoTransportRules {
    CargoClass cargoClass();
    ResourceLocation decal();
    /** Mass per one native amount unit, not per UI/quote step. */
    double unitMass();
    double massFor(int nativeAmount);
    cn.or15.cargoverse.cargo.transport.model.TransportProperties properties();
    String affixIdsRaw();
    String affixDefinitionsJson();
}
