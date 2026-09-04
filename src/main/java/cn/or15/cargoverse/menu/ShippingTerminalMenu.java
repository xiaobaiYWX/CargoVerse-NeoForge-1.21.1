package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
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

    public ShippingTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(
            containerId,
            inventory,
            buf.readBlockPos(),
            readEntries(buf),
            readPreviewMap(buf),
            readLicenseProgress(buf)
        );
    }

    public ShippingTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, List.of(), Map.of(),
            new CargoShippingLicense.Progress("S", "M", 0, 0.0D, 120));
    }

    public ShippingTerminalMenu(int containerId,
                                Inventory inventory,
                                BlockPos blockPos,
                                List<CargoEntry> entries,
                                Map<String, CargoStructurePreviewSnapshot> structurePreviews,
                                CargoShippingLicense.Progress licenseProgress) {
        super(ModMenus.SHIPPING_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.entries = entries == null ? List.of() : List.copyOf(entries);
        this.structurePreviews = structurePreviews == null ? Map.of() : Map.copyOf(structurePreviews);
        this.licenseProgress = licenseProgress == null ? new CargoShippingLicense.Progress("S", "M", 0, 0.0D, 100) : licenseProgress;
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
                                     CargoShippingLicense.Progress licenseProgress) {
        buf.writeBlockPos(blockPos);
        writeEntries(buf, entries);
        writePreviewMap(buf, previews);
        writeLicenseProgress(buf, licenseProgress);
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
