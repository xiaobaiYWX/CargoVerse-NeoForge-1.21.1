package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.production.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Stores selected recipes and concrete bindings, independent of later data-pack edits. */
final class TradePointProductionCodec {
    private TradePointProductionCodec() {}
    static ListTag encode(TradePointProductionLayout layout) {
        ListTag rows = new ListTag();
        for (var line : layout.selectedLines()) {
            CompoundTag row = new CompoundTag();
            row.putString("PoolId",line.poolId().toString()); row.putString("LineId",line.lineId());
            row.putString("DisplayName",line.displayName()); row.putString("OutputGood",line.output().cargoGood().toString());
            row.putDouble("OutputAmount",line.output().amount());
            row.putInt("Slot", layout.slotIndexOf(
                TradePointProductionLayout.lineKey(line)).orElse(-1));
            ListTag inputs = new ListTag();
            for (var input : line.inputs()) {
                CompoundTag binding = new CompoundTag(); binding.putString("CargoGood",input.cargoGood().toString());
                binding.putDouble("ConsumptionRate",input.consumptionRate()); inputs.add(binding);
            }
            row.put("Inputs",inputs); rows.add(row);
        }
        return rows;
    }
    static TradePointProductionLayout decode(ListTag rows) {
        if (rows.size() > 1024) throw new IllegalArgumentException("Too many saved lines");
        List<ResolvedProductionLine> lines = new ArrayList<>();
        List<Integer> slotsByLine = new ArrayList<>();
        boolean hasSlotData = false;
        for (Tag value : rows) {
            CompoundTag row = (CompoundTag)value;
            TradePointStateCodec.requireList(row,"Inputs");
            var output = new ProductionLineDefinition.Output(ResourceLocation.parse(row.getString("OutputGood")),row.getDouble("OutputAmount"));
            List<ResolvedProductionLine.Input> inputs = new ArrayList<>();
            ListTag bindings = row.getList("Inputs",Tag.TAG_COMPOUND);
            if (bindings.size() > ProductionLineDefinition.MAX_INPUTS) throw new IllegalArgumentException("Too many saved inputs");
            for (Tag bindingValue : bindings) {
                CompoundTag binding = (CompoundTag)bindingValue;
                if (!binding.contains("ConsumptionRate",Tag.TAG_DOUBLE))
                    throw new IllegalArgumentException("Missing saved consumption rate");
                double rate = binding.getDouble("ConsumptionRate");
                inputs.add(new ResolvedProductionLine.Input(ResourceLocation.parse(binding.getString("CargoGood")),rate,output.amount()*rate));
            }
            lines.add(new ResolvedProductionLine(ResourceLocation.parse(row.getString("PoolId")),row.getString("LineId"),row.getString("DisplayName"),output,inputs));
            if (row.contains("Slot", Tag.TAG_INT)) {
                hasSlotData = true;
                slotsByLine.add(row.getInt("Slot"));
            } else slotsByLine.add(-1);
        }
        if (!hasSlotData) return new TradePointProductionLayout(lines);
        List<String> slots = new ArrayList<>(Collections.nCopies(
            TradePointProductionLayout.SLOT_COUNT, ""));
        for (int index = 0; index < lines.size(); index++) {
            int slot = slotsByLine.get(index);
            if (slot < 0) continue;
            if (slot >= TradePointProductionLayout.SLOT_COUNT || !slots.get(slot).isEmpty()) {
                throw new IllegalArgumentException("Invalid saved production-line slot");
            }
            slots.set(slot, TradePointProductionLayout.lineKey(lines.get(index)));
        }
        return new TradePointProductionLayout(lines, slots);
    }
}
