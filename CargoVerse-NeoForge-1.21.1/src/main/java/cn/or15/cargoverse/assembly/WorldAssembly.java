package cn.or15.cargoverse.assembly;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.AssemblyCoreBlock;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WorldAssembly {
    private static final int CHANGE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final ThreadLocal<ServerLevel> REMOVING_MATERIALS = new ThreadLocal<>();

    private WorldAssembly() {}

    static void suppressMaterialDrops(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity && event.getLevel() == REMOVING_MATERIALS.get()) {
            event.setCanceled(true);
        }
    }

    public static void assemble(ServerLevel level, BlockPos anchor, BlockState core, ServerPlayer player, ItemStack wrench) {
        if (player.isSpectator() || !player.getAbilities().mayBuild) return;
        var facing = core.getValue(AssemblyCoreBlock.FACING);
        AssemblyRecipe match = null;
        List<AssemblyRecipe.Cell> materials = List.of();
        for (AssemblyRecipe recipe : AssemblyRecipes.all()) {
            var expected = recipe.inWorld(anchor, facing);
            var actual = matchMaterials(level, recipe, expected);
            if (actual.isEmpty()) continue;
            if (match != null) {
                feedback(player, "ambiguous");
                return;
            }
            match = recipe;
            materials = actual;
        }
        if (match == null) {
            feedback(player, "no_match");
            return;
        }
        for (var cell : materials) {
            if (!level.mayInteract(player, cell.pos()) || !player.mayUseItemAt(cell.pos(), facing, wrench)
                || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, cell.pos(), cell.state(), player)).isCanceled()) {
                feedback(player, "denied");
                return;
            }
        }
        if (materials.stream().anyMatch(cell -> !level.isLoaded(cell.pos()) || level.getBlockState(cell.pos()) != cell.state())) {
            feedback(player, "no_match");
            return;
        }
        if (!complete(level, anchor, materials, match.results())) {
            feedback(player, "failed");
            return;
        }
        IWrenchable.playRemoveSound(level, anchor);
    }

    private static List<AssemblyRecipe.Cell> matchMaterials(ServerLevel level, AssemblyRecipe recipe,
                                                            List<AssemblyRecipe.Cell> expected) {
        var actual = new ArrayList<AssemblyRecipe.Cell>(expected.size());
        for (var cell : expected) {
            if (!level.isInWorldBounds(cell.pos()) || !level.getWorldBorder().isWithinBounds(cell.pos())
                || !level.isLoaded(cell.pos())) return List.of();
            BlockState state = level.getBlockState(cell.pos());
            if (!recipe.matches(state, cell.state())) return List.of();
            actual.add(new AssemblyRecipe.Cell(cell.pos(), state));
        }
        return actual;
    }

    private static boolean complete(ServerLevel level, BlockPos anchor, List<AssemblyRecipe.Cell> materials,
                                    List<ItemStack> results) {
        var blockEntities = new HashMap<BlockPos, CompoundTag>();
        try {
            for (var cell : materials) {
                var entity = level.getBlockEntity(cell.pos());
                if (entity != null) {
                    blockEntities.put(cell.pos(), entity.saveWithoutMetadata(level.registryAccess()));
                }
            }
        } catch (RuntimeException failure) {
            CargoVerseMod.LOGGER.error("Could not snapshot assembly materials at {}", anchor, failure);
            return false;
        }
        // Accept all recipe outputs before invoking block-removal callbacks.
        var outputs = new ArrayList<ItemEntity>(results.size());
        for (var result : results) {
            var output = new ItemEntity(level, anchor.getX() + 0.5, anchor.getY() + 0.25, anchor.getZ() + 0.5, result.copy());
            output.setDefaultPickUpDelay();
            if (!level.addFreshEntity(output)) {
                outputs.forEach(ItemEntity::discard);
                return false;
            }
            outputs.add(output);
        }
        if (materials.stream().anyMatch(cell -> !level.isLoaded(cell.pos()) || level.getBlockState(cell.pos()) != cell.state())) {
            outputs.forEach(ItemEntity::discard);
            return false;
        }
        var air = Blocks.AIR.defaultBlockState();
        var previousRemoval = REMOVING_MATERIALS.get();
        REMOVING_MATERIALS.set(level);
        try {
            for (var cell : materials) {
                if (!level.setBlock(cell.pos(), air, CHANGE_FLAGS) && !level.isEmptyBlock(cell.pos())) {
                    outputs.forEach(ItemEntity::discard);
                    restore(level, materials, blockEntities);
                    return false;
                }
            }
        } finally {
            if (previousRemoval == null) REMOVING_MATERIALS.remove();
            else REMOVING_MATERIALS.set(previousRemoval);
        }
        // Neighbouring blocks update normally once the complete template has been consumed.
        for (var cell : materials) {
            level.updateNeighborsAt(cell.pos(), cell.state().getBlock());
            air.updateNeighbourShapes(level, cell.pos(), Block.UPDATE_ALL);
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, cell.pos(), Block.getId(cell.state()));
        }
        return true;
    }

    private static void restore(ServerLevel level, List<AssemblyRecipe.Cell> materials,
                                Map<BlockPos, CompoundTag> blockEntities) {
        for (var material : materials) level.setBlock(material.pos(), material.state(), CHANGE_FLAGS);
        blockEntities.forEach((pos, snapshot) -> {
            var entity = level.getBlockEntity(pos);
            if (entity == null) return;
            entity.loadWithComponents(snapshot, level.registryAccess());
            entity.setChanged();
            var state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        });
    }

    private static void feedback(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.cargoverse.assembly." + key), true);
    }
}
