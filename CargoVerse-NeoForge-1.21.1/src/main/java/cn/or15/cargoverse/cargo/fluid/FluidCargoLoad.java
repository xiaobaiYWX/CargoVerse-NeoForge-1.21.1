package cn.or15.cargoverse.cargo.fluid;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.transport.model.TransportSession;

/** One exact fluid variant; native mB losses and the same numerical session as items. */
public record FluidCargoLoad(FluidCargoIdentity identity,int amount,FluidTransportSnapshot transport,TransportSession session) implements CargoContent {
    public FluidCargoLoad {
        java.util.Objects.requireNonNull(identity); java.util.Objects.requireNonNull(transport); java.util.Objects.requireNonNull(session);
        if (amount<=0 || !transport.properties().equals(session.rules().properties())) throw new IllegalArgumentException("Invalid fluid cargo/session");
    }
    public static FluidCargoLoad load(FluidCargoIdentity id,int amount,FluidTransportSnapshot rules,CargoContainerSnapshot equipment,long time) {
        if(time<0 || amount>equipment.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIQUID)
            || equipment.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIQUID)==0) throw new IllegalArgumentException("Incompatible liquid container");
        return new FluidCargoLoad(id,amount,rules,TransportSession.draft(rules.properties()));
    }
    public CargoMeasure measure() { return CargoMeasure.LIQUID; }
    public double cargoMass() { return transport.massFor(amount); }
    public Component displayName() { return identity.restore(cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().registries()).getHoverName(); }
    public int capacityIn(CargoContainerSnapshot container) { return container.capacityForForm(cn.or15.cargoverse.trade.CargoClass.LIQUID); }
    public FluidCargoLoad withSession(TransportSession value) { return new FluidCargoLoad(identity,amount,transport,value); }
    public FluidCargoLoad removeAmount(int removed) {
        if(removed<=0 || removed>amount) throw new IllegalArgumentException("Invalid fluid withdrawal");
        return removed==amount?null:new FluidCargoLoad(identity,amount-removed,transport,session);
    }
    public FluidCargoLoad append(int added,FluidTransportSnapshot rules,CargoContainerSnapshot equipment,long time) {
        if(time<0 || added<=0 || !transport.equals(rules)) throw new IllegalArgumentException("Fluid transport changed");
        int total=Math.addExact(amount,added);
        if(total>capacityIn(equipment)) throw new IllegalArgumentException("Liquid capacity exceeded");
        return new FluidCargoLoad(identity,total,transport,session);
    }
}
