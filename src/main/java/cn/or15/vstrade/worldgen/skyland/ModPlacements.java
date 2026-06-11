package cn.or15.vstrade.worldgen.skyland;

import cn.or15.vstrade.VsKubeBridgeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModPlacements {
    public static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
        DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<StructurePlacementType<SkyIslandSpreadPlacement>> SKY_ISLAND_SPREAD =
        PLACEMENTS.register("sky_island_spread", () -> () -> SkyIslandSpreadPlacement.CODEC);

    private ModPlacements() {
    }
}
