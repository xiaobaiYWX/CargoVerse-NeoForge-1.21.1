package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.cargo.CargoAffixDefinition;
import cn.or15.cargoverse.cargo.CargoAffixDefinitionParser;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * A task restriction attached to a special order.
 *
 * <p>This hierarchy is intentionally independent from ordinary cargo affixes:
 * task constraints affect contract validation and difficulty only, while cargo
 * affixes continue to describe freely loaded cargo.</p>
 */
public sealed interface SpecialOrderConstraintSpec
    permits SpecialOrderConstraintSpec.TimeLimit,
    SpecialOrderConstraintSpec.MinimumIntegrity,
    SpecialOrderConstraintSpec.CargoAffixConstraint {
    Gson GSON = new Gson();
    ResourceLocation TIME_LIMIT = id("time_limit");
    ResourceLocation MINIMUM_INTEGRITY = id("minimum_integrity");

    ResourceLocation type();

    double difficultyBonus();

    CompoundTag write();

    /** Runtime environmental/physics behavior, if this task restriction has one. */
    default CargoAffixDefinition runtimeDefinition() {
        return null;
    }

    static SpecialOrderConstraintSpec fromJson(JsonObject json, String context) {
        ResourceLocation type = CargoDataJson.requiredResourceLocation(
            json, "type", context);
        double difficultyBonus = CargoDataJson.requiredDouble(json,
            "difficulty_bonus", 0.0D, 1_000_000.0D, context);
        JsonObject parameters = CargoDataJson.optionalObject(json,
            "parameters", context);
        if (TIME_LIMIT.equals(type)) {
            return new TimeLimit(
                CargoDataJson.requiredInt(parameters, "base_ticks", 20,
                    Integer.MAX_VALUE, context),
                CargoDataJson.requiredInt(parameters,
                    "ticks_per_1000_blocks", 0, Integer.MAX_VALUE, context),
                difficultyBonus);
        }
        if (MINIMUM_INTEGRITY.equals(type)) {
            return new MinimumIntegrity(CargoDataJson.requiredDouble(parameters,
                "minimum", 0.0D, 1_000_000.0D, context), difficultyBonus);
        }
        if (CargoAffixSpec.supportedIds().contains(type)) {
            return cargoAffix(type, parameters, difficultyBonus, context);
        }
        throw new IllegalArgumentException("Unsupported special-order constraint "
            + type + " in " + context);
    }

    static SpecialOrderConstraintSpec read(CompoundTag tag) {
        ResourceLocation type = ResourceLocation.tryParse(tag.getString("Type"));
        if (TIME_LIMIT.equals(type)) {
            return new TimeLimit(Math.max(20, tag.getInt("BaseTicks")),
                Math.max(0, tag.getInt("TicksPer1000Blocks")),
                finiteNonNegative(tag.getDouble("DifficultyBonus")));
        }
        if (MINIMUM_INTEGRITY.equals(type)) {
            return new MinimumIntegrity(
                finiteNonNegative(tag.getDouble("Minimum")),
                finiteNonNegative(tag.getDouble("DifficultyBonus")));
        }
        if (CargoAffixSpec.supportedIds().contains(type)) {
            try {
                JsonObject parameters = tag.contains("ParametersJson")
                    ? JsonParser.parseString(tag.getString("ParametersJson"))
                        .getAsJsonObject()
                    : new JsonObject();
                return cargoAffix(type, parameters,
                    finiteNonNegative(tag.getDouble("DifficultyBonus")),
                    "saved special-order constraint");
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    record TimeLimit(int baseTicks, int ticksPer1000Blocks,
                     double difficultyBonus)
        implements SpecialOrderConstraintSpec {
        @Override
        public ResourceLocation type() {
            return TIME_LIMIT;
        }

        public int resolve(double distance) {
            double ticks = baseTicks + Math.max(0.0D, distance) / 1000.0D
                * ticksPer1000Blocks;
            if (!Double.isFinite(ticks) || ticks >= Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
            return (int) Math.max(20L, Math.round(ticks));
        }

        @Override
        public CompoundTag write() {
            CompoundTag tag = baseTag(this);
            tag.putInt("BaseTicks", baseTicks);
            tag.putInt("TicksPer1000Blocks", ticksPer1000Blocks);
            return tag;
        }
    }

    record MinimumIntegrity(double minimum, double difficultyBonus)
        implements SpecialOrderConstraintSpec {
        @Override
        public ResourceLocation type() {
            return MINIMUM_INTEGRITY;
        }

        @Override
        public CompoundTag write() {
            CompoundTag tag = baseTag(this);
            tag.putDouble("Minimum", minimum);
            return tag;
        }
    }

    /**
     * Special-order counterpart of an ordinary cargo affix.
     *
     * <p>The definition is copied into the accepted contract and evaluated by
     * the same proven physics/environment handlers, without attaching the
     * order to a CargoGood or its transport-affix list.</p>
     */
    record CargoAffixConstraint(ResourceLocation type, double difficultyBonus,
                                CargoAffixDefinition runtimeDefinition)
        implements SpecialOrderConstraintSpec {
        public CargoAffixConstraint {
            if (type == null || runtimeDefinition == null
                || !type.equals(runtimeDefinition.id())) {
                throw new IllegalArgumentException(
                    "Special-order affix constraint type mismatch");
            }
        }

        @Override
        public CompoundTag write() {
            CompoundTag tag = baseTag(this);
            tag.putString("ParametersJson", GSON.toJson(
                runtimeDefinition.params() == null ? new JsonObject()
                    : runtimeDefinition.params()));
            return tag;
        }
    }

    private static CompoundTag baseTag(SpecialOrderConstraintSpec constraint) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", constraint.type().toString());
        tag.putDouble("DifficultyBonus", constraint.difficultyBonus());
        return tag;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", path);
    }

    private static CargoAffixConstraint cargoAffix(ResourceLocation type,
                                                   JsonObject parameters,
                                                   double difficultyBonus,
                                                   String context) {
        JsonObject raw = parameters == null ? new JsonObject()
            : parameters.deepCopy();
        raw.addProperty("id", type.toString());
        CargoAffixSpec spec = CargoAffixSpec.fromJson(raw, context);
        CargoAffixDefinition definition = CargoAffixDefinitionParser.parse(
            type, spec);
        return new CargoAffixConstraint(type, difficultyBonus, definition);
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
}
