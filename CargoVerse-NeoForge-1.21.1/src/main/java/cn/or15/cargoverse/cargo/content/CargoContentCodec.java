package cn.or15.cargoverse.cargo.content;

import cn.or15.cargoverse.cargo.item.ItemCargoLoad;
import cn.or15.cargoverse.cargo.item.ItemCargoLoadCodec;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Versioned representation dispatch; unsupported kinds must be quarantined by the asset envelope. */
public final class CargoContentCodec {
    public static CompoundTag encode(CargoContent content) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", 2);
        tag.putString("Type", content.kind().id());
        if (content instanceof ItemCargoLoad items) tag.put("Data", ItemCargoLoadCodec.encode(items));
        else if (content instanceof cn.or15.cargoverse.cargo.fluid.FluidCargoLoad fluid) tag.put("Data", cn.or15.cargoverse.cargo.fluid.FluidCargoLoadCodec.encode(fluid));
        else if (content instanceof cn.or15.cargoverse.cargo.entity.LivingCargoLoad living) tag.put("Data", cn.or15.cargoverse.cargo.entity.LivingCargoLoadCodec.encode(living));
        else throw new IllegalArgumentException("No cargo content codec for " + content.kind().id());
        return tag;
    }
    public static CargoContent decode(CompoundTag tag, HolderLookup.Provider registries) {
        if (!Set.of("Version", "Type", "Data").equals(tag.getAllKeys())
            || !tag.contains("Version", Tag.TAG_INT) || tag.getInt("Version") != 2
            || !tag.contains("Type", Tag.TAG_STRING) || !tag.contains("Data", Tag.TAG_COMPOUND))
            throw new IllegalArgumentException("Unsupported cargo content envelope");
        var kind = CargoKind.require(tag.getString("Type"));
        if (kind == CargoKind.SOLID) {
            var decoded = ItemCargoLoadCodec.decode(tag.getCompound("Data"), registries);
            if (decoded instanceof ItemCargoLoadCodec.Resolved resolved) return resolved.load();
            throw new IllegalArgumentException("Unresolved item cargo");
        }
        if (kind == CargoKind.LIQUID) return cn.or15.cargoverse.cargo.fluid.FluidCargoLoadCodec.decode(tag.getCompound("Data"), registries);
        if (kind == CargoKind.LIVING) return cn.or15.cargoverse.cargo.entity.LivingCargoLoadCodec.decode(tag.getCompound("Data"), registries);
        throw new IllegalArgumentException("Cargo kind not implemented: " + kind.id());
    }
    private CargoContentCodec() {}
}
