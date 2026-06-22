package cn.or15.vstrade.item;

import cn.or15.vstrade.cargo.CargoAffixDefinition;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoOwnerNameResolver;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoMassFormatter;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.network.CargoInfoResponsePacket;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CargoInfoItem extends Item {
    public CargoInfoItem(Properties properties) {
        super(properties);
    }

    public static void sendForBlock(ServerLevel level, ServerPlayer player, BlockPos pos, boolean showNotFound) {
        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> entry = CargoPhysicsAdapters.current().findCargoBoxAt(level, metadata, pos);
        if (entry == null) {
            if (showNotFound) {
                PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, List.of(
                    CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.not_found"),
                    CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.not_found_hint")
                )));
            } else {
                PacketDistributor.sendToPlayer(player, CargoInfoResponsePacket.empty());
            }
            return;
        }

        PacketDistributor.sendToPlayer(player, new CargoInfoResponsePacket(true, buildInfoLines(level, entry.getKey(), entry.getValue())));
    }

    public static List<String> buildInfoLines(ServerLevel level, long cargoBoxId, CargoBoxSavedData.CargoBoxEntry entry) {
        List<String> lines = new ArrayList<>();
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(entry.presetId());
        CargoRuntimeSavedData.Entry runtimeEntry = findRuntimeEntry(level, cargoBoxId);

        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.name", cargoName(definition, entry)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.level", cargoLevelText(definition, entry, runtimeEntry)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.purchase_price", purchasePriceText(entry)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.currency", currencyText(definition == null ? "" : definition.currencyId())));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.max_owned", definition == null ? "-" : definition.maxOwned()));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.weight", definition == null ? "-" : CargoMassFormatter.format(CargoStructurePreviewSnapshot.read(level, definition).mass())));
        lines.add("");
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.integrity", integrityText(runtimeEntry, definition)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.remaining_time", remainingTimeText(level, definition, entry, runtimeEntry)));
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.status", cargoStatusArg(entry, runtimeEntry)));
        lines.add(CargoInfoResponsePacket.trList("item.cargoverse.cargo_info.line.affixes", affixNameKeys(definition, entry, runtimeEntry)));
        lines.add("");
        lines.add(CargoInfoResponsePacket.tr("item.cargoverse.cargo_info.line.owner", CargoOwnerNameResolver.resolve(level, entry.ownerId())));
        return lines;
    }

    private static String cargoName(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry) {
        if (definition != null && !definition.displayName().isBlank()) {
            return definition.displayName();
        }
        return entry.customName().isBlank() ? entry.presetId() : entry.customName();
    }

    private static String cargoLevelText(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry, CargoRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry != null && !runtimeEntry.cargoLevel().isBlank()) {
            return runtimeEntry.cargoLevel();
        }
        if (entry != null && !entry.cargoLevel().isBlank()) {
            return entry.cargoLevel();
        }
        return definition == null ? "M" : definition.cargoLevel();
    }

    private static String purchasePriceText(CargoBoxSavedData.CargoBoxEntry entry) {
        if (entry == null || (entry.purchaseCurrencyId().isBlank() && entry.purchasePrice() <= 0)) {
            return "-";
        }
        if (entry.purchasePrice() <= 0) {
            return CargoInfoResponsePacket.argKey("item.cargoverse.cargo_info.price.free");
        }
        return currencyName(entry.purchaseCurrencyId()) + " x" + entry.purchasePrice();
    }

    private static String currencyText(String currencyId) {
        if (currencyId == null || currencyId.isBlank()) {
            return "-";
        }
        String name = currencyName(currencyId);
        return name.equals(currencyId) ? currencyId : name + " (" + currencyId + ")";
    }

    private static String currencyName(String currencyId) {
        ResourceLocation id = ResourceLocation.tryParse(currencyId == null ? "" : currencyId);
        if (id == null) {
            return currencyId == null || currencyId.isBlank() ? "-" : currencyId;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return currencyId;
        }
        return item.getDescription().getString();
    }

    private static List<String> affixNameKeys(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry, CargoRuntimeSavedData.Entry runtimeEntry) {
        String raw = runtimeEntry == null || runtimeEntry.affixIdsRaw().isBlank() ? entry.affixIdsRaw() : runtimeEntry.affixIdsRaw();
        if (raw.isBlank()) {
            return List.of("item.cargoverse.cargo_info.affixes.none");
        }

        List<String> out = new ArrayList<>();
        for (String affixId : CargoAffixHelper.parseAffixIds(raw)) {
            CargoAffixDefinition affix = definition == null ? null : definition.inlineAffix(affixId);
            out.add(affixNameKey(affix, affixId));
        }
        return out;
    }

    private static String affixNameKey(CargoAffixDefinition affix, String affixId) {
        if (affix == null || affix.type() == null) {
            return affixId;
        }
        return switch (affix.type()) {
            case "time_limit" -> "affix.cargoverse.time_limit.name";
            case "moisture_proof" -> "affix.cargoverse.moisture_proof.name";
            case "cold_proof" -> "affix.cargoverse.cold_proof.name";
            case "keep_upright" -> "affix.cargoverse.keep_upright.name";
            case "fragile" -> "affix.cargoverse.fragile.name";
            default -> affixId;
        };
    }

    private static String integrityText(CargoRuntimeSavedData.Entry runtimeEntry, CargoDefinition definition) {
        double maxIntegrity = runtimeEntry == null
            ? (definition == null ? 100.0D : definition.maxIntegrity())
            : runtimeEntry.maxIntegrity();
        double integrity = runtimeEntry == null ? maxIntegrity : runtimeEntry.integrity();
        double ratio = maxIntegrity <= 0.0D ? 0.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity));
        return String.format("%.0f%% (%.0f / %.0f)", ratio * 100.0D, integrity, maxIntegrity);
    }

    private static String remainingTimeText(ServerLevel level, CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry, CargoRuntimeSavedData.Entry runtimeEntry) {
        long deadline = timeLimitDeadline(definition, entry, runtimeEntry);
        if (deadline <= 0L) {
            return "∞";
        }
        long remainingTicks = Math.max(0L, deadline - level.getGameTime());
        long totalSeconds = remainingTicks / 20L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private static long timeLimitDeadline(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry, CargoRuntimeSavedData.Entry runtimeEntry) {
        CargoAffixDefinition timeLimit = timeLimitAffix(definition, entry, runtimeEntry);
        if (timeLimit == null || runtimeEntry == null) {
            return 0L;
        }

        CompoundTag state = runtimeEntry.affixState().getCompound("cargoverse:time_limit");
        if (state.contains("deadlineGameTime", Tag.TAG_LONG)) {
            return state.getLong("deadlineGameTime");
        }
        int limitTicks = Math.max(20, timeLimit.paramAsInt("time_limit_ticks", 24000));
        return runtimeEntry.spawnGameTime() + limitTicks;
    }

    private static CargoAffixDefinition timeLimitAffix(CargoDefinition definition, CargoBoxSavedData.CargoBoxEntry entry, CargoRuntimeSavedData.Entry runtimeEntry) {
        if (definition == null) {
            return null;
        }
        String raw = runtimeEntry == null || runtimeEntry.affixIdsRaw().isBlank() ? entry.affixIdsRaw() : runtimeEntry.affixIdsRaw();
        for (String affixId : CargoAffixHelper.parseAffixIds(raw)) {
            CargoAffixDefinition affix = definition.inlineAffix(affixId);
            if (affix != null && "time_limit".equals(affix.type())) {
                return affix;
            }
        }
        return null;
    }

    private static String cargoStatusArg(CargoBoxSavedData.CargoBoxEntry entry, CargoRuntimeSavedData.Entry runtimeEntry) {
        String status = runtimeEntry == null ? entry.status() : runtimeEntry.status();
        String invalidReason = runtimeEntry == null ? entry.invalidReason() : runtimeEntry.invalidReason();
        if (!"invalid".equalsIgnoreCase(status)) {
            return CargoInfoResponsePacket.argKey("item.cargoverse.cargo_info.status.active");
        }
        String reasonKey = invalidReasonKey(invalidReason);
        return reasonKey == null
            ? (invalidReason == null || invalidReason.isBlank() ? CargoInfoResponsePacket.argKey("item.cargoverse.cargo_info.status.invalid") : invalidReason)
            : CargoInfoResponsePacket.argKey(reasonKey);
    }

    private static String invalidReasonKey(String invalidReason) {
        return switch (invalidReason == null ? "" : invalidReason) {
            case "time_limit" -> "item.cargoverse.cargo_info.invalid_reason.time_limit";
            case "water_damage" -> "item.cargoverse.cargo_info.invalid_reason.water_damage";
            case "rain_damage" -> "item.cargoverse.cargo_info.invalid_reason.rain_damage";
            case "cold_damage" -> "item.cargoverse.cargo_info.invalid_reason.cold_damage";
            case "tipped_damage" -> "item.cargoverse.cargo_info.invalid_reason.tipped_damage";
            case "impact_damage" -> "item.cargoverse.cargo_info.invalid_reason.impact_damage";
            default -> null;
        };
    }

    private static CargoRuntimeSavedData.Entry findRuntimeEntry(ServerLevel level, long cargoBoxId) {
        CargoRuntimeSavedData runtime = CargoRuntimeSavedData.get(level);
        for (CargoRuntimeSavedData.Entry entry : runtime.allEntries()) {
            if (entry.shipId() == cargoBoxId) {
                return entry;
            }
        }
        return null;
    }
}

