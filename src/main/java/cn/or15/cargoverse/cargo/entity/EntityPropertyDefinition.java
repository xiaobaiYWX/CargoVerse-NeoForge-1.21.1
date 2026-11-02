package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.data.*;
import cn.or15.cargoverse.cargo.transport.*;
import cn.or15.cargoverse.cargo.transport.model.TransportConfiguration;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Explicit opt-in per EntityType; individual NBT never participates in species identity. */
public record EntityPropertyDefinition(ResourceLocation entity, int spaceUnits, ItemTransportSnapshot transport, String environment) {
    public EntityPropertyDefinition(ResourceLocation entity,int space,ItemTransportSnapshot transport) { this(entity,space,transport,"land"); }
    public EntityPropertyDefinition { if(!Set.of("land","water").contains(environment)) throw new IllegalArgumentException("Unknown living environment"); }
    public static final String DIRECTORY="cargoverse_entity_properties";
    public static EntityPropertyDefinition fromJson(ResourceLocation file, JsonObject json) {
        String context="entity properties "+file;
        if(!Set.of("schema_version","form","mass_per_entity","space_units","decal","transport_conditions","environment").containsAll(json.keySet()))
            throw new IllegalArgumentException("Unknown fields in "+context);
        CargoDataJson.requiredInt(json,"schema_version",3,3,context);
        if(!"living".equals(CargoDataJson.requiredString(json,"form",context)) || !file.getPath().startsWith("living/"))
            throw new IllegalArgumentException("Living form/path mismatch: "+file);
        var id=ResourceLocation.fromNamespaceAndPath(file.getNamespace(),file.getPath().substring(7));
        int space=CargoDataJson.requiredInt(json,"space_units",1,1000000,context);
        var profile=new ItemTransportProfile(file,CargoClass.LIVING,
            CargoDataJson.requiredDouble(json,"mass_per_entity",0,1000000,context),List.of(),3,ItemAdmissionPolicy.STANDARD,
            CargoDataJson.requiredResourceLocation(json,"decal",context),TransportConfiguration.authoredProperties(json,3,context));
        return new EntityPropertyDefinition(id,space,profile.snapshot(),json.has("environment")?CargoDataJson.requiredString(json,"environment",context):"land");
    }
}
