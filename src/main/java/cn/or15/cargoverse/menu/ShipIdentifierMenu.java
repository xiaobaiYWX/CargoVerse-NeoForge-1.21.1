package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.registry.ModMenus;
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

public class ShipIdentifierMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String tradePointId;
    private final int scanOffsetX;
    private final int scanOffsetY;
    private final int scanOffsetZ;
    private final int widthX;
    private final int widthY;
    private final int widthZ;
    private final List<BuybackPreviewEntry> previewEntries;
    private final Map<String, CargoStructurePreviewSnapshot> structurePreviews;
    private final List<String> acceptedCargoTypes;
    private final boolean adminMode;

    public ShipIdentifierMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(
            containerId,
            inventory,
            buf.readBlockPos(),
            buf.readUtf(64),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            readEntries(buf),
            readPreviewMap(buf),
            readStringList(buf),
            buf.readBoolean()
        );
    }

    public ShipIdentifierMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", 0, 0, 0, 5, 5, 5, List.of(), Map.of(), List.of(), false);
    }

    public ShipIdentifierMenu(int containerId,
                              Inventory inventory,
                              BlockPos blockPos,
                              String tradePointId,
                              int scanOffsetX,
                              int scanOffsetY,
                              int scanOffsetZ,
                              int widthX,
                              int widthY,
                              int widthZ,
                              List<BuybackPreviewEntry> previewEntries,
                              Map<String, CargoStructurePreviewSnapshot> structurePreviews,
                              List<String> acceptedCargoTypes,
                              boolean adminMode) {
        super(ModMenus.SELL_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.scanOffsetX = Mth.clamp(scanOffsetX, -64, 64);
        this.scanOffsetY = Mth.clamp(scanOffsetY, -64, 64);
        this.scanOffsetZ = Mth.clamp(scanOffsetZ, -64, 64);
        this.widthX = Mth.clamp(widthX, 1, 64);
        this.widthY = Mth.clamp(widthY, 1, 64);
        this.widthZ = Mth.clamp(widthZ, 1, 64);
        this.previewEntries = previewEntries == null ? List.of() : List.copyOf(previewEntries);
        this.structurePreviews = structurePreviews == null ? Map.of() : Map.copyOf(structurePreviews);
        this.acceptedCargoTypes = acceptedCargoTypes == null ? List.of() : List.copyOf(acceptedCargoTypes);
        this.adminMode = adminMode;
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    public String getTradePointId() {
        return this.tradePointId;
    }

    public int getRadius() {
        return Math.max(this.widthX, this.widthY);
    }

    public int getWidthX() {
        return this.widthX;
    }

    public int getWidthY() {
        return this.widthY;
    }

    public int getWidthZ() {
        return this.widthZ;
    }

    public int getScanOffsetX() {
        return this.scanOffsetX;
    }

    public int getScanOffsetY() {
        return this.scanOffsetY;
    }

    public int getScanOffsetZ() {
        return this.scanOffsetZ;
    }

    public int getHeight() {
        return this.widthZ;
    }

    public List<BuybackPreviewEntry> getPreviewEntries() {
        return this.previewEntries;
    }

    public CargoStructurePreviewSnapshot getStructurePreview(String cargoDefinitionId) {
        return this.structurePreviews.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, CargoStructurePreviewSnapshot.EMPTY);
    }

    public boolean isAdminMode() {
        return this.adminMode;
    }

    public List<String> getAcceptedCargoTypes() {
        return this.acceptedCargoTypes;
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
                                     String tradePointId,
                                     int scanOffsetX,
                                     int scanOffsetY,
                                     int scanOffsetZ,
                                     int widthX,
                                     int widthY,
                                     int widthZ,
                                     List<BuybackPreviewEntry> previewEntries,
                                     Map<String, CargoStructurePreviewSnapshot> structurePreviews,
                                     List<String> acceptedCargoTypes,
                                     boolean adminMode) {
        buf.writeBlockPos(blockPos);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        buf.writeVarInt(Mth.clamp(scanOffsetX, -64, 64));
        buf.writeVarInt(Mth.clamp(scanOffsetY, -64, 64));
        buf.writeVarInt(Mth.clamp(scanOffsetZ, -64, 64));
        buf.writeVarInt(Mth.clamp(widthX, 1, 64));
        buf.writeVarInt(Mth.clamp(widthY, 1, 64));
        buf.writeVarInt(Mth.clamp(widthZ, 1, 64));
        writeEntries(buf, previewEntries);
        writePreviewMap(buf, structurePreviews);
        writeStringList(buf, acceptedCargoTypes);
        buf.writeBoolean(adminMode);
    }

    private static void writeEntries(FriendlyByteBuf buf, List<BuybackPreviewEntry> entries) {
        List<BuybackPreviewEntry> safe = entries == null ? List.of() : entries;
        buf.writeVarInt(safe.size());
        for (BuybackPreviewEntry entry : safe) {
            buf.writeLong(entry.shipId());
            buf.writeUtf(entry.cargoDefinitionId() == null ? "" : entry.cargoDefinitionId(), 256);
            buf.writeUtf(entry.cargoType() == null ? "" : entry.cargoType(), 64);
            buf.writeUtf(entry.cargoLevel() == null ? "" : entry.cargoLevel(), 16);
            buf.writeUtf(entry.title() == null ? "" : entry.title(), 256);
            buf.writeDouble(Math.max(0.0D, entry.mass()));
            buf.writeNbt(entry.snapshot().toTag());
            CargoPricePreview.write(buf, entry.pricePreview());
        }
    }

    private static List<BuybackPreviewEntry> readEntries(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        List<BuybackPreviewEntry> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            out.add(new BuybackPreviewEntry(
                buf.readLong(),
                buf.readUtf(256),
                buf.readUtf(64),
                buf.readUtf(16),
                buf.readUtf(256),
                Math.max(0.0D, buf.readDouble()),
                CargoInstanceSnapshot.fromTag(buf.readNbt()),
                CargoPricePreview.read(buf)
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
            String cargoDefinitionId = buf.readUtf(256);
            CargoStructurePreviewSnapshot snapshot = CargoStructurePreviewSnapshot.read(buf);
            if (!cargoDefinitionId.isBlank()) {
                out.put(cargoDefinitionId, snapshot);
            }
        }
        return out;
    }

    private static void writeStringList(FriendlyByteBuf buf, List<String> values) {
        List<String> safe = values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(64).toList();
        buf.writeVarInt(safe.size());
        for (String value : safe) buf.writeUtf(value, 64);
    }

    private static List<String> readStringList(FriendlyByteBuf buf) {
        int size = Mth.clamp(buf.readVarInt(), 0, 64);
        List<String> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) out.add(buf.readUtf(64));
        return List.copyOf(out);
    }

    public record BuybackPreviewEntry(long shipId, String cargoDefinitionId, String cargoType, String cargoLevel, String title, double mass, CargoInstanceSnapshot snapshot, CargoPricePreview pricePreview) {
        public BuybackPreviewEntry {
            snapshot = snapshot == null ? CargoInstanceSnapshot.EMPTY : snapshot;
        }
    }
}

