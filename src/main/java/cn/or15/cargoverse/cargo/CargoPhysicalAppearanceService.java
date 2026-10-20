package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.trade.ItemCargoKey;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reconciles cargo decals from managed marker slots in the original structure
 * template. The live structure is never scanned heuristically, so a refresh
 * cannot overwrite arbitrary player blocks outside those authored slots.
 */
public final class CargoPhysicalAppearanceService {
    private CargoPhysicalAppearanceService() {}

    public static RefreshResult refresh(ServerLevel level, CargoContainerInstance asset) {
        if (level == null || asset == null || asset.physical() == null) {
            return RefreshResult.complete(0, 0, "no_physical_structure");
        }
        CargoPhysicalState physical = asset.physical();
        ResourceLocation templateId = ResourceLocation.tryParse(physical.templateId());
        if (templateId == null) return RefreshResult.complete(0, 0, "invalid_template_id");
        Optional<StructureTemplate> optionalTemplate = level.getStructureManager().get(templateId);
        if (optionalTemplate.isEmpty()) {
            CargoVerseMod.LOGGER.warn("Unable to refresh cargo container {}: missing template {}",
                asset.containerId(), templateId);
            return RefreshResult.complete(0, 0, "missing_template");
        }
        Optional<CargoPhysicsAdapter.PhysicalBlockAccess> optionalAccess =
            CargoPhysicsAdapters.current().blockAccess(level, physical);
        if (optionalAccess.isEmpty()) return RefreshResult.deferred("physical_structure_unavailable");

        CargoPhysicsAdapter.PhysicalBlockAccess access = optionalAccess.get();
        List<String> affixes = CargoAffixHelper.parseAffixIds(asset.load().affixIdsRaw());
        String cargoGood = asset.hasCargo() ? asset.load().cargoGood() : ItemCargoKey.NONE.id();
        int updated = 0;
        int conflicts = 0;
        for (MarkerSlot slot : markerSlots(optionalTemplate.get())) {
            BlockPos target = access.templateOrigin().offset(slot.relativePos());
            BlockState current = access.level().getBlockState(target);
            BlockState desired = CargoDecalMarkerResolver.resolve(slot.templateState(), asset.hasCargo() && asset.load().items()!=null
                ? asset.load().items().transport().cargoClass() : cn.or15.cargoverse.trade.CargoClass.NONE, affixes);
            if (current.equals(desired)) continue;
            if (!isManagedSlotState(current)) {
                conflicts++;
                continue;
            }
            access.level().setBlock(target, desired, Block.UPDATE_ALL);
            updated++;
        }
        return RefreshResult.complete(updated, conflicts, "ok");
    }

    private static List<MarkerSlot> markerSlots(StructureTemplate template) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
        List<MarkerSlot> slots = new ArrayList<>();
        collect(template, settings, ModBlocks.CARGO_CLASS_DECAL_MARKER.get(), slots);
        collect(template, settings, ModBlocks.AFFIX_DECAL_MARKER.get(), slots);
        return slots;
    }

    private static void collect(StructureTemplate template, StructurePlaceSettings settings,
                                Block marker, List<MarkerSlot> output) {
        for (StructureTemplate.StructureBlockInfo info :
            template.filterBlocks(BlockPos.ZERO, settings, marker, true)) {
            output.add(new MarkerSlot(info.pos().immutable(), info.state()));
        }
    }

    private static boolean isManagedSlotState(BlockState state) {
        if (state.isAir() || state.is(Blocks.AIR)
            || state.is(ModBlocks.CARGO_CLASS_DECAL_MARKER.get())
            || state.is(ModBlocks.AFFIX_DECAL_MARKER.get())) return true;
        Block block = state.getBlock();
        return ModBlocks.DECALS.values().stream().anyMatch(holder -> holder.get() == block);
    }

    private record MarkerSlot(BlockPos relativePos, BlockState templateState) {}

    public record RefreshResult(boolean retry, int updated, int conflicts, String reason) {
        static RefreshResult deferred(String reason) { return new RefreshResult(true, 0, 0, reason); }
        static RefreshResult complete(int updated, int conflicts, String reason) {
            return new RefreshResult(false, updated, conflicts, reason);
        }
    }
}
