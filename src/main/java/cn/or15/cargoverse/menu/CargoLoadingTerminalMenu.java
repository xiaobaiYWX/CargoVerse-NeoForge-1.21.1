package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.CargoTransactionQuantity;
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

public final class CargoLoadingTerminalMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String tradePointId;
    private final int scanOffsetX, scanOffsetY, scanOffsetZ;
    private final int widthX, widthY, widthZ;
    private final boolean adminMode;
    private final List<ContainerEntry> containers;
    private final List<LoadOption> options;
    private final Map<Long, CargoStructurePreviewSnapshot> previews;

    public CargoLoadingTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(64),
            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
            readContainers(buf), readOptions(buf), readPreviews(buf));
    }

    public CargoLoadingTerminalMenu(int containerId, Inventory inventory, BlockPos pos) {
        this(containerId, inventory, pos, "", 0, 0, 0, 5, 5, 5, false, List.of(), List.of(), Map.of());
    }

    public CargoLoadingTerminalMenu(int containerId, Inventory inventory, BlockPos pos, String tradePointId,
                                    int offsetX, int offsetY, int offsetZ, int widthX, int widthY, int widthZ,
                                    boolean adminMode, List<ContainerEntry> containers, List<LoadOption> options,
                                    Map<Long, CargoStructurePreviewSnapshot> previews) {
        super(ModMenus.CARGO_LOADING_TERMINAL.get(), containerId);
        this.blockPos = pos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.scanOffsetX = Mth.clamp(offsetX, -64, 64);
        this.scanOffsetY = Mth.clamp(offsetY, -64, 64);
        this.scanOffsetZ = Mth.clamp(offsetZ, -64, 64);
        this.widthX = Mth.clamp(widthX, 1, 64);
        this.widthY = Mth.clamp(widthY, 1, 64);
        this.widthZ = Mth.clamp(widthZ, 1, 64);
        this.adminMode = adminMode;
        this.containers = new ArrayList<>(containers == null ? List.of() : containers);
        this.options = new ArrayList<>(options == null ? List.of() : options);
        this.previews = new LinkedHashMap<>(previews == null ? Map.of() : previews);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public String getTradePointId() { return tradePointId; }
    public int getScanOffsetX() { return scanOffsetX; }
    public int getScanOffsetY() { return scanOffsetY; }
    public int getScanOffsetZ() { return scanOffsetZ; }
    public int getWidthX() { return widthX; }
    public int getWidthY() { return widthY; }
    public int getWidthZ() { return widthZ; }
    public boolean isAdminMode() { return adminMode; }
    public List<ContainerEntry> getContainers() { return List.copyOf(containers); }
    public List<LoadOption> getOptions(long shipId) {
        return options.stream().filter(value -> value.shipId() == shipId).toList();
    }
    public List<LoadOption> getGoodOptions() {
        Map<String, LoadOption> unique = new LinkedHashMap<>();
        options.forEach(value -> unique.putIfAbsent(value.cargoGood(), value));
        return List.copyOf(unique.values());
    }
    public CargoStructurePreviewSnapshot getPreview(long shipId) {
        return previews.getOrDefault(shipId, CargoStructurePreviewSnapshot.EMPTY);
    }

    public void applySuccessfulLoad(long shipId, String cargoGood, int loadedUnits) {
        LoadOption selected = options.stream().filter(value -> value.shipId() == shipId
            && value.cargoGood().equals(cargoGood)).findFirst().orElse(null);
        if (selected == null) return;
        ContainerEntry updated = null;
        for (int i = 0; i < containers.size(); i++) {
            ContainerEntry entry = containers.get(i);
            if (entry.shipId() == shipId) {
                updated = entry.withLoaded(cargoGood, loadedUnits, selected.unitMass(), selected.baseIntegrity());
                containers.set(i, updated);
            }
        }
        for (int i = 0; i < options.size(); i++) {
            LoadOption option = options.get(i);
            double stock = option.cargoGood().equals(cargoGood)
                ? Math.max(0.0D, option.availableStock() - loadedUnits) : option.availableStock();
            if (option.shipId() == shipId) {
                if (option.cargoGood().equals(cargoGood) && updated != null) {
                    options.set(i, option.afterLoad(stock, Math.max(0, updated.capacity() - updated.amount())));
                } else {
                    options.set(i, option.disabled(stock,
                        "screen.cargoverse.cargo_loading_terminal.reason.other_cargo_loaded"));
                }
            } else if (option.cargoGood().equals(cargoGood)) {
                options.set(i, option.withStock(stock));
            }
        }
    }

    @Override public boolean stillValid(Player player) { return true; }
    @Override public ItemStack quickMoveStack(Player player, int slotIndex) { return ItemStack.EMPTY; }

    public static void writeSnapshot(FriendlyByteBuf buf, BlockPos pos, String tradePointId,
                                     int offsetX, int offsetY, int offsetZ, int widthX, int widthY, int widthZ,
                                     boolean adminMode, List<ContainerEntry> containers, List<LoadOption> options,
                                     Map<Long, CargoStructurePreviewSnapshot> previews) {
        buf.writeBlockPos(pos);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        buf.writeVarInt(Mth.clamp(offsetX, -64, 64));
        buf.writeVarInt(Mth.clamp(offsetY, -64, 64));
        buf.writeVarInt(Mth.clamp(offsetZ, -64, 64));
        buf.writeVarInt(Mth.clamp(widthX, 1, 64));
        buf.writeVarInt(Mth.clamp(widthY, 1, 64));
        buf.writeVarInt(Mth.clamp(widthZ, 1, 64));
        buf.writeBoolean(adminMode);
        writeContainers(buf, containers);
        writeOptions(buf, options);
        Map<Long, CargoStructurePreviewSnapshot> safe = previews == null ? Map.of() : previews;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(safe.size(), 512));
        safe.forEach((id, preview) -> { buf.writeLong(id); CargoStructurePreviewSnapshot.write(buf, preview); });
    }

    private static void writeContainers(FriendlyByteBuf buf, List<ContainerEntry> values) {
        List<ContainerEntry> safe = values == null ? List.of() : values;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(safe.size(), 512));
        for (ContainerEntry value : safe) {
            buf.writeLong(value.shipId());
            buf.writeUtf(value.containerDefinitionId(), 256);
            buf.writeUtf(value.title(), 256);
            buf.writeUtf(value.cargoGood(), 256);
            buf.writeVarInt(value.amount());
            buf.writeVarInt(value.capacity());
            buf.writeDouble(value.integrity());
            buf.writeDouble(value.maxIntegrity());
            buf.writeDouble(value.emptyMass());
            buf.writeDouble(value.totalMass());
            buf.writeDouble(value.durability());
            buf.writeDouble(value.maxDurability());
            buf.writeDouble(value.distance());
            buf.writeBoolean(value.selectable());
            buf.writeUtf(value.reason(), 256);
        }
    }

    private static List<ContainerEntry> readContainers(FriendlyByteBuf buf) {
        int size = cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(buf.readVarInt(), 512);
        List<ContainerEntry> values = new ArrayList<>(size);
        for (int i = 0; i < size; i++) values.add(new ContainerEntry(buf.readLong(), buf.readUtf(256),
            buf.readUtf(256), buf.readUtf(256), buf.readVarInt(), buf.readVarInt(), buf.readDouble(),
            buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
            buf.readDouble(), buf.readBoolean(), buf.readUtf(256)));
        return values;
    }

    private static void writeOptions(FriendlyByteBuf buf, List<LoadOption> values) {
        List<LoadOption> safe = values == null ? List.of() : values;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(safe.size(), 65_536));
        for (LoadOption value : safe) {
            buf.writeLong(value.shipId());
            buf.writeUtf(value.cargoGood(), 256);
            buf.writeDouble(value.availableStock());
            buf.writeDouble(value.maximumStock());
            buf.writeVarInt(value.loadAmount());
            buf.writeVarInt(value.price());
            buf.writeUtf(value.currencyName(), 256);
            buf.writeDouble(value.unitMass());
            buf.writeVarInt(value.baseUnitPrice());
            buf.writeDouble(value.marketModifier());
            buf.writeDouble(value.baseIntegrity());
            buf.writeUtf(value.affixIdsRaw(), 1024);
            buf.writeBoolean(value.selectable());
            buf.writeUtf(value.reason(), 256);
        }
    }

    private static List<LoadOption> readOptions(FriendlyByteBuf buf) {
        int size = cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(buf.readVarInt(), 65_536);
        List<LoadOption> values = new ArrayList<>(size);
        for (int i = 0; i < size; i++) values.add(new LoadOption(buf.readLong(), buf.readUtf(256),
            buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(256),
            buf.readDouble(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readUtf(1024),
            buf.readBoolean(), buf.readUtf(256)));
        return values;
    }

    private static Map<Long, CargoStructurePreviewSnapshot> readPreviews(FriendlyByteBuf buf) {
        int size = cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(buf.readVarInt(), 512);
        Map<Long, CargoStructurePreviewSnapshot> values = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) values.put(buf.readLong(), CargoStructurePreviewSnapshot.read(buf));
        return values;
    }

    public record ContainerEntry(long shipId, String containerDefinitionId, String title, String cargoGood,
                                 int amount, int capacity, double integrity, double maxIntegrity,
                                 double emptyMass, double totalMass, double durability, double maxDurability,
                                 double distance, boolean selectable, String reason) {
        public ContainerEntry {
            containerDefinitionId = safe(containerDefinitionId); title = safe(title); cargoGood = safe(cargoGood);
            amount = Math.max(0, amount); capacity = Math.max(0, capacity);
            integrity = Math.max(0.0D, integrity); maxIntegrity = Math.max(0.0D, maxIntegrity);
            emptyMass = finite(emptyMass); totalMass = finite(totalMass);
            durability = finite(durability); maxDurability = finite(maxDurability);
            distance = Math.max(0.0D, distance); reason = safe(reason);
        }
        public double integrityRatio() { return maxIntegrity <= 0.0D ? 1.0D : Math.min(1.0D, integrity / maxIntegrity); }
        ContainerEntry withLoaded(String type, int added, double unitMass, double goodIntegrity) {
            int next = Math.min(capacity, amount + Math.max(0, added));
            return new ContainerEntry(shipId, containerDefinitionId, title, type, next, capacity,
                maxIntegrity <= 0 ? goodIntegrity : integrity, maxIntegrity <= 0 ? goodIntegrity : maxIntegrity,
                emptyMass, totalMass + Math.max(0, added) * Math.max(0.0D, unitMass), durability, maxDurability,
                distance, next < capacity, next < capacity ? "" : "screen.cargoverse.cargo_loading_terminal.reason.container_full");
        }
    }

    public record LoadOption(long shipId, String cargoGood, double availableStock, double maximumStock,
                             int loadAmount, int price, String currencyName, double unitMass, int baseUnitPrice,
                             double marketModifier, double baseIntegrity, String affixIdsRaw,
                             boolean selectable, String reason) {
        public LoadOption {
            cargoGood = safe(cargoGood); availableStock = Math.max(0.0D, availableStock);
            maximumStock = Math.max(0.0D, maximumStock); loadAmount = Math.max(0, loadAmount);
            price = Math.max(0, price); currencyName = safe(currencyName); unitMass = finite(unitMass);
            baseUnitPrice = Math.max(0, baseUnitPrice); marketModifier = finite(marketModifier);
            baseIntegrity = finite(baseIntegrity); affixIdsRaw = safe(affixIdsRaw); reason = safe(reason);
        }
        LoadOption disabled(double stock, String reason) {
            return new LoadOption(shipId, cargoGood, stock, maximumStock, 0, 0, currencyName,
                unitMass, baseUnitPrice, marketModifier, baseIntegrity, affixIdsRaw, false, reason);
        }
        LoadOption withStock(double stock) {
            if (!selectable || stock < 1.0D) return disabled(stock,
                stock < 1.0D ? "screen.cargoverse.cargo_loading_terminal.reason.stock_empty" : reason);
            int nextAmount = Math.min(loadAmount, CargoTransactionQuantity.wholeUnits(stock));
            return new LoadOption(shipId, cargoGood, stock, maximumStock, nextAmount, totalPrice(nextAmount),
                currencyName, unitMass, baseUnitPrice, marketModifier, baseIntegrity, affixIdsRaw, true, "");
        }
        LoadOption afterLoad(double stock, int remainingCapacity) {
            if (remainingCapacity <= 0) return disabled(stock,
                "screen.cargoverse.cargo_loading_terminal.reason.container_full");
            int nextAmount = Math.min(remainingCapacity, CargoTransactionQuantity.wholeUnits(stock));
            if (nextAmount <= 0) return disabled(stock,
                "screen.cargoverse.cargo_loading_terminal.reason.stock_empty");
            return new LoadOption(shipId, cargoGood, stock, maximumStock, nextAmount, totalPrice(nextAmount),
                currencyName, unitMass, baseUnitPrice, marketModifier, baseIntegrity, affixIdsRaw, true, "");
        }
        public int totalPrice(int units) {
            double value = baseUnitPrice * (double) Math.max(0, units) * marketModifier;
            return !Double.isFinite(value) || value <= 0.0D ? 0
                : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
        }
    }

    private static double finite(double value) { return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D; }
    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
