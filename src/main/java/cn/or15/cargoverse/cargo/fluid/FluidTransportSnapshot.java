package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.cargo.content.CargoTransportRules;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.resources.ResourceLocation;

/** Frozen fluid identity/mass/decal and numerical properties. Quantities/loss amounts are native mB. */
public record FluidTransportSnapshot(ItemTransportSnapshot rules) implements CargoTransportRules {
    public FluidTransportSnapshot {
        if (rules == null || rules.schemaVersion() != 3 || rules.cargoClass() != CargoClass.LIQUID)
            throw new IllegalArgumentException("Invalid liquid transport rules");
    }
    public CargoClass cargoClass() { return CargoClass.LIQUID; }
    public cn.or15.cargoverse.cargo.transport.model.TransportProperties properties() { return rules.properties(); }
    public ResourceLocation decal() { return rules.decal(); }
    public double massPerBucket() { return rules.unitMass(); }
    public double unitMass() { return massPerBucket() / 1000.0; }
    public double massFor(int amount) { return cn.or15.cargoverse.cargo.content.CargoMeasure.LIQUID.massFor(amount, massPerBucket()); }
    public String affixIdsRaw() { return rules.affixIdsRaw(); }
    public String affixDefinitionsJson() { return rules.affixDefinitionsJson(); }
}
