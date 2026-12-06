package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointSupplyTable;
import cn.or15.cargoverse.trade.resource.TradePointSupplyTable.Demand;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** The active stage is frozen on first delivery to keep targets and rewards stable across reloads. */
public record TradePointSupplyProgress(long generation, List<Demand> demands, Map<String, Integer> delivered) {
    public static final TradePointSupplyProgress EMPTY = new TradePointSupplyProgress(0, List.of(), Map.of());

    public TradePointSupplyProgress {
        if (generation < 0) throw new IllegalArgumentException("Invalid supply generation");
        demands = demands.isEmpty() ? List.of() : TradePointSupplyTable.validate(demands);
        delivered = Map.copyOf(delivered);
        int known = 0;
        for (Demand demand : demands) {
            Integer units = delivered.get(demand.id());
            if (units == null) continue;
            if (units <= 0 || units > demand.target()) throw new IllegalArgumentException("Invalid delivered amount");
            known++;
        }
        if (known != delivered.size()) throw new IllegalArgumentException("Unknown delivered demand");
    }

    public int delivered(Demand demand) {
        return delivered.getOrDefault(demand.id(), 0);
    }

    TradePointSupplyProgress accept(List<Demand> active, Demand demand, int units) {
        var next = new LinkedHashMap<>(delivered);
        next.put(demand.id(), Math.addExact(delivered(demand), units));
        return new TradePointSupplyProgress(generation, active, next);
    }

    boolean complete() {
        return !demands.isEmpty() && demands.stream().allMatch(row -> delivered(row) == row.target());
    }

    TradePointSupplyProgress advance() {
        return new TradePointSupplyProgress(Math.addExact(generation, 1), List.of(), Map.of());
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("Generation", generation);
        ListTag rows = new ListTag();
        for (Demand demand : demands) {
            var row = new CompoundTag();
            row.putString("Id", demand.id());
            row.putString("Good", demand.cargoGood().toString());
            row.putInt("Step", demand.operationStep());
            row.putInt("Target", demand.target());
            row.putDouble("Reputation", demand.reputation());
            row.putInt("Delivered", delivered(demand));
            rows.add(row);
        }
        tag.put("Demands", rows);
        return tag;
    }

    static TradePointSupplyProgress load(CompoundTag tag) {
        if (tag.isEmpty()) return EMPTY;
        ListTag rows = tag.getList("Demands", Tag.TAG_COMPOUND);
        if (rows.size() > TradePointSupplyTable.MAX_DEMANDS) throw new IllegalArgumentException("Too many saved supply demands");
        var demands = new java.util.ArrayList<Demand>();
        var delivered = new LinkedHashMap<String, Integer>();
        for (Tag entry : rows) {
            var row = (CompoundTag) entry;
            var demand = new Demand(row.getString("Id"), ResourceLocation.parse(row.getString("Good")),
                row.getInt("Step"), row.getInt("Target"), row.getDouble("Reputation"));
            demands.add(demand);
            int units = row.getInt("Delivered");
            if (units != 0) delivered.put(demand.id(), units);
        }
        return new TradePointSupplyProgress(tag.getLong("Generation"), demands, delivered);
    }
}
