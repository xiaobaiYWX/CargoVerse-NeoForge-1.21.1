package cn.or15.cargoverse.vehicleinstrument;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Ordered installed contents only: no world queries, item consumption or vehicle telemetry. */
public final class VehicleInstrumentModules {
    public static final int MAX_SIZE = 4;
    private static final String SAVE_KEY = "Modules";
    private List<VehicleInstrumentType> entries = List.of();

    public VehicleInstrumentModules(VehicleInstrumentType initialType) {
        if (initialType != null && initialType.isModule()) this.entries = List.of(initialType);
    }

    public List<VehicleInstrumentType> entries() { return this.entries; }
    public int size() { return this.entries.size(); }
    public boolean isFull() { return size() == MAX_SIZE; }
    public boolean contains(VehicleInstrumentType type) { return this.entries.contains(type); }
    public boolean needsVelocity() {
        for (var type : this.entries) if (type.needsVelocity()) return true;
        return false;
    }

    public boolean add(VehicleInstrumentType type) {
        if (type == null || !type.isModule() || isFull()) return false;
        var next = new ArrayList<>(this.entries);
        next.add(type);
        this.entries = List.copyOf(next);
        return true;
    }

    /** FIFO removal follows installation/display order and leaves remaining slots compact. */
    public VehicleInstrumentType removeFirst() {
        if (this.entries.isEmpty()) return null;
        var first = this.entries.getFirst();
        this.entries = List.copyOf(this.entries.subList(1, this.entries.size()));
        return first;
    }

    /** Removal and old-housing migration both transfer contents exactly once. */
    public List<VehicleInstrumentType> drain() {
        var previous = this.entries;
        this.entries = List.of();
        return previous;
    }

    public void restore(List<VehicleInstrumentType> entries) {
        this.entries = List.of();
        for (var type : entries) {
            if (isFull()) break;
            add(type);
        }
    }

    public void write(CompoundTag tag) {
        var list = new ListTag();
        for (var type : this.entries) list.add(StringTag.valueOf(type.id()));
        tag.put(SAVE_KEY, list);
    }

    public void read(CompoundTag tag) {
        // Missing metadata is only expected on an old single-dial placement: keep its seed.
        if (!tag.contains(SAVE_KEY)) return;
        this.entries = List.of();
        var list = tag.getList(SAVE_KEY, Tag.TAG_STRING);
        for (int i = 0; i < list.size() && !isFull(); i++) add(VehicleInstrumentType.byId(list.getString(i)));
    }
}
