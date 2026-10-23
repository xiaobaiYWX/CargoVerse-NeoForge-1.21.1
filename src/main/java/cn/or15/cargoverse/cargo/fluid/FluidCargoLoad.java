package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.transport.CargoLossClock;

/** One exact fluid/component variant. Amounts stay integer mB, including damaged remainders. */
public record FluidCargoLoad(FluidCargoIdentity identity, int amount, FluidTransportSnapshot transport,
                             CargoLossClock clock) implements CargoContent {
    public FluidCargoLoad {
        java.util.Objects.requireNonNull(identity); java.util.Objects.requireNonNull(transport);
        if (amount <= 0) throw new IllegalArgumentException("Nonpositive fluid cargo");
        var policy=transport.rules().timeLimit();
        if (policy.isPresent() != (clock != null) || clock != null && !policy.orElseThrow().equals(clock.schedule()))
            throw new IllegalArgumentException("Fluid clock does not match frozen rules");
    }
    public static FluidCargoLoad load(FluidCargoIdentity id, int amount, FluidTransportSnapshot rules,
                                      CargoContainerSnapshot equipment, long time) {
        if (time < 0 || amount > equipment.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIQUID)
            || equipment.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIQUID) == 0)
            throw new IllegalArgumentException("Incompatible or overloaded liquid container");
        return new FluidCargoLoad(id,amount,rules,rules.rules().timeLimit().map(p -> p.start(time)).orElse(null));
    }
    public CargoMeasure measure() { return CargoMeasure.LIQUID; }
    public double cargoMass() { return transport.massFor(amount); }
    public String displayName() {
        return identity.restore(cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().registries()).getHoverName().getString();
    }
    public int capacityIn(CargoContainerSnapshot container) { return container.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIQUID); }
    public FluidCargoLoad removeAmount(int removed) {
        if (removed <= 0 || removed > amount) throw new IllegalArgumentException("Invalid fluid withdrawal");
        return removed == amount ? null : new FluidCargoLoad(identity,amount-removed,transport,clock);
    }
    public FluidCargoLoad settled(long time) {
        if (time < 0) throw new IllegalArgumentException("Negative fluid time");
        if (clock == null) return this;
        var result=clock.settle(time,amount);
        return result.remainingAmount() == 0 ? null : new FluidCargoLoad(identity,result.remainingAmount(),transport,result.clock());
    }
    public FluidCargoLoad append(int added, FluidTransportSnapshot rules, CargoContainerSnapshot equipment, long time) {
        if (added <= 0 || !transport.equals(rules)) throw new IllegalArgumentException("Fluid transport changed");
        var current=settled(time);
        return load(identity,Math.addExact(current==null?0:current.amount,added),rules,equipment,time);
    }
}
