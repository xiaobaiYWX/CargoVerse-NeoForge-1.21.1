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
    private final String sellTypeMultipliersRaw;
    private final String marketId;
    private final String taskIdsRaw;
    private final int displayCount;
    private final String weightsRaw;
    private final int spawnOffsetX;
    private final int spawnOffsetY;
    private final int spawnOffsetZ;
    private final Map<Long, String> salePreviewSubtitles;

    public CargoSpawnerMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(
            containerId,
            inventory,
            buf.readBlockPos(),
            buf.readUtf(512),
            buf.readUtf(64),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            readSubtitleMap(buf)
        );
    }

    public CargoSpawnerMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        this(containerId, inventory, blockPos, "", "", "", 3, "", 0, 0, 0, Map.of());
    }

    public CargoSpawnerMenu(int containerId,
                            Inventory inventory,
                            BlockPos blockPos,
                            String sellTypeMultipliersRaw,
                            String marketId,
                            String taskIdsRaw,
                            int displayCount,
                            String weightsRaw,
                            int spawnOffsetX,
                            int spawnOffsetY,
                            int spawnOffsetZ,
                            Map<Long, String> salePreviewSubtitles) {
        super(ModMenus.CARGO_SPAWNER.get(), containerId);
        this.blockPos = blockPos;
        this.sellTypeMultipliersRaw = sellTypeMultipliersRaw == null ? "" : sellTypeMultipliersRaw;
        this.marketId = marketId == null ? "" : marketId;
        this.taskIdsRaw = taskIdsRaw == null ? "" : taskIdsRaw;
        this.displayCount = Math.max(1, Math.min(16, displayCount));
        this.weightsRaw = weightsRaw == null ? "" : weightsRaw;
        this.spawnOffsetX = Mth.clamp(spawnOffsetX, -64, 64);
        this.spawnOffsetY = Mth.clamp(spawnOffsetY, -64, 64);
        this.spawnOffsetZ = Mth.clamp(spawnOffsetZ, -64, 64);
        this.salePreviewSubtitles = salePreviewSubtitles == null ? Map.of() : Map.copyOf(salePreviewSubtitles);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public String getSellTypeMultipliersRaw() {
        return sellTypeMultipliersRaw;
    }

    public String getMarketId() {
        return marketId;
    }

    public String getTaskIdsRaw() {
        return taskIdsRaw;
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

    public String getSalePreviewSubtitle(long taskId) {
        return this.salePreviewSubtitles.getOrDefault(taskId, "");
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    public static void writeSubtitleMap(FriendlyByteBuf buf, Map<Long, String> subtitles) {
        Map<Long, String> safe = subtitles == null ? Map.of() : subtitles;
        buf.writeVarInt(safe.size());
        for (Map.Entry<Long, String> entry : safe.entrySet()) {
            buf.writeLong(entry.getKey() == null ? -1L : entry.getKey());
            buf.writeUtf(entry.getValue() == null ? "" : entry.getValue(), 512);
        }
    }

    private static Map<Long, String> readSubtitleMap(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        Map<Long, String> out = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            long taskId = buf.readLong();
            String subtitle = buf.readUtf(512);
            if (taskId > 0L) {
                out.put(taskId, subtitle == null ? "" : subtitle);
            }
        }
        return out;
    }
}
