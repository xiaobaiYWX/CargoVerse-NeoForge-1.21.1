package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.worldgen.structure.PlacedTemplateStructurePiece;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModStructurePieceTypes {
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
        DeferredRegister.create(Registries.STRUCTURE_PIECE, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<StructurePieceType> TEMPLATE_STRUCTURE_PIECE =
        STRUCTURE_PIECE_TYPES.register("template_structure_piece", () -> PlacedTemplateStructurePiece::new);

    private ModStructurePieceTypes() {
    }
}
