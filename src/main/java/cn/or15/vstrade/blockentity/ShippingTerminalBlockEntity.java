package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.menu.ShippingTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoShippingLicenseSavedData;
import cn.or15.vstrade.trade.PlayerShippingStatsSavedData;
import cn.or15.vstrade.trade.ShippingStatsConfig;
import cn.or15.vstrade.trade.ShippingStatsConfigReloadListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShippingTerminalBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    public ShippingTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHIPPING_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        Snapshot snapshot = buildSnapshot(level, player);
        player.openMenu(this, buf -> ShippingTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            snapshot.entries(),
            snapshot.previews(),
            snapshot.licenseProgress(),
            snapshot.shippingStats(),
            snapshot.shippingStatsConfig()
        ));
    }

    private Snapshot buildSnapshot(ServerLevel level, ServerPlayer player) {
        CargoRuntimeSavedData runtime = CargoRuntimeSavedData.get(level);
        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(level);
        List<ShippingTerminalMenu.CargoEntry> entries = new ArrayList<>();
        Map<String, CargoStructurePreviewSnapshot> previews = new LinkedHashMap<>();
        int score = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        long activeSinceTick = 0L;

        for (CargoRuntimeSavedData.Entry runtimeEntry : runtime.allEntries()) {
            if (!player.getUUID().equals(runtimeEntry.ownerId())) {
                continue;
            }
            if (runtimeEntry.shipId() <= 0L) {
                continue;
            }

            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(runtimeEntry.cargoDefinitionId());
            CargoBoxSavedData.CargoBoxEntry boxEntry = cargoBoxes == null ? null : cargoBoxes.get(runtimeEntry.shipId());
            CargoStructurePreviewSnapshot preview = definition == null
                ? CargoStructurePreviewSnapshot.EMPTY
                : previews.computeIfAbsent(definition.id().toString(), ignored -> CargoStructurePreviewSnapshot.read(level, definition));
            CargoDisplayInfo info = CargoDisplayInfo.fromInstance(level, runtimeEntry.shipId(), boxEntry, runtimeEntry);
            if (!runtimeEntry.isInvalid()) {
                long spawnTime = Math.max(0L, runtimeEntry.spawnGameTime());
                activeSinceTick = activeSinceTick <= 0L ? spawnTime : Math.min(activeSinceTick, spawnTime);
            }

            entries.add(new ShippingTerminalMenu.CargoEntry(
                info.cargoBoxId(),
                info.cargoDefinitionId(),
                info.title(),
                info.cargoType(),
                info.cargoLevel(),
                info.status(),
                info.integrity(),
                info.maxIntegrity(),
                info.integrityRatio(),
                info.purchaseCurrencyId(),
                info.purchasePrice(),
                info.licenseExperience(),
                info.spawnGameTime(),
                info.mass(),
                runtimeEntry.snapshot()
            ));
        }

        ShippingStatsConfig shippingStatsConfig = ShippingStatsConfigReloadListener.INSTANCE.get();
        PlayerShippingStatsSavedData.Snapshot shippingStats = PlayerShippingStatsSavedData.get(level)
            .syncAndSnapshot(player.getUUID(), level.getGameTime(), activeSinceTick);
        return new Snapshot(List.copyOf(entries), Map.copyOf(previews), CargoShippingLicense.progress(score), shippingStats, shippingStatsConfig);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.shipping_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShippingTerminalMenu(containerId, inventory, this.worldPosition);
    }

    private record Snapshot(
        List<ShippingTerminalMenu.CargoEntry> entries,
        Map<String, CargoStructurePreviewSnapshot> previews,
        CargoShippingLicense.Progress licenseProgress,
        PlayerShippingStatsSavedData.Snapshot shippingStats,
        ShippingStatsConfig shippingStatsConfig
    ) {
    }
}
