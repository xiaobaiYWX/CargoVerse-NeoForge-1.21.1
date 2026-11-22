package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.TradePointProsperityPanelBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.ProsperityScreenSize;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class TradePointProsperityPanelBlockEntity extends BlockEntity implements TradePointInstanceBindingTarget {
    private static final Display UNBOUND = new Display("", null, 0, 0, 0, false);

    private ProsperityScreenSize size;
    private String instanceId = "";
    private String pendingStructureInstanceId = "";
    private Display display = UNBOUND;
    // The aliased chart table block entity could contain a player's filled map.
    private ItemStack legacyMap = ItemStack.EMPTY;

    public TradePointProsperityPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_PROSPERITY_PANEL.get(), pos, state);
    }

    public ProsperityScreenSize size() { return size; }
    public Display display() { return display; }

    public void stageGeneratedBinding(String id) {
        pendingStructureInstanceId = TradePointIds.normalize(id);
    }

    public String generatedInstanceId() {
        return pendingStructureInstanceId;
    }

    public void finishAssembly(ProsperityScreenSize size, String generatedInstanceId) {
        if (this.size == size && pendingStructureInstanceId.isBlank() && generatedInstanceId.isBlank()) return;
        this.size = size;
        pendingStructureInstanceId = "";
        if (!generatedInstanceId.isBlank()) instanceId = generatedInstanceId;
        if (level instanceof ServerLevel server) display = readDisplay(server);
        changed();
    }

    @Override public void bindTradePointInstance(String id) {
        String normalized = TradePointIds.normalize(id);
        if (instanceId.equals(normalized)) return;
        instanceId = normalized;
        if (level instanceof ServerLevel server) display = readDisplay(server);
        changed();
    }

    @Override public String boundTradePointInstanceId() {
        return instanceId;
    }

    public void detachManualBinding(ServerLevel level) {
        if (instanceId.isBlank()) return;
        var registration = TradePointEconomySavedData.get(level).registrationFor(instanceId);
        if (registration != null && level.dimension().location().toString().equals(registration.dimensionId())
            && level.isLoaded(registration.pos())
            && level.getBlockEntity(registration.pos()) instanceof TradePointInformationCabinetBlockEntity cabinet) {
            cabinet.removeManuallyBoundTerminal(worldPosition);
        }
    }

    public ItemStack takeLegacyMap() {
        ItemStack stack = legacyMap;
        legacyMap = ItemStack.EMPTY;
        return stack;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!getBlockState().getValue(TradePointProsperityPanelBlock.CONTROLLER) && level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TradePointProsperityPanelBlockEntity panel) {
        if (!(level instanceof ServerLevel server) || Math.floorMod(level.getGameTime() + pos.asLong(), 20) != 0) return;
        var facing = state.getValue(TradePointProsperityPanelBlock.FACING);
        if (panel.size != null && !panel.size.isLoaded(level, pos, facing)) return;
        if (panel.size == null || !panel.size.isIntact(server, pos, facing)) {
            TradePointProsperityPanelBlock.dismantle(server, pos, state);
            server.scheduleTick(pos, state.getBlock(), 1);
            return;
        }
        Display next = panel.readDisplay(server);
        if (!panel.display.equals(next)) {
            panel.display = next;
            panel.sendUpdate();
        }
    }

    private Display readDisplay(ServerLevel level) {
        if (instanceId.isBlank()) return UNBOUND;
        var definition = TradePointDefinitionResolver.resolveBound(level, instanceId).orElse(null);
        if (definition == null) return UNBOUND;
        var state = TradePointEconomySavedData.get(level).currentState(instanceId);
        int prosperity = state == null ? definition.initialProsperityLevel() : state.prosperityLevel();
        double experience = state == null ? 0 : state.prosperityExperience();
        return new Display(definition.displayName(), definition.manufacturer(), prosperity, experience,
            definition.prosperityRequirementForNextLevel(prosperity), true);
    }

    private void changed() {
        setChanged();
        sendUpdate();
    }

    private void sendUpdate() {
        if (level instanceof ServerLevel server) {
            BlockState state = getBlockState();
            server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSize(tag);
        if (!instanceId.isBlank()) tag.putString("TradePointInstance", instanceId);
        if (!pendingStructureInstanceId.isBlank()) tag.putString("PendingStructureInstance", pendingStructureInstanceId);
        if (!legacyMap.isEmpty()) tag.put("Map", legacyMap.save(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        size = ProsperityScreenSize.of(tag.getInt("Width"), tag.getInt("Height"));
        instanceId = TradePointIds.normalize(tag.getString("TradePointInstance"));
        pendingStructureInstanceId = TradePointIds.normalize(tag.getString("PendingStructureInstance"));
        legacyMap = ItemStack.parseOptional(registries, tag.getCompound("Map"));
        String manufacturer = tag.getString("Manufacturer");
        display = tag.getBoolean("Bound")
            ? new Display(tag.getString("Name"), manufacturer.isBlank() ? null : ResourceLocation.tryParse(manufacturer),
                tag.getInt("Prosperity"), tag.getDouble("Experience"),
                tag.getInt("NextRequirement"), true)
            : UNBOUND;
    }

    private void writeSize(CompoundTag tag) {
        if (size == null) return;
        tag.putInt("Width", size.width());
        tag.putInt("Height", size.height());
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeSize(tag);
        if (display.bound()) {
            tag.putBoolean("Bound", true);
            tag.putString("Name", display.name());
            if (display.manufacturer() != null) tag.putString("Manufacturer", display.manufacturer().toString());
            tag.putInt("Prosperity", display.prosperity());
            tag.putDouble("Experience", display.experience());
            tag.putInt("NextRequirement", display.nextRequirement());
        }
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public record Display(String name, ResourceLocation manufacturer, int prosperity, double experience,
                          int nextRequirement, boolean bound) {
        public boolean maxLevel() {
            return nextRequirement == Integer.MAX_VALUE;
        }

        public double progress() {
            return maxLevel() ? 1 : nextRequirement <= 0 ? 0 : Math.clamp(experience / nextRequirement, 0, 1);
        }
    }
}
