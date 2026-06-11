package cn.or15.vstrade.forge;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.cargo.CargoAffixTicker;
import cn.or15.vstrade.connector.ConnectorLevelRegistry;
import cn.or15.vstrade.ship.ShipMetadataSavedData;
import cn.or15.vstrade.vs.VsJsApi;
import cn.or15.vstrade.vs.VsQueryCache;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LeverBlock;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.TickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import org.valkyrienskies.core.api.ships.Ship;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class VsBridgeForgeEvents {
    private static final VsJsApi VS = new VsJsApi();

    private VsBridgeForgeEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            VsQueryCache.advanceTick();
            CargoAffixTicker.tick(event.getServer());
            for (ServerLevel level : event.getServer().getAllLevels()) {
                ConnectorLevelRegistry.tick(level);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getPlayer() == null) {
            return;
        }

        Ship ship = VS.getShipManagingBlock(level, event.getPos());
        if (ship == null) {
            return;
        }

        ShipMetadataSavedData metadata = ShipMetadataSavedData.get(level);
        ShipMetadataSavedData.ShipMetadataEntry entry = metadata == null ? null : metadata.get(ship.getId());
        if (entry == null) {
            return;
        }

        if (entry.runtimeId() == null || entry.runtimeId().isBlank()) {
            return;
        }

        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Component.literal("任务货柜不可被破坏"), true);
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }

        Ship ship = VS.getShipManagingBlock(level, event.getPos());
        if (ship == null) {
            return;
        }

        ShipMetadataSavedData metadata = ShipMetadataSavedData.get(level);
        ShipMetadataSavedData.ShipMetadataEntry entry = metadata == null ? null : metadata.get(ship.getId());
        if (entry == null) {
            return;
        }

        if (entry.runtimeId() == null || entry.runtimeId().isBlank()) {
            return;
        }

        event.setCanceled(true);
        player.displayClientMessage(Component.literal("任务货柜不可添加方块"), true);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getEntity() == null) {
            return;
        }

        var clickedBlock = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (clickedBlock instanceof LeverBlock) {
            return;
        }

        Ship ship = VS.getShipManagingBlock(level, event.getPos());
        if (ship == null) {
            return;
        }

        ShipMetadataSavedData metadata = ShipMetadataSavedData.get(level);
        ShipMetadataSavedData.ShipMetadataEntry entry = metadata == null ? null : metadata.get(ship.getId());
        if (entry == null) {
            return;
        }

        if (entry.runtimeId() == null || entry.runtimeId().isBlank()) {
            return;
        }

        event.setUseBlock(net.neoforged.bus.api.Event.Result.DENY);
        event.setUseItem(net.neoforged.bus.api.Event.Result.DENY);
        event.setCanceled(true);
        event.getEntity().displayClientMessage(Component.literal("任务货柜不可交互"), true);
    }

}
