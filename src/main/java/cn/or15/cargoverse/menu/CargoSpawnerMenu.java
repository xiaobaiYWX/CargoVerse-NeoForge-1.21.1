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

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CargoSpawnerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String tradePointId;
    private final String cargoDefinitionIdsRaw;
    private final List<String> saleSlotKeys;
    private final int displayCount;
    private final String weightsRaw;
    private final int spawnOffsetX;
    private final int spawnOffsetY;
    private final int spawnOffsetZ;
    private final String licenseLevel;
    private final int prosperityLevel;
    private final Map<String, CargoPricePreview> salePreviews;
    private final Map<String, String> cargoTypes;
    private final Map<String, Integer> remainingStocks;
    private final Map<String, Integer> requiredProsperity;
    private final Map<String, CargoStructurePreviewSnapshot> structurePreviews;
    private final Map<String, CargoInstanceSnapshot> cargoDisplaySnapshots;
    private final List<String> sellableCargoTypes;
    private final boolean adminMode;

    public CargoSpawnerMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(
            containerId,
            inventory,
            buf.readBlockPos(),
            buf.readUtf(64),
            buf.readUtf(4096),
            readStringList(buf),
            buf.readVarInt(),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readUtf(16),
            buf.readVarInt(),
            readPricePreviewMap(buf),
            readCargoTypeMap(buf),
            readStockMap(buf),
            readIntMap(buf),
            readPreviewMap(buf),
            readCargoSnapshotMap(buf),
            readStringList(buf),
            buf.readBoolean()
        );
    }

    public CargoSpawnerMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", "", List.of(), 3, "", 0, 1, 0, "S", 0, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of(), false);
    }

    public CargoSpawnerMenu(int containerId,
                            Inventory inventory,
                            BlockPos blockPos,
                            String tradePointId,
                            String cargoDefinitionIdsRaw,
                            List<String> saleSlotKeys,
                            int displayCount,
                            String weightsRaw,
                            int spawnOffsetX,
                            int spawnOffsetY,
                            int spawnOffsetZ,
                            String licenseLevel,
                            int prosperityLevel,
                            Map<String, CargoPricePreview> salePreviews,
                            Map<String, String> cargoTypes,
                            Map<String, Integer> remainingStocks,
                            Map<String, Integer> requiredProsperity,
                            Map<String, CargoStructurePreviewSnapshot> structurePreviews,
                            Map<String, CargoInstanceSnapshot> cargoDisplaySnapshots,
                            List<String> sellableCargoTypes,
                            boolean adminMode) {
        super(ModMenus.BUY_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.cargoDefinitionIdsRaw = cargoDefinitionIdsRaw == null ? "" : cargoDefinitionIdsRaw;
        this.saleSlotKeys = saleSlotKeys == null ? List.of() : List.copyOf(saleSlotKeys);
        this.displayCount = Math.max(1, Math.min(30, displayCount));
        this.weightsRaw = weightsRaw == null ? "" : weightsRaw;
        this.spawnOffsetX = Mth.clamp(spawnOffsetX, -64, 64);
        this.spawnOffsetY = Mth.clamp(spawnOffsetY, -64, 64);
        this.spawnOffsetZ = Mth.clamp(spawnOffsetZ, -64, 64);
        this.licenseLevel = licenseLevel == null ? "S" : licenseLevel;
        this.prosperityLevel = Math.max(0, prosperityLevel);
        this.salePreviews = salePreviews == null ? Map.of() : Map.copyOf(salePreviews);
        this.cargoTypes = cargoTypes == null ? Map.of() : Map.copyOf(cargoTypes);
        this.remainingStocks = remainingStocks == null ? Map.of() : Map.copyOf(remainingStocks);
        this.requiredProsperity = requiredProsperity == null ? Map.of() : Map.copyOf(requiredProsperity);
        this.structurePreviews = structurePreviews == null ? Map.of() : Map.copyOf(structurePreviews);
        this.cargoDisplaySnapshots = cargoDisplaySnapshots == null ? Map.of() : Map.copyOf(cargoDisplaySnapshots);
        this.sellableCargoTypes = sellableCargoTypes == null ? List.of() : List.copyOf(sellableCargoTypes);
        this.adminMode = adminMode;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public String getTradePointId() {
        return tradePointId;
    }

    public String getCargoDefinitionIdsRaw() {
        return cargoDefinitionIdsRaw;
    }

    public List<String> getSaleSlotKeys() {
        return this.saleSlotKeys;
    }

    public String getCargoDefinitionId(String saleSlotKey) {
        return cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity.definitionIdFromSaleSlot(saleSlotKey);
    }

    public int getDisplayCount() {
        return displayCount;
    }

    public String getWeightsRaw() {
        return weightsRaw;
    }

    public int getSpawnOffsetX() {
        return spawnOffsetX;
    }

    public int getSpawnOffsetY() {
        return spawnOffsetY;
    }

    public int getSpawnOffsetZ() {
        return spawnOffsetZ;
    }

    public String getLicenseLevel() {
        return this.licenseLevel;
    }

    public int getProsperityLevel() { return this.prosperityLevel; }

    public boolean isAdminMode() {
        return this.adminMode;
    }

    public CargoPricePreview getSalePreview(String cargoDefinitionId) {
        return this.salePreviews.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, CargoPricePreview.EMPTY);
    }

    public String getCargoType(String cargoDefinitionId) {
        return this.cargoTypes.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, "none");
    }

    public static void writeCargoTypeMap(FriendlyByteBuf buf, Map<String, String> cargoTypes) {
        Map<String, String> safe = cargoTypes == null ? Map.of() : cargoTypes;
        buf.writeVarInt(safe.size());
        for (Map.Entry<String, String> entry : safe.entrySet()) {
            buf.writeUtf(entry.getKey(), 320);
            buf.writeUtf(entry.getValue(), 64);
        }
    }

    private static Map<String, String> readCargoTypeMap(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(256, buf.readVarInt()));
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) out.put(buf.readUtf(320), buf.readUtf(64));
        return out;
    }

    public int getRemainingStock(String cargoDefinitionId) {
        return Math.max(-1, this.remainingStocks.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, 0));
    }

    public int getRequiredProsperity(String saleSlotKey) {
        return Math.max(0, this.requiredProsperity.getOrDefault(saleSlotKey == null ? "" : saleSlotKey, 0));
    }

    public static void writeIntMap(FriendlyByteBuf buf, Map<String, Integer> values) {
        Map<String, Integer> safe = values == null ? Map.of() : values;
        buf.writeVarInt(safe.size());
        safe.forEach((key, value) -> { buf.writeUtf(key, 320); buf.writeVarInt(Math.max(0, value)); });
    }

    private static Map<String, Integer> readIntMap(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(256, buf.readVarInt()));
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) out.put(buf.readUtf(320), Math.max(0, buf.readVarInt()));
        return out;
    }

    public CargoStructurePreviewSnapshot getStructurePreview(String cargoDefinitionId) {
        return this.structurePreviews.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, CargoStructurePreviewSnapshot.EMPTY);
    }

    public CargoInstanceSnapshot getCargoDisplaySnapshot(String key) {
        return this.cargoDisplaySnapshots.getOrDefault(key == null ? "" : key, CargoInstanceSnapshot.EMPTY);
    }

    public List<String> getSellableCargoTypes() {
        return this.sellableCargoTypes;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    public static void writePricePreviewMap(FriendlyByteBuf buf, Map<String, CargoPricePreview> previews) {
        Map<String, CargoPricePreview> safe = previews == null ? Map.of() : previews;
        buf.writeVarInt(safe.size());
        for (Map.Entry<String, CargoPricePreview> entry : safe.entrySet()) {
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 320);
            CargoPricePreview.write(buf, entry.getValue());
        }
    }

    private static Map<String, CargoPricePreview> readPricePreviewMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<String, CargoPricePreview> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String cargoDefinitionId = buf.readUtf(320);
            CargoPricePreview preview = CargoPricePreview.read(buf);
            if (!cargoDefinitionId.isBlank()) {
                out.put(cargoDefinitionId, preview);
            }
        }
        return out;
    }

    public static void writeStockMap(FriendlyByteBuf buf, Map<String, Integer> stocks) {
        Map<String, Integer> safe = stocks == null ? Map.of() : stocks;
        buf.writeVarInt(safe.size());
        for (Map.Entry<String, Integer> entry : safe.entrySet()) {
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 320);
            buf.writeVarInt(Math.max(-1, entry.getValue() == null ? 0 : entry.getValue()));
        }
    }

    private static Map<String, Integer> readStockMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String cargoDefinitionId = buf.readUtf(320);
            int stock = Math.max(-1, buf.readVarInt());
            if (!cargoDefinitionId.isBlank()) {
                out.put(cargoDefinitionId, stock);
            }
        }
        return out;
    }

    public static void writePreviewMap(FriendlyByteBuf buf, Map<String, CargoStructurePreviewSnapshot> previews) {
        Map<String, CargoStructurePreviewSnapshot> safe = previews == null ? Map.of() : previews;
        buf.writeVarInt(safe.size());
        for (Map.Entry<String, CargoStructurePreviewSnapshot> entry : safe.entrySet()) {
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 320);
            CargoStructurePreviewSnapshot.write(buf, entry.getValue());
        }
    }

    private static Map<String, CargoStructurePreviewSnapshot> readPreviewMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<String, CargoStructurePreviewSnapshot> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String cargoDefinitionId = buf.readUtf(320);
            CargoStructurePreviewSnapshot snapshot = CargoStructurePreviewSnapshot.read(buf);
            if (!cargoDefinitionId.isBlank()) {
                out.put(cargoDefinitionId, snapshot);
            }
        }
        return out;
    }

    public static void writeCargoSnapshotMap(FriendlyByteBuf buf, Map<String, CargoInstanceSnapshot> snapshots) {
        Map<String, CargoInstanceSnapshot> safe = snapshots == null ? Map.of() : snapshots;
        buf.writeVarInt(safe.size());
        for (Map.Entry<String, CargoInstanceSnapshot> entry : safe.entrySet()) {
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 320);
            buf.writeNbt((entry.getValue() == null ? CargoInstanceSnapshot.EMPTY : entry.getValue()).toTag());
        }
    }

    private static Map<String, CargoInstanceSnapshot> readCargoSnapshotMap(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(256, buf.readVarInt()));
        Map<String, CargoInstanceSnapshot> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String key = buf.readUtf(320);
            CargoInstanceSnapshot snapshot = CargoInstanceSnapshot.fromTag(buf.readNbt());
            if (!key.isBlank()) out.put(key, snapshot);
        }
        return out;
    }

    public static void writeStringList(FriendlyByteBuf buf, List<String> values) {
        List<String> safe = values == null ? List.of() : values;
        int size = Math.min(64, safe.size());
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            buf.writeUtf(safe.get(i) == null ? "" : safe.get(i), 64);
        }
    }

    private static List<String> readStringList(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(64, buf.readVarInt()));
        List<String> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String value = buf.readUtf(64);
            if (!value.isBlank()) {
                out.add(value);
            }
        }
        return out;
    }
}

