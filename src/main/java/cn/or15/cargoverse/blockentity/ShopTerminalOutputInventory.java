package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ShopTerminalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Pending purchased items waiting at the terminal output side. */
final class ShopTerminalOutputInventory {
    private final List<ItemStack> pending = new ArrayList<>();

    boolean hasOutput() { return this.pending.stream().anyMatch(stack -> !stack.isEmpty()); }

    void replace(List<ItemStack> stacks) {
        this.pending.clear();
        if (stacks == null) return;
        stacks.stream().filter(stack -> stack != null && !stack.isEmpty())
            .map(ItemStack::copy).forEach(this.pending::add);
    }

    boolean claim(ServerPlayer player) {
        if (!hasOutput()) return false;
        for (ItemStack stack : this.pending) {
            if (stack.isEmpty()) continue;
            ItemStack remaining = stack.copy();
            if (!player.getInventory().add(remaining) && !remaining.isEmpty()) {
                player.drop(remaining, false);
            } else if (!remaining.isEmpty()) {
                player.drop(remaining, false);
            }
        }
        this.pending.clear();
        return true;
    }

    void synchronizeBlockState(Level level, BlockPos position) {
        if (level == null || level.isClientSide) return;
        BlockState state = level.getBlockState(position);
        if (!state.hasProperty(ShopTerminalBlock.HAS_OUTPUT)) return;
        boolean hasOutput = hasOutput();
        if (state.getValue(ShopTerminalBlock.HAS_OUTPUT) != hasOutput) {
            level.setBlock(position, state.setValue(ShopTerminalBlock.HAS_OUTPUT, hasOutput), Block.UPDATE_CLIENTS);
        }
        BlockPos extensionPos = position.relative(state.getValue(ShopTerminalBlock.FACING).getClockWise());
        BlockState extensionState = level.getBlockState(extensionPos);
        if (extensionState.hasProperty(ShopTerminalBlock.EXTENSION)
            && extensionState.getValue(ShopTerminalBlock.EXTENSION)
            && extensionState.hasProperty(ShopTerminalBlock.HAS_OUTPUT)
            && extensionState.getValue(ShopTerminalBlock.HAS_OUTPUT) != hasOutput) {
            level.setBlock(extensionPos, extensionState.setValue(ShopTerminalBlock.HAS_OUTPUT, hasOutput),
                Block.UPDATE_CLIENTS);
        }
    }

    List<ItemStack> snapshot() { return this.pending.stream().map(ItemStack::copy).toList(); }
}
