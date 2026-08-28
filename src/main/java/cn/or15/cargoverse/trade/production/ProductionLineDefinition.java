package cn.or15.cargoverse.trade.production;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.CargoGood;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** One recipe in a pool. No stock, price, clock, or trade-point state is stored here. */
public record ProductionLineDefinition(
    double weight, String id, String displayName, int minProsperityLevel, int techLevel,
    Output output, List<Input> inputs
) {
    public static final int MAX_INPUTS = 64;

    public ProductionLineDefinition {
        if (!Double.isFinite(weight) || weight < 0 || id == null || !id.matches("[a-z0-9_.-]+")
            || displayName == null || displayName.isBlank() || minProsperityLevel < 0 || techLevel < 0) {
            throw new IllegalArgumentException("Invalid production line " + id);
        }
        Objects.requireNonNull(output, "output");
        inputs = List.copyOf(inputs);
        if (inputs.size() > MAX_INPUTS) throw new IllegalArgumentException("Too many inputs in production line " + id);
        double maximumConsumption = 0;
        for (Input input : inputs) {
            double amount = output.amount() * input.consumptionRate();
            // All selectors may choose the same good. Their aggregate must also remain finite.
            maximumConsumption += amount;
            if (!Double.isFinite(maximumConsumption) || (input.consumptionRate() > 0 && amount == 0)) {
                throw new IllegalArgumentException("Input consumption out of numeric range in production line " + id);
            }
        }
    }

    public static ProductionLineDefinition fromJson(JsonObject json, String context) {
        String id = CargoDataJson.requiredString(json, "id", context);
        context += "/" + id;
        JsonObject output = object(json.get("output"), context + " output");
        List<Input> inputs = new ArrayList<>();
        for (JsonElement element : array(json, "inputs", context)) {
            String inputContext = context + " input[" + inputs.size() + "]";
            JsonObject input = object(element, inputContext);
            inputs.add(new Input(
                CargoDataJson.requiredDouble(input, "consumption_rate", 0, Double.MAX_VALUE, inputContext),
                CargoGoodSelector.fromJson(object(input.get("selector"), inputContext + " selector"), inputContext)));
        }
        return new ProductionLineDefinition(
            CargoDataJson.requiredDouble(json, "weight", 0, Double.MAX_VALUE, context), id,
            CargoDataJson.requiredString(json, "display_name", context),
            CargoDataJson.requiredInt(json, "min_prosperity_level", 0, Integer.MAX_VALUE, context),
            CargoDataJson.requiredInt(json, "tech_level", 0, Integer.MAX_VALUE, context),
            new Output(CargoDataJson.requiredResourceLocation(output, "cargo_good", context),
                CargoDataJson.requiredDouble(output, "amount", Double.MIN_VALUE, Double.MAX_VALUE, context)), inputs);
    }

    static JsonObject object(JsonElement value, String context) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException("Expected object in " + context);
        return value.getAsJsonObject();
    }

    static JsonArray array(JsonObject json, String field, String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonArray()) throw new IllegalArgumentException("Expected array " + field + " in " + context);
        return value.getAsJsonArray();
    }

    public record Output(ResourceLocation cargoGood, double amount) {
        public Output {
            if (cargoGood == null || CargoGood.NONE.id().equals(CargoGood.normalize(cargoGood.toString()))
                || cargoGood.getPath().split("/", -1).length != 2 || !Double.isFinite(amount) || amount <= 0) {
                throw new IllegalArgumentException("Invalid production output " + cargoGood + " amount " + amount);
            }
        }
    }

    public record Input(double consumptionRate, CargoGoodSelector selector) {
        public Input {
            Objects.requireNonNull(selector, "selector");
            if (!Double.isFinite(consumptionRate) || consumptionRate < 0) {
                throw new IllegalArgumentException("consumption_rate must be finite and non-negative");
            }
        }
    }
}
