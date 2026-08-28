package cn.or15.cargoverse.menu;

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

public final class CargoHandlingTerminalMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String tradePointId;
    private final int scanOffsetX, scanOffsetY, scanOffsetZ;
    private final int widthX, widthY, widthZ;
    private final boolean adminMode;
    private final List<SupplyEntry> supplies;
    private final List<ContainerEntry> containers;
    private final Map<Long, CargoStructurePreviewSnapshot> previews;

    public CargoHandlingTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(64),
            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
            readSupplies(buf), readContainers(buf), readPreviews(buf));
    }

    public CargoHandlingTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", 0, 0, 0, 5, 5, 5, false,
            List.of(), List.of(), Map.of());
    }

    public CargoHandlingTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos,
                                     String tradePointId, int scanOffsetX, int scanOffsetY, int scanOffsetZ,
                                     int widthX, int widthY, int widthZ, boolean adminMode,
                                     List<SupplyEntry> supplies, List<ContainerEntry> containers,
                                     Map<Long, CargoStructurePreviewSnapshot> previews) {
        super(ModMenus.CARGO_HANDLING_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.scanOffsetX = Mth.clamp(scanOffsetX, -64, 64);
        this.scanOffsetY = Mth.clamp(scanOffsetY, -64, 64);
        this.scanOffsetZ = Mth.clamp(scanOffsetZ, -64, 64);
        this.widthX = Mth.clamp(widthX, 1, 64);
        this.widthY = Mth.clamp(widthY, 1, 64);
        this.widthZ = Mth.clamp(widthZ, 1, 64);
        this.adminMode = adminMode;
        this.supplies = new ArrayList<>(supplies == null ? List.of() : supplies);
        this.containers = new ArrayList<>(containers == null ? List.of() : containers);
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
    public List<SupplyEntry> getSupplies() { return List.copyOf(supplies); }
    public List<ContainerEntry> getContainers() { return List.copyOf(containers); }
    public CargoStructurePreviewSnapshot getPreview(long shipId) {
        return previews.getOrDefault(shipId, CargoStructurePreviewSnapshot.EMPTY);
    }

    public void applySuccessfulUnload(long shipId, int unloadedUnits) {
        for (int i = 0; i < containers.size(); i++) {
            ContainerEntry entry = containers.get(i);
            if (entry.shipId() != shipId) continue;
            containers.set(i, entry.afterUnload(unloadedUnits));
            for (int j = 0; j < supplies.size(); j++) {
                SupplyEntry supply = supplies.get(j);
                if (supply.cargoGood().equals(entry.cargoGood())) {
                    supplies.set(j, supply.withCurrent(Math.min(supply.maximum(), supply.current() + unloadedUnits)));
                    break;
                }
            }
            return;
        }
    }

    @Override public boolean stillValid(Player player) { return true; }
    @Override public ItemStack quickMoveStack(Player player, int slotIndex) { return ItemStack.EMPTY; }

    public static void writeSnapshot(FriendlyByteBuf buf, BlockPos pos, String tradePointId,
                                     int scanOffsetX, int scanOffsetY, int scanOffsetZ,
                                     int widthX, int widthY, int widthZ, boolean adminMode,
                                     List<SupplyEntry> supplies,
                                     List<ContainerEntry> containers,
                                     Map<Long, CargoStructurePreviewSnapshot> previews) {
        buf.writeBlockPos(pos);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        buf.writeVarInt(Mth.clamp(scanOffsetX, -64, 64));
        buf.writeVarInt(Mth.clamp(scanOffsetY, -64, 64));
        buf.writeVarInt(Mth.clamp(scanOffsetZ, -64, 64));
        buf.writeVarInt(Mth.clamp(widthX, 1, 64));
        buf.writeVarInt(Mth.clamp(widthY, 1, 64));
        buf.writeVarInt(Mth.clamp(widthZ, 1, 64));
        buf.writeBoolean(adminMode);
        writeSupplies(buf, supplies);
        writeContainers(buf, containers);
        Map<Long, CargoStructurePreviewSnapshot> safe = previews == null ? Map.of() : previews;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(safe.size(), 512));
        safe.forEach((shipId, preview) -> {
            buf.writeLong(shipId);
            CargoStructurePreviewSnapshot.write(buf, preview);
        });
    }

    private static void writeSupplies(FriendlyByteBuf buf, List<SupplyEntry> values) {
        List<SupplyEntry> safe = values == null ? List.of() : values;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(safe.size()));
        for (SupplyEntry entry : safe) {
            buf.writeUtf(entry.cargoGood(), 256);
            buf.writeDouble(entry.current());
            buf.writeDouble(entry.maximum());
            buf.writeBoolean(entry.unlocked());
            buf.writeDouble(entry.unitMass());
            buf.writeVarInt(entry.baseUnitPrice());
            buf.writeDouble(entry.marketModifier());
            buf.writeUtf(entry.currencyName(), 256);
            buf.writeUtf(entry.affixIdsRaw(), 1024);
        }
    }

    private static List<SupplyEntry> readSupplies(FriendlyByteBuf buf) {
        int size = cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(buf.readVarInt());
        List<SupplyEntry> values = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            values.add(new SupplyEntry(buf.readUtf(256), buf.readDouble(), buf.readDouble(), buf.readBoolean(),
                buf.readDouble(), buf.readVarInt(), buf.readDouble(), buf.readUtf(256), buf.readUtf(1024)));
        }
        return values;
    }

    private static void writeContainers(FriendlyByteBuf buf, List<ContainerEntry> values) {
        List<ContainerEntry> safe = values == null ? List.of() : values;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(safe.size(), 512));
        for (ContainerEntry entry : safe) {
            buf.writeLong(entry.shipId());
            buf.writeUtf(entry.containerDefinitionId(), 256);
            buf.writeUtf(entry.title(), 256);
            buf.writeUtf(entry.cargoGood(), 256);
            buf.writeVarInt(entry.amount());
            buf.writeDouble(entry.integrity());
            buf.writeDouble(entry.maxIntegrity());
            buf.writeVarInt(entry.payout());
            buf.writeUtf(entry.currencyName(), 256);
            buf.writeVarInt(entry.capacity());
            buf.writeDouble(entry.emptyMass());
            buf.writeDouble(entry.totalMass());
            buf.writeDouble(entry.durability());
            buf.writeDouble(entry.maxDurability());
            buf.writeDouble(entry.unitMass());
            buf.writeDouble(entry.distance());
            buf.writeBoolean(entry.eligible());
            buf.writeUtf(entry.reason(), 256);
        }
    }

    private static List<ContainerEntry> readContainers(FriendlyByteBuf buf) {
        int size = cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(buf.readVarInt(), 512);
        List<ContainerEntry> values = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            values.add(new ContainerEntry(buf.readLong(), buf.readUtf(256), buf.readUtf(256),
                buf.readUtf(256), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readVarInt(),
                buf.readUtf(256), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean(), buf.readUtf(256)));
        }
        return values;
    }

    private static Map<Long, CargoStructurePreviewSnapshot> readPreviews(FriendlyByteBuf buf) {
        int size = cn.or15.cargoverse.network.CargoGoodNetworkLimits.count(buf.readVarInt(), 512);
        Map<Long, CargoStructurePreviewSnapshot> values = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) values.put(buf.readLong(), CargoStructurePreviewSnapshot.read(buf));
        return values;
    }

    public record SupplyEntry(String cargoGood, double current, double maximum, boolean unlocked,
                              double unitMass, int baseUnitPrice, double marketModifier,
                              String currencyName, String affixIdsRaw) {
        public SupplyEntry {
            cargoGood = cargoGood == null ? "none" : cargoGood;
            current = Math.max(0.0D, current);
            maximum = Math.max(0.0D, maximum);
            unitMass = finite(unitMass);
            baseUnitPrice = Math.max(0, baseUnitPrice);
            marketModifier = finite(marketModifier);
            currencyName = safe(currencyName);
            affixIdsRaw = safe(affixIdsRaw);
        }
        SupplyEntry withCurrent(double value) {
            return new SupplyEntry(cargoGood, value, maximum, unlocked, unitMass, baseUnitPrice,
                marketModifier, currencyName, affixIdsRaw);
        }
        public int totalPrice(int units, double integrityRatio) {
            double value = baseUnitPrice * (double) Math.max(0, units) * marketModifier
                * Math.max(0.0D, Math.min(1.0D, integrityRatio));
            return !Double.isFinite(value) || value <= 0.0D ? 0
                : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
        }
    }

    public record ContainerEntry(long shipId, String containerDefinitionId, String title, String cargoGood,
                                 int amount, double integrity, double maxIntegrity, int payout,
                                 String currencyName, int capacity, double emptyMass, double totalMass,
                                 double durability, double maxDurability, double unitMass,
                                 double distance, boolean eligible, String reason) {
        public ContainerEntry {
            containerDefinitionId = safe(containerDefinitionId);
            title = safe(title);
            cargoGood = safe(cargoGood);
            amount = Math.max(0, amount);
            integrity = Math.max(0.0D, integrity);
            maxIntegrity = Math.max(0.0D, maxIntegrity);
            payout = Math.max(0, payout);
            currencyName = safe(currencyName);
            capacity = Math.max(0, capacity);
            emptyMass = finite(emptyMass); totalMass = finite(totalMass);
            durability = finite(durability); maxDurability = finite(maxDurability); unitMass = finite(unitMass);
            distance = Math.max(0.0D, distance);
            reason = safe(reason);
        }
        public double integrityRatio() { return maxIntegrity <= 0.0D ? 1.0D : Math.min(1.0D, integrity / maxIntegrity); }
        ContainerEntry afterUnload(int unloadedUnits) {
            int next = Math.max(0, amount - Math.max(0, unloadedUnits));
            return new ContainerEntry(shipId, containerDefinitionId, title, next <= 0 ? "none" : cargoGood,
                next, next <= 0 ? 0 : integrity, next <= 0 ? 0 : maxIntegrity, 0,
                next <= 0 ? "" : currencyName, capacity, emptyMass,
                Math.max(emptyMass, totalMass - Math.max(0, unloadedUnits) * unitMass), durability,
                maxDurability, next <= 0 ? 0 : unitMass, distance, next > 0,
                next > 0 ? "" : "screen.cargoverse.cargo_handling_terminal.reason.empty");
        }
        private static String safe(String value) { return value == null ? "" : value.trim(); }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
    private static double finite(double value) { return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D; }
}
