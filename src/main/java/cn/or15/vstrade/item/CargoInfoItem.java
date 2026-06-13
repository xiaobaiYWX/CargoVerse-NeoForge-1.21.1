package cn.or15.vstrade.item;

import cn.or15.vstrade.cargo.CargoAffixDefinition;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoAffixReloadListener;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.network.CargoInfoResponsePacket;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CargoInfoItem extends Item {
    public CargoInfoItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }

        openForBlock(level, player, context.getClickedPos());
        return InteractionResult.CONSUME;
    }

    public static void openForBlock(ServerLevel level, ServerPlayer player, BlockPos pos) {
        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> entry = CargoPhysicsAdapters.current().findCargoBoxAt(level, metadata, pos);
        if (entry == null) {
            PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, List.of(
                "Cargo not recognized",
                "Clicked: " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
            )));
            return;
        }

        PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, buildInfoLines(level, entry.getKey(), entry.getValue())));
    }

    public static List<String> buildInfoLines(ServerLevel level, long cargoBoxId, CargoBoxSavedData.CargoBoxEntry entry) {
        List<String> lines = new ArrayList<>();
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(entry.presetId());
        ShipTaskRuntimeSavedData.Entry runtimeEntry = findRuntimeEntry(level, cargoBoxId);
        CargoPhysicsAdapter.CargoPhysicsState physicsState = CargoPhysicsAdapters.current().getState(level, entry).orElse(null);

        lines.add("Cargo #" + cargoBoxId);
        lines.add("Name: " + (entry.customName().isBlank() ? entry.presetId() : entry.customName()));
        lines.add("Definition: " + entry.presetId());
        lines.add("Template: " + entry.templateId());
        lines.add("Type: " + (entry.cargoType().isBlank() ? "-" : entry.cargoType()));
        lines.add("Status: " + statusText(entry));
        lines.add("Owner: " + (entry.ownerTeamId().isBlank() ? "-" : entry.ownerTeamId()));
        lines.add("Integrity: " + integrityText(runtimeEntry));

        if (definition != null) {
            lines.add("Price: " + definition.currencyId() + " buy=" + definition.baseBuyPrice() + " sell=" + definition.baseSellPrice());
            lines.add("Max Owned: " + definition.maxOwned());
        }

        lines.add("Pos: " + positionText(entry, physicsState));
        lines.add("Physics: " + physicsText(entry));
        lines.add("Affixes: " + affixesText(definition, entry, runtimeEntry));
        lines.addAll(affixStateLines(runtimeEntry));
        return lines;
    }

    private static String statusText(CargoBoxSavedData.CargoBoxEntry entry) {
        String status = entry.status().isBlank() ? "unknown" : entry.status();
        if (!entry.invalidReason().isBlank()) {
            return status + " (" + entry.invalidReason() + ")";
        }
        return status;
    }

    private static String positionText(CargoBoxSavedData.CargoBoxEntry entry, CargoPhysicsAdapter.CargoPhysicsState physicsState) {
        if (physicsState != null) {
            return String.format("%.1f, %.1f, %.1f", physicsState.posX(), physicsState.posY(), physicsState.posZ());
        }
        BlockPos center = entry.center();
        return center.getX() + ", " + center.getY() + ", " + center.getZ();
    }

    private static String physicsText(CargoBoxSavedData.CargoBoxEntry entry) {
        if (entry.physicsProvider().isBlank()) {
            return "-";
        }
        return entry.physicsProvider() + " / " + entry.physicsId() + " / runtime=" + entry.physicsRuntimeId();
    }

    private static String affixesText(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry, ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        String raw = runtimeEntry == null || runtimeEntry.affixIdsRaw().isBlank() ? entry.affixIdsRaw() : runtimeEntry.affixIdsRaw();
        if (raw.isBlank()) {
            return "-";
        }

        StringBuilder out = new StringBuilder();
        for (String affixId : CargoAffixHelper.parseAffixIds(raw)) {
            if (!out.isEmpty()) {
                out.append(", ");
            }
            CargoAffixDefinition affix = definition == null ? null : definition.inlineAffix(affixId);
            if (affix == null) {
                affix = CargoAffixReloadListener.INSTANCE.get(affixId);
            }
            out.append(affixId);
            if (affix != null && "time_limit".equals(affix.type())) {
                out.append("(").append(affix.paramAsInt("time_limit_ticks", 24000)).append("t)");
            } else if (affix != null && "moisture_proof".equals(affix.type())) {
                out.append("(damage=").append(affix.paramAsDouble("damage_per_second", 1.0D)).append("/s)");
            } else if (affix != null && "cold_proof".equals(affix.type())) {
                out.append("(damage=").append(affix.paramAsDouble("damage_per_second", 1.0D)).append("/s)");
            } else if (affix != null && "keep_upright".equals(affix.type())) {
                out.append("(damage=").append(affix.paramAsDouble("damage_per_second", 1.0D)).append("/s)");
            } else if (affix != null && "fragile".equals(affix.type())) {
                out.append("(threshold=").append(affix.paramAsDouble("speed_delta_threshold", 3.0D))
                    .append(", damage=").append(affix.paramAsDouble("damage_amount", 5.0D)).append(")");
            }
        }
        return out.toString();
    }

    private static List<String> affixStateLines(ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry == null || runtimeEntry.affixState().isEmpty()) {
            return List.of();
        }

        List<String> lines = new ArrayList<>();
        CompoundTag state = runtimeEntry.affixState();
        addMoistureState(lines, state.getCompound("vs_trade:moisture_proof"));
        addColdState(lines, state.getCompound("vs_trade:cold_proof"));
        addUprightState(lines, state.getCompound("vs_trade:keep_upright"));
        addFragileState(lines, state.getCompound("vs_trade:fragile"));
        addTimeLimitState(lines, state.getCompound("vs_trade:time_limit"));
        return lines;
    }

    private static void addMoistureState(List<String> lines, CompoundTag state) {
        if (state.isEmpty()) {
            return;
        }
        lines.add("Moisture: rain=" + state.getBoolean("raining")
            + " water=" + state.getBoolean("inWater")
            + " points=" + state.getInt("rainExposurePoints"));
    }

    private static void addColdState(List<String> lines, CompoundTag state) {
        if (state.isEmpty()) {
            return;
        }
        lines.add("Cold: " + state.getBoolean("cold"));
    }

    private static void addUprightState(List<String> lines, CompoundTag state) {
        if (state.isEmpty()) {
            return;
        }
        lines.add(String.format(
            "Upright: tipped=%s upDot=%.2f",
            state.getBoolean("tipped"),
            state.contains("upDot", Tag.TAG_DOUBLE) ? state.getDouble("upDot") : 1.0D
        ));
    }

    private static void addFragileState(List<String> lines, CompoundTag state) {
        if (state.isEmpty()) {
            return;
        }
        lines.add(String.format(
            "Fragile: shocked=%s speed=%.2f delta=%.2f",
            state.getBoolean("shocked"),
            state.contains("lastSpeed", Tag.TAG_DOUBLE) ? state.getDouble("lastSpeed") : 0.0D,
            state.contains("deltaSpeed", Tag.TAG_DOUBLE) ? state.getDouble("deltaSpeed") : 0.0D
        ));
    }

    private static void addTimeLimitState(List<String> lines, CompoundTag state) {
        if (state.isEmpty() || !state.contains("deadlineGameTime")) {
            return;
        }
        lines.add("Deadline: " + state.getLong("deadlineGameTime"));
    }

    private static String integrityText(ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry == null) {
            return "-";
        }
        return String.format(
            "%.1f / %.1f (%.0f%%)",
            runtimeEntry.integrity(),
            runtimeEntry.maxIntegrity(),
            runtimeEntry.integrityRatio() * 100.0D
        );
    }

    private static ShipTaskRuntimeSavedData.Entry findRuntimeEntry(ServerLevel level, long cargoBoxId) {
        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(level);
        for (ShipTaskRuntimeSavedData.Entry entry : runtime.allEntries()) {
            if (entry.shipId() == cargoBoxId) {
                return entry;
            }
        }
        return null;
    }
}
