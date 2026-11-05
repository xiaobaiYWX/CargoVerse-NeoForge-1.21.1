package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.manufacturing.CargoManufacturingDisplayService;
import cn.or15.cargoverse.manufacturing.CargoManufacturingOfferService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.currency.CurrencyService;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Containers;
import java.util.List;

/** Trade-point blueprint catalog, public fuser slot and synchronized instruments. */
public final class CargoManufacturingPlatformBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String tradePointId = "";
    private int selectedRecipe;
    private ItemStack blueprint = ItemStack.EMPTY;
    private long uiRevision;
    private CargoManufacturingPlatformDisplaySnapshot display =
        CargoManufacturingPlatformDisplaySnapshot.EMPTY;

    public CargoManufacturingPlatformBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_MANUFACTURING_PLATFORM.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CargoManufacturingPlatformBlockEntity platform) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        platform.refreshDisplay();
    }

    @Override
    public void bindTradePointInstance(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.equals(this.tradePointId)) return;
        this.tradePointId = normalized;
        resetSelection();
        refreshDisplay();
        markUpdated();
    }

    @Override public String boundTradePointInstanceId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public String getTradePointId() { return this.tradePointId; }
    public CargoManufacturingPlatformDisplaySnapshot display() { return display; }
    public long uiRevision() { return uiRevision; }
    public boolean isBound() { return !this.tradePointId.isBlank(); }





    public boolean changeRecipe(int delta) {
        if (delta == 0 || !(level instanceof ServerLevel serverLevel)) return false;
        List<CargoManufacturingOfferService.Offer> offers =
            CargoManufacturingOfferService.catalog(serverLevel,
                this.tradePointId).offers();
        if (offers.size() <= 1) return false;
        selectedRecipe = Math.floorMod(selectedRecipe + Integer.signum(delta),
            offers.size());
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    /** Shared fuser slot: there is deliberately no owner attached to this carrier. */
    public ItemStack blueprint() { return blueprint.copy(); }

    public boolean interactFuser(ServerPlayer player) {
        if (player == null || player.isSpectator() || !(level instanceof ServerLevel)
            || !isWorldUiStructureValid()) return false;
        if (!blueprint.isEmpty()) {
            var taken = blueprint;
            blueprint = ItemStack.EMPTY;
            if (!player.getInventory().add(taken)) player.drop(taken, false);
        } else {
            // World UI dispatch is hand-independent; prefer the main hand, then the off hand.
            var held = player.getMainHandItem();
            if (!CargoBlueprints.isBlank(held)) held = player.getOffhandItem();
            if (!CargoBlueprints.isBlank(held)) return false;
            blueprint = held.split(1);
        }
        player.getInventory().setChanged();
        markUpdated();
        return true;
    }

    public void dropBlueprint() {
        if (level == null || level.isClientSide || blueprint.isEmpty()) return;
        var dropped = blueprint;
        blueprint = ItemStack.EMPTY;
        Containers.dropItemStack(level, worldPosition.getX()+0.5,
            worldPosition.getY()+0.8, worldPosition.getZ()+0.5, dropped);
        setChanged();
    }

    public boolean makeSelected(ServerPlayer player) {
        if (player == null || player.isSpectator() || !(level instanceof ServerLevel serverLevel)
            || !isWorldUiStructureValid()) return false;
        if (!CargoBlueprints.isBlank(blueprint)) {
            tell(player, "message.cargoverse.blueprint_printer.insert_blank");
            return false;
        }
        var catalog = CargoManufacturingOfferService.catalog(serverLevel, tradePointId);
        if (catalog.offers().isEmpty()) return false;
        var offer = catalog.offers().get(Math.min(selectedRecipe, catalog.offers().size()-1));
        var recipe = CargoDataReloadListener.INSTANCE.get()
            .manufacturingForContainer(offer.container().container().id()).orElse(null);
        if (recipe == null) return false;
        if (catalog.prosperityLevel() < offer.requiredProsperityLevel()) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.cargo_manufacturing_platform.prosperity_locked", offer.requiredProsperityLevel()), true);
            return false;
        }
        if (!player.isCreative()) {
            if (!PlayerShippingProfileSavedData.get(serverLevel).isRegistered(player.getUUID())) {
                tell(player,"message.cargoverse.cargo_manufacturing_platform.license_required");
                return false;
            }
            String license = CargoShippingLicense.progress(
                CargoShippingLicenseSavedData.get(serverLevel).getExperience(player.getUUID())).currentLevel();
            if (!CargoShippingLicense.canPurchase(license, offer.recipe().requiredLicenseLevel())) {
                player.displayClientMessage(Component.translatable("message.cargoverse.purchase.license_locked",offer.recipe().requiredLicenseLevel(),license),true);
                return false;
            }
        }
        var written = CargoBlueprints.create(recipe.id().toString());
        var payment = CurrencyService.take(player,offer.currencyId(),offer.price());
        if (!payment.success()) {
            player.displayClientMessage(Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment",
                offer.price()+CurrencyService.displayAbbreviation(offer.currencyId())),true);
            return false;
        }
        blueprint = written;
        payment.receipt().complete();
        markUpdated();
        tell(player,"message.cargoverse.blueprint_printer.printed");
        return true;
    }

    private static void tell(ServerPlayer player,String key) {
        player.displayClientMessage(Component.translatable(key),true);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) refreshDisplay();
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return level != null && CargoManufacturingPlatformBlock.isComplete(
            level, worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        return WorldUiTargetCache.snapshot(this,
            CargoManufacturingPlatformWorldUi.DEFINITION_ID, uiRevision, 0,
            () -> CargoManufacturingPlatformSurfaces.create(worldPosition,
                getBlockState().getValue(CargoManufacturingPlatformBlock.FACING)));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("TradePointId", this.tradePointId);
        tag.putInt("SelectedRecipe", selectedRecipe);
        if (!blueprint.isEmpty()) tag.put("Blueprint", blueprint.save(registries));
        tag.putLong("UiRevision", uiRevision);
        tag.put("ManufacturingDisplay", display.write());
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        selectedRecipe = Math.max(0, tag.getInt("SelectedRecipe"));
        blueprint = ItemStack.parseOptional(registries, tag.getCompound("Blueprint"));
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        display = tag.contains("ManufacturingDisplay", Tag.TAG_COMPOUND)
            ? CargoManufacturingPlatformDisplaySnapshot.read(
                tag.getCompound("ManufacturingDisplay"))
            : CargoManufacturingPlatformDisplaySnapshot.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private void resetSelection() {
        selectedRecipe = 0;
    }

    private void refreshDisplay() {
        if (!(level instanceof ServerLevel serverLevel) || !isBound()) {
            updateDisplay(CargoManufacturingPlatformDisplaySnapshot.EMPTY);
            return;
        }
        var catalog = CargoManufacturingOfferService.catalog(serverLevel,
            this.tradePointId);
        List<CargoManufacturingOfferService.Offer> offers = catalog.offers();
        if (offers.isEmpty()) {
            updateDisplay(CargoManufacturingPlatformDisplaySnapshot.EMPTY);
            return;
        }
        selectedRecipe = Math.min(selectedRecipe, offers.size() - 1);
        updateDisplay(CargoManufacturingDisplayService.project(serverLevel,
            offers.get(selectedRecipe), selectedRecipe, offers.size()));
    }

    private void updateDisplay(CargoManufacturingPlatformDisplaySnapshot next) {
        if (next.equals(display)) return;
        display = next;
        uiRevision++;
        markUpdated();
    }

    public Component getDisplayName() {
        return Component.translatable(
            "block.cargoverse.cargo_manufacturing_platform");
    }
}
