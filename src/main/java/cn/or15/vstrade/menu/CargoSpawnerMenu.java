package cn.or15.vstrade.menu;

import cn.or15.vstrade.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

public class CargoSpawnerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String tradePointId;
    private final String terminalDefinitionId;
    private final String cargoDefinitionIdsRaw;
    private final int displayCount;
    private final String weightsRaw;
    private final int spawnOffsetX;
    private final int spawnOffsetY;
    private final int spawnOffsetZ;
    private final String licenseLevel;
    private final Map<String, CargoPricePreview> salePreviews;
    private final Map<String, Integer> remainingStocks;
    private final Map<String, CargoStructurePreviewSnapshot> structurePreviews;
    private final boolean adminMode;

    public CargoSpawnerMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(
            containerId,
            inventory,
            buf.readBlockPos(),
            buf.readUtf(64),
            buf.readUtf(256),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readUtf(16),
            readPricePreviewMap(buf),
            readStockMap(buf),
            readPreviewMap(buf),
            buf.readBoolean()
        );
    }

    public CargoSpawnerMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", "", "", 3, "", 0, 1, 0, "S", Map.of(), Map.of(), Map.of(), false);
    }

    public CargoSpawnerMenu(int containerId,
                            Inventory inventory,
                            BlockPos blockPos,
                            String tradePointId,
                            String terminalDefinitionId,
                            String cargoDefinitionIdsRaw,
                            int displayCount,
                            String weightsRaw,
                            int spawnOffsetX,
                            int spawnOffsetY,
                            int spawnOffsetZ,
                            String licenseLevel,
                            Map<String, CargoPricePreview> salePreviews,
                            Map<String, Integer> remainingStocks,
                            Map<String, CargoStructurePreviewSnapshot> structurePreviews,
                            boolean adminMode) {
        super(ModMenus.BUY_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.terminalDefinitionId = terminalDefinitionId == null ? "" : terminalDefinitionId;
        this.cargoDefinitionIdsRaw = cargoDefinitionIdsRaw == null ? "" : cargoDefinitionIdsRaw;
        this.displayCount = Math.max(1, Math.min(16, displayCount));
        this.weightsRaw = weightsRaw == null ? "" : weightsRaw;
        this.spawnOffsetX = Mth.clamp(spawnOffsetX, -64, 64);
        this.spawnOffsetY = Mth.clamp(spawnOffsetY, -64, 64);
        this.spawnOffsetZ = Mth.clamp(spawnOffsetZ, -64, 64);
        this.licenseLevel = licenseLevel == null ? "S" : licenseLevel;
        this.salePreviews = salePreviews == null ? Map.of() : Map.copyOf(salePreviews);
        this.remainingStocks = remainingStocks == null ? Map.of() : Map.copyOf(remainingStocks);
        this.structurePreviews = structurePreviews == null ? Map.of() : Map.copyOf(structurePreviews);
        this.adminMode = adminMode;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public String getTradePointId() {
        return tradePointId;
    }

    public String getTerminalDefinitionId() {
        return this.terminalDefinitionId;
    }

    public String getCargoDefinitionIdsRaw() {
        return cargoDefinitionIdsRaw;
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

    public boolean isAdminMode() {
        return this.adminMode;
    }

    public CargoPricePreview getSalePreview(String cargoDefinitionId) {
        return this.salePreviews.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, CargoPricePreview.EMPTY);
    }

    public int getRemainingStock(String cargoDefinitionId) {
        return Math.max(-1, this.remainingStocks.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, 0));
    }

    public CargoStructurePreviewSnapshot getStructurePreview(String cargoDefinitionId) {
        return this.structurePreviews.getOrDefault(cargoDefinitionId == null ? "" : cargoDefinitionId, CargoStructurePreviewSnapshot.EMPTY);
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
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 256);
            CargoPricePreview.write(buf, entry.getValue());
        }
    }

    private static Map<String, CargoPricePreview> readPricePreviewMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<String, CargoPricePreview> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String cargoDefinitionId = buf.readUtf(256);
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
            buf.writeUtf(entry.getKey() == null ? "" : entry.getKey(), 256);
            buf.writeVarInt(Math.max(-1, entry.getValue() == null ? 0 : entry.getValue()));
        }
    }

    private static Map<String, Integer> readStockMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            String cargoDefinitionId = buf.readUtf(256);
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
}

