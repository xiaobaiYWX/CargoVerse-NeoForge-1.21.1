package cn.or15.cargoverse.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import java.util.Objects;

/** A personal waypoint snapshot, not a claim on the destination or its inventory. */
public record NavigationTarget(ResourceLocation dimension, BlockPos position, String name) {
    public NavigationTarget {
        Objects.requireNonNull(dimension, "dimension");
        position = position.immutable();
        name = TradeMapMarkerNames.normalizeName(name);
    }

    public NavigationTarget(ResourceLocation dimension, BlockPos position) {
        this(dimension, position, "");
    }

    public String displayName() {
        return name.isBlank() ? "x" + position.getX() + " y" + position.getY() + " z" + position.getZ() : name;
    }

    public GlobalPos globalPos() {
        return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension), position);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Dimension", dimension.toString());
        tag.putLong("Position", position.asLong());
        tag.putString("Name", name);
        return tag;
    }

    public static NavigationTarget fromTag(CompoundTag tag) {
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("Dimension"));
        if (dimension == null || !tag.contains("Position", Tag.TAG_LONG)) return null;
        return new NavigationTarget(dimension, BlockPos.of(tag.getLong("Position")), tag.getString("Name"));
    }
}
