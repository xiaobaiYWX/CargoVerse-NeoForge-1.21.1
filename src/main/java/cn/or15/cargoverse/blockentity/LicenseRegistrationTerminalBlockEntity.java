package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.registration.RegistrationPointResolver;
import cn.or15.cargoverse.registration.PlayerLicenseCancellationService;
import cn.or15.cargoverse.registration.PlayerRegistrationService;
import cn.or15.cargoverse.registration.StarterContainerService;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileRadarData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Registration contract is selected by the bound trade point; equipment uses a spawn locator. */
public final class LicenseRegistrationTerminalBlockEntity extends BlockEntity
    implements TradePointInstanceBindingTarget, WorldUiController {
    private static final int DISPLAY_REFRESH_INTERVAL = 20;
    public static final int TOP_LEVEL_FUNCTION_COUNT = 3;
    public static final int REGISTER_FUNCTION = 0;
    public static final int REGISTER_AGREEMENT_PAGE_COUNT = 9;
    public static final int REGISTER_DUPLICATE_PAGE_COUNT = 5;
    public static final int UNREGISTER_FUNCTION = 1;
    public static final int UNREGISTER_AGREEMENT_PAGE_COUNT = 5;
    public static final int STARTER_CONTAINER_FUNCTION = 2;
    public static final int STARTER_CONTAINER_PAGE_COUNT = 3;
    private String tradePointId = "";
    private String spawnPointId = "";
    private String terminalDisplayName = "";
    private int selectedTopLevelFunction;
    private boolean insideSelectedFunction;
    private int functionPage;
    private RegistrationFlowState registrationState =
        RegistrationFlowState.AGREEMENT;
    private String registrationLicenseType = "";
    private String registrationIssuingAuthority = "";
    private boolean cancellationComplete;
    private StarterFlowState starterState = StarterFlowState.READY;
    private String starterContainerDisplayName = "";
    private int starterContainerCapacity;
    private double starterContainerEmptyMass;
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
    public String getSpawnPointId() { return spawnPointId; }
    public boolean tradePointBound() { return !tradePointId.isBlank(); }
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
    public boolean starterContainerUnregistered() {
        return starterState == StarterFlowState.UNREGISTERED;
    }
    public boolean starterContainerClaimed() {
        return starterState == StarterFlowState.CLAIMED;
    }
    public boolean starterContainerRejected() {
        return starterState == StarterFlowState.REJECTED;
    }
    public String starterContainerDisplayName() { return starterContainerDisplayName; }
    public int starterContainerCapacity() { return starterContainerCapacity; }
    public double starterContainerEmptyMass() { return starterContainerEmptyMass; }
    public long uiRevision() { return uiRevision; }

    public boolean changeTopLevelFunction(int delta) {
        if (!tradePointBound() || delta == 0 || cancellationComplete
            || registrationComplete() || starterContainerClaimed()
            || starterContainerRejected()) return false;
        if (insideSelectedFunction) {
            int pageCount;
            if (selectedTopLevelFunction == REGISTER_FUNCTION
                && !registrationAlreadyRegistered()) {
                pageCount = REGISTER_AGREEMENT_PAGE_COUNT;
            } else if (selectedTopLevelFunction == UNREGISTER_FUNCTION) {
                pageCount = UNREGISTER_AGREEMENT_PAGE_COUNT;
            } else if (selectedTopLevelFunction == STARTER_CONTAINER_FUNCTION
                && !starterContainerUnregistered()) {
                pageCount = STARTER_CONTAINER_PAGE_COUNT;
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
        if (!tradePointBound()) return false;
        if (!insideSelectedFunction) {
            insideSelectedFunction = true;
            functionPage = 0;
            cancellationComplete = false;
            registrationState = RegistrationFlowState.AGREEMENT;
            if (selectedTopLevelFunction == REGISTER_FUNCTION) {
                captureRegistrationState(player);
                clearStarterContainerState();
            } else if (selectedTopLevelFunction == STARTER_CONTAINER_FUNCTION) {
                clearRegistrationState();
                captureStarterContainerState(player);
            } else {
                clearRegistrationState();
                clearStarterContainerState();
            }
            markWorldUiChanged();
            return true;
        }
        if (selectedTopLevelFunction == REGISTER_FUNCTION) {
            return confirmRegistration(player);
        }
        if (selectedTopLevelFunction == STARTER_CONTAINER_FUNCTION) {
            return confirmStarterContainer(player);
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
        clearStarterContainerState();
        markWorldUiChanged();
        return true;
    }
    @Override public void bindTradePointInstance(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(this.tradePointId)) return;
        this.tradePointId = normalized;
        insideSelectedFunction = false;
        selectedTopLevelFunction = 0;
        functionPage = 0;
        cancellationComplete = false;
        clearRegistrationState();
        clearStarterContainerState();
        setChanged();
        refreshDisplay(true);
    }

    @Override public String boundTradePointInstanceId() {
        return TradePointIds.normalize(this.tradePointId);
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
            () -> LicenseRegistrationTerminalSurfaces.create(worldPosition, facing));
    }

    @Override public void onLoad() {
        super.onLoad();
        refreshDisplay();
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", tradePointId);
        tag.putString("SpawnPointId", spawnPointId);
        tag.putString("UiTerminalDisplayName", terminalDisplayName);
        tag.putInt("UiSelectedTopLevelFunction", selectedTopLevelFunction);
        tag.putBoolean("UiInsideSelectedFunction", insideSelectedFunction);
        tag.putInt("UiFunctionPage", functionPage);
        tag.putInt("UiRegistrationState", registrationState.ordinal());
        tag.putString("UiRegistrationLicenseType", registrationLicenseType);
        tag.putString("UiRegistrationIssuingAuthority", registrationIssuingAuthority);
        tag.putBoolean("UiCancellationComplete", cancellationComplete);
        tag.putInt("UiStarterState", starterState.ordinal());
        tag.putString("UiStarterContainerDisplayName", starterContainerDisplayName);
        tag.putInt("UiStarterContainerCapacity", starterContainerCapacity);
        tag.putDouble("UiStarterContainerEmptyMass", starterContainerEmptyMass);
        tag.putLong("UiRevision", uiRevision);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        spawnPointId = CargoLocatorService.parseBindings(tag.getString("SpawnPointId"), CargoLocatorType.SPAWN)
            .stream().findFirst().orElse("");
        terminalDisplayName = normalizeDisplayName(tag.getString("UiTerminalDisplayName"));
        selectedTopLevelFunction = Math.floorMod(
            tag.getInt("UiSelectedTopLevelFunction"), TOP_LEVEL_FUNCTION_COUNT);
        insideSelectedFunction = tag.getBoolean("UiInsideSelectedFunction");
        registrationState = registrationState(tag.getInt("UiRegistrationState"));
        registrationLicenseType = normalizeDisplayName(tag.getString("UiRegistrationLicenseType"));
        registrationIssuingAuthority = normalizeDisplayName(tag.getString("UiRegistrationIssuingAuthority"));
        int maximumPage = selectedTopLevelFunction == REGISTER_FUNCTION
            ? (registrationAlreadyRegistered() ? REGISTER_DUPLICATE_PAGE_COUNT
                : REGISTER_AGREEMENT_PAGE_COUNT) - 1
            : selectedTopLevelFunction == STARTER_CONTAINER_FUNCTION
                ? STARTER_CONTAINER_PAGE_COUNT - 1
                : UNREGISTER_AGREEMENT_PAGE_COUNT - 1;
        functionPage = Math.max(0, Math.min(maximumPage,
            tag.getInt("UiFunctionPage")));
        cancellationComplete = tag.getBoolean("UiCancellationComplete");
        starterState = starterState(tag.getInt("UiStarterState"));
        starterContainerDisplayName = normalizeDisplayName(
            tag.getString("UiStarterContainerDisplayName"));
        starterContainerCapacity = Math.max(0,
            tag.getInt("UiStarterContainerCapacity"));
        starterContainerEmptyMass = Math.max(0.0D,
            tag.getDouble("UiStarterContainerEmptyMass"));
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
        String next = RegistrationPointResolver.resolve(serverLevel, tradePointId)
            .map(resolved -> resolved.definition().displayName()).orElse("");
        next = normalizeDisplayName(next);
        if (!force && next.equals(terminalDisplayName)) return;
        terminalDisplayName = next;
        markWorldUiChanged();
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

    private void captureStarterContainerState(ServerPlayer player) {
        starterState = PlayerShippingProfileSavedData.get(player.serverLevel())
            .isRegistered(player.getUUID())
                ? StarterFlowState.READY : StarterFlowState.UNREGISTERED;
        starterContainerDisplayName = "";
        starterContainerCapacity = 0;
        starterContainerEmptyMass = 0.0D;
        if (starterContainerUnregistered()) return;
        var info = StarterContainerService.info(player);
        if (info == null) return;
        starterContainerDisplayName = normalizeDisplayName(info.displayName());
        starterContainerCapacity = Math.max(0, info.capacity());
        starterContainerEmptyMass = Math.max(0.0D, info.emptyMass());
    }

    private boolean confirmStarterContainer(ServerPlayer player) {
        if (starterContainerUnregistered() || starterContainerClaimed()
            || starterContainerRejected()
            || functionPage != STARTER_CONTAINER_PAGE_COUNT - 1) return false;
        var result = StarterContainerService.claim(player, this);
        if (result.status()
            == StarterContainerService.Status.CLAIMED) {
            starterState = StarterFlowState.CLAIMED;
        } else if (result.status()
            == StarterContainerService.Status.ALREADY_OWNED) {
            starterState = StarterFlowState.REJECTED;
        } else {
            player.displayClientMessage(result.message(), false);
            return false;
        }
        markWorldUiChanged();
        return true;
    }

    private void clearStarterContainerState() {
        starterState = StarterFlowState.READY;
        starterContainerDisplayName = "";
        starterContainerCapacity = 0;
        starterContainerEmptyMass = 0.0D;
    }

    private static String normalizeDisplayName(String value) {
        String text = value == null ? "" : value.trim();
        return text.length() <= 64 ? text : text.substring(0, 64);
    }

    private static RegistrationFlowState registrationState(int ordinal) {
        var values = RegistrationFlowState.values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }

    private static StarterFlowState starterState(int ordinal) {
        var values = StarterFlowState.values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }

    private enum RegistrationFlowState { AGREEMENT, DUPLICATE, COMPLETED }
    private enum StarterFlowState { READY, UNREGISTERED, CLAIMED, REJECTED }
}
