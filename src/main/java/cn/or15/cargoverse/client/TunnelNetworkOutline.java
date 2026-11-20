package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.item.LogisticsTunnelEntranceItem;
import cn.or15.cargoverse.registry.ModItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Marks nearby entrances whose synchronized frequency matches a held entrance item. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class TunnelNetworkOutline {
    private static final int RANGE = 64;
    private static final int SCAN_INTERVAL = 10;
    private static final Set<LogisticsTunnelEntranceBlockEntity> shown = new HashSet<>();
    private static final Set<LogisticsTunnelEntranceBlockEntity> refreshed = new HashSet<>();
    private static List<LogisticsTunnelEntranceBlockEntity> nearby = List.of();
    private static ClientLevel scannedLevel;
    private static int scannedChunkX, scannedChunkZ;
    private static long scannedAt;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        var main = player == null ? null : heldFrequency(player.getMainHandItem());
        var off = player == null ? null : heldFrequency(player.getOffhandItem());
        if (level == null || player == null || (main == null && off == null)) {
            clear();
            return;
        }

        if (scannedLevel != level) clear();
        var viewer = player.blockPosition();
        refreshNearby(level, viewer);
        var outliner = Outliner.getInstance();
        int color = level.getGameTime() % 16 < 8 ? 0x708DAD : 0x90ADCD;
        for (var entrance : nearby) {
            var pos = entrance.getBlockPos();
            var frequency = entrance.networkId();
            if (entrance.isRemoved() || (!frequency.equals(main) && !frequency.equals(off))
                || !pos.closerThan(viewer, RANGE) || !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;

            outliner.showAABB(entrance, new AABB(pos).inflate(0.01), 2)
                .lineWidth(1 / 32f).disableLineNormals().colored(color);
            refreshed.add(entrance);
        }
        for (var entrance : shown) {
            if (!refreshed.contains(entrance)) outliner.remove(entrance);
        }
        shown.clear();
        shown.addAll(refreshed);
        refreshed.clear();
    }

    private static UUID heldFrequency(ItemStack stack) {
        return stack.is(ModItems.LOGISTICS_TUNNEL_ENTRANCE.get())
            ? LogisticsTunnelEntranceItem.frequency(stack) : null;
    }

    private static void refreshNearby(ClientLevel level, BlockPos viewer) {
        int chunkX = viewer.getX() >> 4;
        int chunkZ = viewer.getZ() >> 4;
        long now = level.getGameTime();
        if (scannedLevel == level && chunkX == scannedChunkX && chunkZ == scannedChunkZ
            && now >= scannedAt && now - scannedAt < SCAN_INTERVAL) return;

        var entrances = new ArrayList<LogisticsTunnelEntranceBlockEntity>();
        int chunkRadius = (RANGE + 15) / 16;
        for (int x = chunkX - chunkRadius; x <= chunkX + chunkRadius; x++) {
            for (int z = chunkZ - chunkRadius; z <= chunkZ + chunkRadius; z++) {
                var chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof LogisticsTunnelEntranceBlockEntity entrance) entrances.add(entrance);
                }
            }
        }
        nearby = entrances;
        scannedLevel = level;
        scannedChunkX = chunkX;
        scannedChunkZ = chunkZ;
        scannedAt = now;
    }

    private static void clear() {
        if (!shown.isEmpty()) shown.forEach(Outliner.getInstance()::remove);
        shown.clear();
        nearby = List.of();
        scannedLevel = null;
    }

    private TunnelNetworkOutline() {}
}
