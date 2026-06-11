package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.worldgen.structure.TemplateStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModStructureTypes {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<StructureType<TemplateStructure>> TEMPLATE_STRUCTURE =
        STRUCTURE_TYPES.register("template_structure", () -> () -> TemplateStructure.CODEC);

    private ModStructureTypes() {
    }
}
