package cn.or15.cargoverse.cargo.content;

import net.minecraft.resources.ResourceLocation;

/** Typed selector namespaces keep two registries with the same ID from sharing stock or quotations. */
public final class CargoSelectors {
    public static ResourceLocation fluid(ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "liquid/" + id.getNamespace() + "/" + id.getPath());
    }
    public static ResourceLocation living(ResourceLocation entity) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse","living/"+entity.getNamespace()+"/"+entity.getPath());
    }
    public static ResourceLocation entityId(String selector) {
        if(kind(selector)!=CargoKind.LIVING) throw new IllegalArgumentException("Not a living selector");
        String path=ResourceLocation.parse(selector).getPath().substring(7);
        int slash=path.indexOf('/');
        if(slash<1) throw new IllegalArgumentException("Incomplete living selector");
        return ResourceLocation.fromNamespaceAndPath(path.substring(0,slash),path.substring(slash+1));
    }
    public static CargoKind kind(String selector) {
        var id = ResourceLocation.tryParse(selector == null ? "" : selector);
        if (id != null && id.getNamespace().equals("cargoverse")) {
            for (var kind : CargoKind.values()) if (kind != CargoKind.SOLID && id.getPath().startsWith(kind.id() + "/")) return kind;
        }
        return CargoKind.SOLID;
    }
    public static ResourceLocation fluidId(String selector) {
        var id = ResourceLocation.parse(selector);
        if (kind(selector) != CargoKind.LIQUID) throw new IllegalArgumentException("Not a fluid selector");
        String path = id.getPath().substring("liquid/".length()).split("/variant/", 2)[0];
        int slash = path.indexOf('/');
        if (slash < 1) throw new IllegalArgumentException("Incomplete fluid selector");
        return ResourceLocation.fromNamespaceAndPath(path.substring(0, slash), path.substring(slash + 1));
    }
    public static String quantity(String selector, long amount) { return amount + " " + kind(selector).unit(); }
    private CargoSelectors() {}
}
