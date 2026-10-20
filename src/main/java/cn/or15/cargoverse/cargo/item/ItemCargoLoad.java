package cn.or15.cargoverse.cargo.item;

import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.CargoLossClock;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import java.util.Objects;
import java.util.Optional;

/** New item transport state; deliberately contains no prices, experience or integrity. */
public record ItemCargoLoad(ItemCargoPayload payload, ItemTransportSnapshot transport, CargoLossClock clock) {
    public ItemCargoLoad {
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(transport, "transport");
        var policy = transport.timeLimit();
        if (policy.isPresent() != (clock != null)
            || clock != null && !policy.orElseThrow().equals(clock.schedule())) {
            throw new IllegalArgumentException("Cargo time state does not match its frozen transport rules");
        }
    }

    public static ItemCargoLoad load(ItemCargoPayload payload, ItemTransportSnapshot transport,
                                     CargoContainerSnapshot container, long gameTime) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative cargo load time");
        requireCapacity(container, transport, payload.count());
        return new ItemCargoLoad(payload, transport, transport.timeLimit().map(policy -> policy.start(gameTime)).orElse(null));
    }

    public double cargoMass() { return transport.massFor(payload.count()); }

    public Change settle(long gameTime) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative cargo time");
        if (clock == null) return new Change(Optional.of(this), 0);
        var settled = clock.settle(gameTime, payload.count());
        return new Change(payload.damage(settled.lostItems())
            .map(remaining -> new ItemCargoLoad(remaining, transport, settled.clock())), settled.lostItems());
    }

    public Change damage(int fixedCount) {
        if (fixedCount < 0) throw new IllegalArgumentException("Negative cargo damage");
        int lost = Math.min(payload.count(), fixedCount);
        return new Change(payload.damage(lost).map(remaining -> new ItemCargoLoad(remaining, transport, clock)), lost);
    }

    public Change append(ItemCargoPayload incoming, ItemTransportSnapshot incomingTransport,
                          CargoContainerSnapshot container, long gameTime) {
        Objects.requireNonNull(incoming, "incoming");
        if (!payload.identity().equals(incoming.identity()) || !transport.equals(incomingTransport)) {
            throw new IllegalArgumentException("Different item variant or transport snapshot");
        }
        Change settled = settle(gameTime);
        int oldCount = settled.load().map(value -> value.payload().count()).orElse(0);
        var combined = new ItemCargoPayload(payload.identity(), Math.addExact(oldCount, incoming.count()));
        // Loading a positive amount restarts protection even if all previous cargo has perished.
        return new Change(Optional.of(load(combined, transport, container, gameTime)), settled.lostItems());
    }

    public Withdrawal withdraw(int count, long gameTime) {
        if (count <= 0) throw new IllegalArgumentException("Nonpositive cargo withdrawal");
        Change settled = settle(gameTime);
        ItemCargoLoad available = settled.load().orElseThrow(() -> new IllegalStateException("Cargo was exhausted"));
        var left = available.payload().remove(count);
        // A partial withdrawal keeps the original clock; output is only the exact original item variant.
        return new Withdrawal(left.map(value -> new ItemCargoLoad(value, transport, available.clock())),
            new ItemCargoPayload(payload.identity(), count), settled.lostItems());
    }

    private static void requireCapacity(CargoContainerSnapshot container, ItemTransportSnapshot transport, int count) {
        if (container == null || !container.supports(transport) || count > container.capacityFor(transport)) {
            throw new IllegalArgumentException("Incompatible or overloaded item cargo container");
        }
    }

    public record Change(Optional<ItemCargoLoad> load, int lostItems) {}
    public record Withdrawal(Optional<ItemCargoLoad> remaining, ItemCargoPayload output, int lostItems) {}
}
