package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.blockentity.CargoDockingFrequency;
import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import cn.or15.cargoverse.registry.ModMenus;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Slot-free frequency editor bound to the exact opened block entity and its dimension. */
public final class CargoDockingFrequencyMenu extends AbstractContainerMenu {
    private final CargoDockingPortBlockEntity connector;
    private int frequency;

    public CargoDockingFrequencyMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), buffer.readVarInt());
    }

    private CargoDockingFrequencyMenu(int id, Inventory inventory, BlockPos pos, int frequency) {
        this(id, inventory, inventory.player.level().getBlockEntity(pos)
            instanceof CargoDockingPortBlockEntity port ? port : null, frequency);
    }

    public CargoDockingFrequencyMenu(int id, Inventory inventory, CargoDockingPortBlockEntity connector) {
        this(id, inventory, connector, connector.getDockingFrequency());
    }

    private CargoDockingFrequencyMenu(int id, Inventory inventory, CargoDockingPortBlockEntity connector, int frequency) {
        super(ModMenus.CARGO_DOCKING_FREQUENCY.get(), id);
        this.connector = connector;
        this.frequency = CargoDockingFrequency.isValid(frequency) ? frequency : 0;
        // All 260 band/channel combinations fit in one vanilla menu-data word.
        addDataSlot(new DataSlot() {
            @Override public int get() {
                return connector == null ? CargoDockingFrequencyMenu.this.frequency : connector.getDockingFrequency();
            }
            @Override public void set(int value) {
                if (CargoDockingFrequency.isValid(value)) CargoDockingFrequencyMenu.this.frequency = value;
            }
        });
    }

    public int frequency() { return this.frequency; }

    public static boolean canEdit(Player player, CargoDockingPortBlockEntity connector) {
        if (connector == null || connector.isRemoved() || player.isSpectator() || !player.mayBuild()
            || player.level() != connector.getLevel()
            || !(connector.getBlockState().getBlock() instanceof CargoDockingConnectorBlock)) return false;
        BlockPos pos = connector.getBlockPos();
        if (!player.level().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))) return false;
        Vec3 worldPosition = Sable.HELPER.projectOutOfSubLevel(player.level(), Vec3.atCenterOf(pos));
        return player.distanceToSqr(worldPosition) <= 64
            && player.level().getBlockEntity(pos) == connector;
    }

    @Override public boolean stillValid(Player player) {
        return player.level().isClientSide || canEdit(player, this.connector);
    }

    public boolean save(Player player, int frequency) {
        if (player.level().isClientSide || !stillValid(player) || !CargoDockingFrequency.isValid(frequency)) return false;
        this.connector.setDockingFrequency(frequency);
        this.frequency = frequency;
        broadcastChanges();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
