package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.player.PlayerProfileDefinition;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.PlayerShippingStatsSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShippingTerminalMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final List<CargoEntry> entries;
    private final Map<String, CargoStructurePreviewSnapshot> structurePreviews;
    private final CargoShippingLicense.Progress licenseProgress;
    private final PlayerShippingStatsSavedData.Snapshot shippingStats;
    private final PlayerProfileDefinition.RadarChart radarChart;

    public ShippingTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(
            containerId,
            inventory,
            buf.readBlockPos(),
            readEntries(buf),
            readPreviewMap(buf),
            readLicenseProgress(buf),
            readShippingStats(buf),
            readRadarChart(buf)
        );
    }

    public ShippingTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, List.of(), Map.of(), new CargoShippingLicense.Progress("S", "M", 0, 0.0D, 120), PlayerShippingStatsSavedData.Snapshot.EMPTY, PlayerProfileDefinition.DEFAULT.radarChart());
    }

    public ShippingTerminalMenu(int containerId,
                                Inventory inventory,
                                BlockPos blockPos,
                                List<CargoEntry> entries,
                                Map<String, CargoStructurePreviewSnapshot> structurePreviews,
                                CargoShippingLicense.Progress licenseProgress,
                                PlayerShippingStatsSavedData.Snapshot shippingStats,
                                PlayerProfileDefinition.RadarChart radarChart) {
        super(ModMenus.SHIPPING_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.entries = entries == null ? List.of() : List.copyOf(entries);
        this.structurePreviews = structurePreviews == null ? Map.of() : Map.copyOf(structurePreviews);
        this.licenseProgress = licenseProgress == null ? new CargoShippingLicense.Progress("S", "M", 0, 0.0D, 100) : licenseProgress;
        this.shippingStats = shippingStats == null ? PlayerShippingStatsSavedData.Snapshot.EMPTY : shippingStats;
        this.radarChart = radarChart == null ? PlayerProfileDefinition.DEFAULT.radarChart() : radarChart;
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    public List<CargoEntry> getEntries() {
        return this.entries;
    }

    public CargoStructurePreviewSnapshot getStructurePreview(String cargoDefinitionId) {
        return this.structurePreviews.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, CargoStructurePreviewSnapshot.EMPTY);
    }

    public CargoShippingLicense.Progress getLicenseProgress() {
        return this.licenseProgress;
    }

    public PlayerShippingStatsSavedData.Snapshot getShippingStats() {
        return this.shippingStats;
    }

    public PlayerProfileDefinition.RadarChart getRadarChart() {
        return this.radarChart;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    public static void writeSnapshot(FriendlyByteBuf buf,
                                     BlockPos blockPos,
                                     List<CargoEntry> entries,
                                     Map<String, CargoStructurePreviewSnapshot> previews,
                                     CargoShippingLicense.Progress licenseProgress,
                                     PlayerShippingStatsSavedData.Snapshot shippingStats,
                                     PlayerProfileDefinition.RadarChart radarChart) {
        buf.writeBlockPos(blockPos);
        writeEntries(buf, entries);
        writePreviewMap(buf, previews);
        writeLicenseProgress(buf, licenseProgress);
        writeShippingStats(buf, shippingStats);
        writeRadarChart(buf, radarChart);
    }

    private static void writeEntries(FriendlyByteBuf buf, List<CargoEntry> entries) {
        List<CargoEntry> safe = entries == null ? List.of() : entries;
        buf.writeVarInt(safe.size());
        for (CargoEntry entry : safe) {
            buf.writeLong(entry.cargoBoxId());
            buf.writeUtf(entry.cargoDefinitionId(), 256);
            buf.writeUtf(entry.title(), 256);
            buf.writeUtf(entry.cargoGood(), 256);
            buf.writeUtf(entry.cargoLevel(), 16);
            buf.writeUtf(entry.status(), 64);
            buf.writeDouble(entry.integrity());
            buf.writeDouble(entry.maxIntegrity());
            buf.writeDouble(entry.integrityRatio());
            buf.writeUtf(entry.purchaseCurrencyId(), 256);
            buf.writeVarInt(Math.max(0, entry.purchasePrice()));
            buf.writeVarInt(Math.max(0, entry.licenseExperience()));
            buf.writeLong(entry.spawnGameTime());
            buf.writeDouble(Math.max(0.0D, entry.mass()));
            buf.writeNbt(entry.snapshot().toTag());
        }
    }

    private static List<CargoEntry> readEntries(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        List<CargoEntry> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            out.add(new CargoEntry(
                buf.readLong(),
                buf.readUtf(256),
                buf.readUtf(256),
                buf.readUtf(256),
                buf.readUtf(16),
                buf.readUtf(64),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readUtf(256),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readLong(),
                Math.max(0.0D, buf.readDouble()),
                CargoDisplaySnapshot.fromTag(buf.readNbt())
            ));
        }
        return out;
    }

    private static void writePreviewMap(FriendlyByteBuf buf, Map<String, CargoStructurePreviewSnapshot> previews) {
        Map<String, CargoStructurePreviewSnapshot> safe = previews == null ? Map.of() : previews;
        buf.writeVarInt(safe.size());
        for (Map.Entry<String, CargoStructurePreviewSnapshot> entry : safe.entrySet()) {
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 256);
            CargoStructurePreviewSnapshot.write(buf, entry.getValue());
        }
    }

    private static Map<String, CargoStructurePreviewSnapshot> readPreviewMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<String, CargoStructurePreviewSnapshot> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String id = buf.readUtf(256);
            CargoStructurePreviewSnapshot snapshot = CargoStructurePreviewSnapshot.read(buf);
            if (!id.isBlank()) {
                out.put(id, snapshot);
            }
        }
        return out;
    }

    private static void writeLicenseProgress(FriendlyByteBuf buf, CargoShippingLicense.Progress progress) {
        CargoShippingLicense.Progress safe = progress == null ? new CargoShippingLicense.Progress("S", "M", 0, 0.0D, 100) : progress;
        buf.writeUtf(safe.currentLevel(), 16);
        buf.writeUtf(safe.nextLevel(), 16);
        buf.writeVarInt(Math.max(0, safe.score()));
        buf.writeDouble(Math.max(0.0D, Math.min(1.0D, safe.progressRatio())));
        buf.writeVarInt(Math.max(0, safe.remainingScore()));
    }

    private static CargoShippingLicense.Progress readLicenseProgress(FriendlyByteBuf buf) {
        return new CargoShippingLicense.Progress(
            buf.readUtf(16),
            buf.readUtf(16),
            buf.readVarInt(),
            buf.readDouble(),
            buf.readVarInt()
        );
    }

    private static void writeShippingStats(FriendlyByteBuf buf, PlayerShippingStatsSavedData.Snapshot stats) {
        PlayerShippingStatsSavedData.Snapshot safe = stats == null ? PlayerShippingStatsSavedData.Snapshot.EMPTY : stats;
        buf.writeVarInt(Math.max(0, safe.shippingCount()));
        buf.writeLong(Math.max(0L, safe.earnedAmount()));
        buf.writeDouble(Math.max(0.0D, Math.min(1.0D, safe.averageIntegrityRatio())));
        buf.writeDouble(Math.max(0.0D, Math.min(1.0D, safe.integrityScore())));
        buf.writeDouble(Math.max(0.0D, safe.totalWeight()));
        buf.writeLong(Math.max(0L, safe.carrierTicks()));
    }

    private static PlayerShippingStatsSavedData.Snapshot readShippingStats(FriendlyByteBuf buf) {
        return new PlayerShippingStatsSavedData.Snapshot(
            Math.max(0, buf.readVarInt()),
            Math.max(0L, buf.readLong()),
            Math.max(0.0D, Math.min(1.0D, buf.readDouble())),
            Math.max(0.0D, Math.min(1.0D, buf.readDouble())),
            Math.max(0.0D, buf.readDouble()),
            Math.max(0L, buf.readLong())
        );
    }

    private static void writeRadarChart(FriendlyByteBuf buf, PlayerProfileDefinition.RadarChart config) {
        PlayerProfileDefinition.RadarChart safe = config == null ? PlayerProfileDefinition.DEFAULT.radarChart() : config;
        buf.writeDouble(safe.shippingCountK());
        buf.writeDouble(safe.earnedAmountK());
        buf.writeDouble(safe.carrierTimeKSeconds());
        buf.writeDouble(safe.totalWeightK());
        buf.writeDouble(safe.integrityScoreStep());
    }

    private static PlayerProfileDefinition.RadarChart readRadarChart(FriendlyByteBuf buf) {
        return new PlayerProfileDefinition.RadarChart(
            Math.max(1.0D, buf.readDouble()),
            Math.max(1.0D, buf.readDouble()),
            Math.max(1.0D, buf.readDouble()),
            Math.max(1.0D, buf.readDouble()),
            Mth.clamp(buf.readDouble(), 0.001D, 1.0D)
        );
    }

    public record CargoEntry(
        long cargoBoxId,
        String cargoDefinitionId,
        String title,
        String cargoGood,
        String cargoLevel,
        String status,
        double integrity,
        double maxIntegrity,
        double integrityRatio,
        String purchaseCurrencyId,
        int purchasePrice,
        int licenseExperience,
        long spawnGameTime,
        double mass,
        CargoDisplaySnapshot snapshot
    ) {
        public CargoEntry {
            snapshot = snapshot == null ? CargoDisplaySnapshot.EMPTY : snapshot;
        }
    }
}
