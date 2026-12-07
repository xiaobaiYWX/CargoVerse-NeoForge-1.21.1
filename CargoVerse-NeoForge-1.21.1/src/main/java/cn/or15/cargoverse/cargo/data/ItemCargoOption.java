package cn.or15.cargoverse.cargo.data;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
/** Read-only selection derived from an actual item, not a separately defined abstract good. */
public record ItemCargoOption(ItemCargoIdentity identity, Component displayName,
                              ItemTransportSnapshot transport) {
    public ItemCargoOption {
        Objects.requireNonNull(identity); Objects.requireNonNull(transport); Objects.requireNonNull(displayName);
    }
    public ResourceLocation id() { return identity.key(); }
    public ResourceLocation icon() { return null; }
    public CargoClass cargoClass() { return transport.cargoClass(); }
    public cn.or15.cargoverse.cargo.content.CargoMeasure measure() { return transport.measure(); }
    public double unitMass() { return transport.unitMass(); }
    public ResourceLocation tradeCurrency() { return ResourceLocation.parse("cargoverse:void_byte"); }
    public ItemCargoPresentation presentation() { return new ItemCargoPresentation(displayName, null); }
}
