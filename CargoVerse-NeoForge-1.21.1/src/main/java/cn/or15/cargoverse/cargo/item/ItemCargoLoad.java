package cn.or15.cargoverse.cargo.item;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import cn.or15.cargoverse.cargo.transport.model.TransportSession;
import java.util.Objects;
import java.util.Optional;

/** Exact native items plus the single authoritative numerical transport session. No wall-clock aging. */
public record ItemCargoLoad(ItemCargoPayload payload, ItemTransportSnapshot transport, TransportSession session)
    implements cn.or15.cargoverse.cargo.content.CargoContent {
    public ItemCargoLoad {
        Objects.requireNonNull(payload); Objects.requireNonNull(transport); Objects.requireNonNull(session);
        transport=bind(payload.identity(),transport);
        if (!transport.properties().equals(session.rules().properties())) throw new IllegalArgumentException("Mismatched item transport session");
    }
    public static ItemCargoLoad load(ItemCargoPayload payload, ItemTransportSnapshot transport,
                                     CargoContainerSnapshot container, long gameTime) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative cargo time");
        transport=bind(payload.identity(),transport);
        requireCapacity(container, transport, payload.count());
        return new ItemCargoLoad(payload,transport,TransportSession.draft(transport.properties()));
    }
    public double cargoMass() { return transport.massFor(payload.count()); }
    public ItemCargoIdentity identity() { return payload.identity(); }
    public int amount() { return payload.count(); }
    public cn.or15.cargoverse.cargo.content.CargoMeasure measure() { return transport.measure(); }
    public Component displayName() { return cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().option(identity(),transport).displayName(); }
    public int capacityIn(CargoContainerSnapshot container) { return container.capacityFor(transport); }
    public ItemCargoLoad withSession(TransportSession value) { return new ItemCargoLoad(payload,transport,value); }
    public ItemCargoLoad removeAmount(int count) { return payload.remove(count).map(p -> new ItemCargoLoad(p,transport,session)).orElse(null); }
    public Change damage(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative damage");
        int lost=Math.min(count,amount());
        return new Change(payload.damage(lost).map(p -> new ItemCargoLoad(p,transport,session)),lost);
    }
    public Change append(ItemCargoPayload incoming, ItemTransportSnapshot rules, CargoContainerSnapshot container, long gameTime) {
        rules=bind(incoming.identity(),rules);
        if (gameTime < 0 || !identity().equals(incoming.identity()) || !transport.equals(rules))
            throw new IllegalArgumentException("Different item variant or transport rules");
        var combined=new ItemCargoPayload(identity(),Math.addExact(amount(),incoming.count()));
        requireCapacity(container,transport,combined.count());
        return new Change(Optional.of(new ItemCargoLoad(combined,transport,session)),0);
    }
    public Withdrawal withdraw(int count, long gameTime) {
        if (gameTime < 0 || count<=0 || count>amount()) throw new IllegalArgumentException("Invalid cargo withdrawal");
        return new Withdrawal(Optional.ofNullable(removeAmount(count)),new ItemCargoPayload(identity(),count),0);
    }
    private static ItemTransportSnapshot bind(ItemCargoIdentity identity,ItemTransportSnapshot rules) {
        return rules.stackSize()>0?rules:rules.withStackSize(identity.restore(
            cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().registries()).getMaxStackSize());
    }
    private static void requireCapacity(CargoContainerSnapshot container, ItemTransportSnapshot rules, int count) {
        if (rules.admissionPolicy()==cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.BLOCKED
            || container==null || !container.supports(rules) || count>container.capacityFor(rules))
            throw new IllegalArgumentException("Incompatible or overloaded item cargo container");
    }
    public record Change(Optional<ItemCargoLoad> load,int lostItems) {}
    public record Withdrawal(Optional<ItemCargoLoad> remaining,ItemCargoPayload output,int lostItems) {}
}
