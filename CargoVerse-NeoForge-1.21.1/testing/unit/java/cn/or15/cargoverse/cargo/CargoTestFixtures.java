package cn.or15.cargoverse.cargo;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.cargo.transport.*;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
/** Native item codecs need vanilla bootstrap; lifecycle assertions still run without a world or server. */
public final class CargoTestFixtures {
    // The vanilla chat codec references ItemStack through hover text.
    public static void bootstrapNameCodec() {
        net.minecraft.SharedConstants.tryDetectVersion();
        if (net.neoforged.fml.loading.LoadingModList.get() == null) {
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        }
        net.minecraft.server.Bootstrap.bootStrap();
    }

    public static CargoContainerSavedData roundTripEquipment(CargoContainerSavedData data) {
        var raw=data.save(new CompoundTag(),null);
        // Native item/registry restoration is exercised by GameTests. This helper isolates metadata/index tests.
        for(var entry:raw.getList("Containers",net.minecraft.nbt.Tag.TAG_COMPOUND))
            ((CompoundTag)entry).remove("Load");
        return CargoContainerSavedData.load(raw,null);
    }
    public static CargoLoad load(int count,int cost) {
        var identity=new ItemCargoIdentity(ResourceLocation.parse("minecraft:iron_ingot"),new CompoundTag());
        var transport = new ItemTransportProfile(ResourceLocation.parse("test:raw"), CargoClass.SOLID, 2.0,
            List.of(), 3, ItemAdmissionPolicy.STANDARD, ItemPropertyDefinition.DEFAULT_DECAL).snapshot().withStackSize(1);
        return new CargoLoad(new ItemCargoLoad(new ItemCargoPayload(identity,count),transport,
            cn.or15.cargoverse.cargo.transport.model.TransportSession.draft(transport.properties())),
            new CompoundTag(),cost,"active","",0);
    }
}
