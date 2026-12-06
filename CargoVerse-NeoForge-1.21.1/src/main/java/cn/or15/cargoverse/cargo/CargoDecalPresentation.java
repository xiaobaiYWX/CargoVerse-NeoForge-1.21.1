package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.content.CargoTransportRules;
import cn.or15.cargoverse.cargo.transport.model.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Same frozen, display-only projection for physical anchors and server-built previews. */
public record CargoDecalPresentation(ResourceLocation cargoArtwork,List<String> conditions) {
    public static final CargoDecalPresentation EMPTY=new CargoDecalPresentation(CargoDecalMarkerResolver.NONE_DECAL,List.of());
    public CargoDecalPresentation { Objects.requireNonNull(cargoArtwork); conditions=List.copyOf(conditions); }
    public static CargoDecalPresentation of(CargoContainerInstance asset) {
        return asset!=null && asset.hasCargo() && asset.load().content()!=null?of(asset.load().content().transport()):EMPTY;
    }
    public static CargoDecalPresentation of(CargoTransportRules rules) {
        var p=rules.properties(); var names=new TreeSet<String>();
        if(p.declarations()!=null) p.declarations().entries().stream().filter(e->effective(e.type().name(),p)).forEach(e->names.add(e.type().name()));
        else {
            // Transitional numeric rules still have exact boundaries; never parse merged GUI sentences.
            for(String key:TransportPresentation.traitKeys(TransportPresentation.traits(p))) {
                String code="cargoverse:transport/property/"+key.substring((TransportPresentation.PREFIX+"property.").length());
                String name=TransportLabels.decalArtwork(code); if(!name.isEmpty()) names.add(name);
            }
        }
        return new CargoDecalPresentation(rules.decal(),List.copyOf(names));
    }
    private static boolean effective(String name,TransportProperties p) {
        return switch(name) {
            case "keep_upright"->p.tilt()!=null;
            default->true;
        };
    }
    public ResourceLocation artwork(boolean condition,int slot) {
        return !condition?cargoArtwork:slot>=0 && slot<conditions.size()
            ?ResourceLocation.parse("cargoverse:decal_warning_"+conditions.get(slot)):null;
    }
    public BlockState resolve(CargoPhysicalLayout.DisplaySlot slot) {
        return resolve(slot.state(),artwork(slot.condition(),slot.slot()));
    }
    public static BlockState resolve(BlockState anchor,ResourceLocation artwork) {
        if(artwork==null) return Blocks.AIR.defaultBlockState();
        var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var block=registry.containsKey(artwork)?registry.get(artwork):null;
        if(!CargoDecalMarkerResolver.isDisplayDecal(block)) block=cn.or15.cargoverse.registry.ModBlocks.DECALS.get("none").get();
        return block.defaultBlockState().setValue(cn.or15.cargoverse.block.StaticDecalBlock.FACING,
            anchor.getValue(cn.or15.cargoverse.block.StaticDecalBlock.FACING))
            .setValue(cn.or15.cargoverse.block.StaticDecalBlock.SIZE,anchor.getValue(cn.or15.cargoverse.block.StaticDecalBlock.SIZE));
    }
}
