package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registration.RegistrationPointResolver;
import cn.or15.cargoverse.registration.PlayerLicenseCancellationService;
import cn.or15.cargoverse.registration.PlayerRegistrationService;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileRadarData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import cn.or15.cargoverse.block.LicenseRegistrationTerminalPlaceholderBlock;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/** Registration contract is selected by the bound trade point; registration grants the manufacturer's printed starter blueprint. */
public final class LicenseRegistrationTerminalBlockEntity extends BlockEntity
    implements TradePointInstanceBindingTarget, WorldUiController {
    private static final int DISPLAY_REFRESH_INTERVAL = 20;
    public static final int TOP_LEVEL_FUNCTION_COUNT = 2;
    public static final int REGISTER_FUNCTION = 0;
    public static final int REGISTER_AGREEMENT_PAGE_COUNT = 9;
    public static final int REGISTER_DUPLICATE_PAGE_COUNT = 5;
    public static final int UNREGISTER_FUNCTION = 1;
    public static final int UNREGISTER_AGREEMENT_PAGE_COUNT = 5;
    private String tradePointId = "";
    private String terminalDisplayName = "";
    private ResourceLocation creativeManufacturer;
    private int selectedTopLevelFunction;
    private boolean insideSelectedFunction;
    private int functionPage;
    private RegistrationFlowState registrationState =
        RegistrationFlowState.AGREEMENT;
    private String registrationLicenseType = "";
    private String registrationIssuingAuthority = "";
    private boolean cancellationComplete;
    private long uiRevision;

    public LicenseRegistrationTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LICENSE_REGISTRATION_TERMINAL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  LicenseRegistrationTerminalBlockEntity terminal) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % DISPLAY_REFRESH_INTERVAL != 0L) return;
        terminal.refreshDisplay();
    }

    public String getTradePointId() { return tradePointId; }
    public boolean creativeOnly() {
        return getBlockState().getBlock() instanceof LicenseRegistrationTerminalPlaceholderBlock block
            && block.creativeOnly();
    }
    public boolean tradePointBound() { return !creativeOnly() && !tradePointId.isBlank(); }
    public String terminalDisplayName() { return terminalDisplayName; }
    public int selectedTopLevelFunction() { return selectedTopLevelFunction; }
    public boolean insideSelectedFunction() { return insideSelectedFunction; }
    public int functionPage() { return functionPage; }
    public boolean registrationAlreadyRegistered() {
        return registrationState == RegistrationFlowState.DUPLICATE;
    }
    public boolean registrationComplete() {
        return registrationState == RegistrationFlowState.COMPLETED;
    }
    public String registrationLicenseType() { return registrationLicenseType; }
    public String registrationIssuingAuthority() { return registrationIssuingAuthority; }
    public boolean cancellationComplete() { return cancellationComplete; }
    public long uiRevision() { return uiRevision; }

    public boolean changeTopLevelFunction(ServerPlayer player, int delta) {
        if (creativeOnly()) return player.isCreative() && changeCreativeManufacturer(delta);
        if (!tradePointBound() || delta == 0 || cancellationComplete
            || registrationComplete()) return false;
        if (insideSelectedFunction) {
            int pageCount;
            if (selectedTopLevelFunction == REGISTER_FUNCTION
                && !registrationAlreadyRegistered()) {
                pageCount = REGISTER_AGREEMENT_PAGE_COUNT;
            } else if (selectedTopLevelFunction == UNREGISTER_FUNCTION) {
                pageCount = UNREGISTER_AGREEMENT_PAGE_COUNT;
            } else {
                return false;
            }
            int nextPage = functionPage + Integer.signum(delta);
            if (nextPage < 0 || nextPage >= pageCount) return false;
            functionPage = nextPage;
            markWorldUiChanged();
            return true;
        }
        int next = Math.floorMod(selectedTopLevelFunction + delta,
            TOP_LEVEL_FUNCTION_COUNT);
        if (next == selectedTopLevelFunction) return false;
        selectedTopLevelFunction = next;
        markWorldUiChanged();
        return true;
    }

    public boolean enterSelectedFunction(ServerPlayer player) {
        if (creativeOnly()) {
            if (player.isCreative() && creativeManufacturer == null) changeCreativeManufacturer(0);
            player.displayClientMessage(PlayerRegistrationService.registerCreative(player, creativeManufacturer), false);
            return player.isCreative();
        }
        if (!tradePointBound()) return false;
        if (!insideSelectedFunction) {
            insideSelectedFunction = true;
            functionPage = 0;
            cancellationComplete = false;
            registrationState = RegistrationFlowState.AGREEMENT;
            if (selectedTopLevelFunction == REGISTER_FUNCTION) {
                captureRegistrationState(player);
            } else {
                clearRegistrationState();
            }
            markWorldUiChanged();
            return true;
        }
        if (selectedTopLevelFunction == REGISTER_FUNCTION) {
            return confirmRegistration(player);
        }
        if (selectedTopLevelFunction != UNREGISTER_FUNCTION
            || cancellationComplete
            || functionPage != UNREGISTER_AGREEMENT_PAGE_COUNT - 1) {
            return false;
        }
        if (!PlayerLicenseCancellationService.cancel(player)) return false;
        cancellationComplete = true;
        markWorldUiChanged();
        return true;
    }

    public boolean returnToTopLevel() {
        if (!tradePointBound() || !insideSelectedFunction) return false;
        insideSelectedFunction = false;
        functionPage = 0;
        cancellationComplete = false;
        clearRegistrationState();
        markWorldUiChanged();
        return true;
    }
    @Override public void bindTradePointInstance(String id) {
        if (creativeOnly()) return;
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(this.tradePointId)) return;
        this.tradePointId = normalized;
        insideSelectedFunction = false;
        selectedTopLevelFunction = 0;
        functionPage = 0;
        cancellationComplete = false;
        clearRegistrationState();
        setChanged();
        refreshDisplay(true);
    }

    @Override public String boundTradePointInstanceId() {
        return tradePointBound() ? TradePointIds.normalize(this.tradePointId) : "";
    }

    @Override public boolean isWorldUiStructureValid() {
        return level != null && LicenseRegistrationTerminalPlaceholderBlock.isComplete(
            level, worldPosition, getBlockState());
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        var state = getBlockState();
        var facing = state.hasProperty(LicenseRegistrationTerminalPlaceholderBlock.FACING)
            ? state.getValue(LicenseRegistrationTerminalPlaceholderBlock.FACING)
            : net.minecraft.core.Direction.NORTH;
        return WorldUiTargetCache.snapshot(this,
            LicenseRegistrationTerminalWorldUi.DEFINITION_ID, uiRevision, 0,
            () -> LicenseRegistrationTerminalSurfaces.create(worldPosition, facing, creativeOnly()));
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!creativeOnly()) TradePointTerminalBindingService.trackLoaded(this);
        refreshDisplay();
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", tradePointId);
        tag.putString("UiTerminalDisplayName", terminalDisplayName);
        if (creativeManufacturer != null) tag.putString("CreativeManufacturer", creativeManufacturer.toString());
        tag.putInt("UiSelectedTopLevelFunction", selectedTopLevelFunction);
        tag.putBoolean("UiInsideSelectedFunction", insideSelectedFunction);
        tag.putInt("UiFunctionPage", functionPage);
        tag.putInt("UiRegistrationState", registrationState.ordinal());
        tag.putString("UiRegistrationLicenseType", registrationLicenseType);
        tag.putString("UiRegistrationIssuingAuthority", registrationIssuingAuthority);
        tag.putBoolean("UiCancellationComplete", cancellationComplete);
        tag.putLong("UiRevision", uiRevision);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        terminalDisplayName = normalizeDisplayName(tag.getString("UiTerminalDisplayName"));
        creativeManufacturer = tag.contains("CreativeManufacturer")
            ? ResourceLocation.tryParse(tag.getString("CreativeManufacturer")) : null;
        selectedTopLevelFunction = Math.floorMod(
            tag.getInt("UiSelectedTopLevelFunction"), TOP_LEVEL_FUNCTION_COUNT);
        insideSelectedFunction = tag.getBoolean("UiInsideSelectedFunction");
        registrationState = registrationState(tag.getInt("UiRegistrationState"));
        registrationLicenseType = normalizeDisplayName(tag.getString("UiRegistrationLicenseType"));
        registrationIssuingAuthority = normalizeDisplayName(tag.getString("UiRegistrationIssuingAuthority"));
        int maximumPage = selectedTopLevelFunction == REGISTER_FUNCTION
            ? (registrationAlreadyRegistered() ? REGISTER_DUPLICATE_PAGE_COUNT
                : REGISTER_AGREEMENT_PAGE_COUNT) - 1
            : UNREGISTER_AGREEMENT_PAGE_COUNT - 1;
        functionPage = Math.max(0, Math.min(maximumPage,
            tag.getInt("UiFunctionPage")));
        cancellationComplete = tag.getBoolean("UiCancellationComplete");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshDisplay() {
        refreshDisplay(false);
    }

    private void refreshDisplay(boolean force) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (creativeOnly()) {
            changeCreativeManufacturer(0);
            return;
        }
        String next = RegistrationPointResolver.resolve(serverLevel, tradePointId)
            .map(resolved -> resolved.manufacturer().displayName().toComponent().getString()).orElse("");
        next = normalizeDisplayName(next);
        if (!force && next.equals(terminalDisplayName)) return;
        terminalDisplayName = next;
        markWorldUiChanged();
    }

    private boolean changeCreativeManufacturer(int delta) {
        var choices = PlayerRegistrationService.creativeOptions();
        int current = 0;
        while (current < choices.size()
            && !choices.get(current).manufacturer().id().equals(creativeManufacturer)) {
            current++;
        }
        var manufacturer = choices.isEmpty() ? null : choices.get(
            current == choices.size() ? 0 : Math.floorMod(current + delta, choices.size())).manufacturer();
        var next = manufacturer == null ? null : manufacturer.id();
        String name = manufacturer == null ? "" : normalizeDisplayName(
            manufacturer.displayName().toComponent().getString());
        if (Objects.equals(next, creativeManufacturer) && name.equals(terminalDisplayName)) return false;
        creativeManufacturer = next;
        terminalDisplayName = name;
        markWorldUiChanged();
        return true;
    }

    private void markWorldUiChanged() {
        uiRevision++;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private void captureRegistrationState(ServerPlayer player) {
        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        registrationState = profiles.isRegistered(player.getUUID())
            ? RegistrationFlowState.DUPLICATE
            : RegistrationFlowState.AGREEMENT;
        registrationLicenseType = "";
        registrationIssuingAuthority = "";
        if (!registrationAlreadyRegistered()) return;
        captureRegistrationIdentity(player);
    }

    private void captureRegistrationIdentity(ServerPlayer player) {
        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        var profile = profiles.view(player.getUUID(), player.getGameProfile().getName(),
            "", 0.0D, 0, PlayerShippingProfileRadarData.EMPTY);
        registrationLicenseType = normalizeDisplayName(profile.licenseType());
        registrationIssuingAuthority = CargoDataReloadListener.INSTANCE.get()
            .manufacturer(profiles.licenseManufacturer(player.getUUID()))
            .map(manufacturer -> normalizeDisplayName(
                manufacturer.displayName().toComponent().getString()))
            .orElse("");
    }

    private boolean confirmRegistration(ServerPlayer player) {
        if (registrationComplete()) return false;
        int finalPage = (registrationAlreadyRegistered()
            ? REGISTER_DUPLICATE_PAGE_COUNT : REGISTER_AGREEMENT_PAGE_COUNT) - 1;
        if (registrationAlreadyRegistered() && functionPage < finalPage) {
            functionPage++;
            markWorldUiChanged();
            return true;
        }
        if (registrationAlreadyRegistered() || functionPage != finalPage) return false;
        player.displayClientMessage(PlayerRegistrationService.register(player, this), false);
        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        if (!profiles.isRegistered(player.getUUID())) return false;
        registrationState = RegistrationFlowState.COMPLETED;
        captureRegistrationIdentity(player);
        markWorldUiChanged();
        return true;
    }

    private void clearRegistrationState() {
        registrationState = RegistrationFlowState.AGREEMENT;
        registrationLicenseType = "";
        registrationIssuingAuthority = "";
    }

    private static String normalizeDisplayName(String value) {
        String text = value == null ? "" : value.trim();
        return text.length() <= 64 ? text : text.substring(0, 64);
    }

    private static RegistrationFlowState registrationState(int ordinal) {
        var values = RegistrationFlowState.values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }

    private enum RegistrationFlowState { AGREEMENT, DUPLICATE, COMPLETED }
}
