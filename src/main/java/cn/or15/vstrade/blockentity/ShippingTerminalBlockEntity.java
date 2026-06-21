package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoOwnerNameResolver;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.menu.ShippingTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.trade.CargoShippingLicense;
import cn.or15.vstrade.trade.CargoShippingLicenseSavedData;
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
            snapshot.licenseProgress()
        ));
    }

    private Snapshot buildSnapshot(ServerLevel level, ServerPlayer player) {
        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(level);
        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(level);
        List<ShippingTerminalMenu.CargoEntry> entries = new ArrayList<>();
        Map<String, CargoStructurePreviewSnapshot> previews = new LinkedHashMap<>();
        int score = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());

        for (ShipTaskRuntimeSavedData.Entry runtimeEntry : runtime.allEntries()) {
            if (!player.getUUID().equals(runtimeEntry.teamId())) {
                continue;
            }
            if (runtimeEntry.shipId() <= 0L) {
                continue;
            }

            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(runtimeEntry.cargoDefinitionId());
            CargoBoxSavedData.CargoBoxEntry boxEntry = cargoBoxes == null ? null : cargoBoxes.get(runtimeEntry.shipId());
            String cargoLevel = !runtimeEntry.cargoLevel().isBlank()
                ? runtimeEntry.cargoLevel()
                : definition == null ? "M" : definition.cargoLevel();
            String title = definition == null || definition.displayName().isBlank()
                ? runtimeEntry.spawnedCargoName()
                : definition.displayName();
            if (title == null || title.isBlank()) {
                title = runtimeEntry.cargoDefinitionId();
            }
            double integrityRatio = runtimeEntry.integrityRatio();
            String status = runtimeEntry.isInvalid() ? "invalid" : "active";
            String cargoType = definition == null ? "" : definition.cargoType();
            int purchasePrice = boxEntry == null ? 0 : boxEntry.purchasePrice();
            String purchaseCurrencyId = boxEntry == null ? "" : boxEntry.purchaseCurrencyId();
            String ownerId = boxEntry == null ? runtimeEntry.teamId().toString() : boxEntry.ownerTeamId();

            entries.add(new ShippingTerminalMenu.CargoEntry(
                runtimeEntry.shipId(),
                runtimeEntry.cargoDefinitionId(),
                title,
                CargoOwnerNameResolver.resolve(level, ownerId),
                cargoType,
                cargoLevel,
                status,
                runtimeEntry.integrity(),
                runtimeEntry.maxIntegrity(),
                integrityRatio,
                purchaseCurrencyId,
                purchasePrice,
                definition == null ? 0 : definition.licenseExperience(),
                runtimeEntry.spawnGameTime()
            ));
            if (definition != null && !previews.containsKey(definition.id().toString())) {
                previews.put(definition.id().toString(), CargoStructurePreviewSnapshot.read(level, definition));
            }
        }

        return new Snapshot(List.copyOf(entries), Map.copyOf(previews), CargoShippingLicense.progress(score));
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
        CargoShippingLicense.Progress licenseProgress
    ) {
    }
}
