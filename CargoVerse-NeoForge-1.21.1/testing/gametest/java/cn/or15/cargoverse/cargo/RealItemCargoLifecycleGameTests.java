package cn.or15.cargoverse.cargo;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.cargo.transport.*;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class RealItemCargoLifecycleGameTests {
    private static CargoContainerInstance asset(GameTestHelper helper) {
        var stack=new ItemStack(Items.IRON_INGOT);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Named iron"));
        var identity=ItemCargoIdentity.capture(stack,helper.getLevel().registryAccess());
        var transport=new ItemTransportProfile(ResourceLocation.parse("test:raw"),CargoClass.SOLID,2,List.of(),3,
            ItemAdmissionPolicy.STANDARD,ItemPropertyDefinition.DEFAULT_DECAL).snapshot();
        var equipment=new CargoContainerSnapshot("Test","","test:template","test:manufacturer","S",1,100,45,
            List.of("solid"),List.of(),"cargoverse:void_byte",800);
        var load=new CargoLoad(ItemCargoLoad.load(new ItemCargoPayload(identity,12),transport,equipment,0),
            new CompoundTag(),240,"active","",0);
        return new CargoContainerInstance(71,UUID.randomUUID(),"test","test:container",equipment,load,null,
            "active","",0,0,BlockPos.ZERO);
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="real_item_lifecycle")
    public static void nativeContainerSaveRestoresExactItemsAndNoAbstractFields(GameTestHelper helper) {
        var source=asset(helper);
        var raw=CargoContainerInstanceCodec.encode(source);
        var decoded=CargoContainerInstanceCodec.decode(raw,helper.getLevel().registryAccess());
        helper.assertTrue(decoded!=null && decoded.load().identity().equals(source.load().identity())
            && decoded.load().units()==12 && decoded.totalMass()==69,"Exact cargo failed container save round-trip");
        helper.assertTrue(!raw.getCompound("Load").contains("Good") && !raw.getCompound("Load").contains("Integrity"),
            "Abstract snapshot or integrity remains in the save");
        var data=new CargoContainerSavedData(); data.put(source);
        var restored=CargoContainerSavedData.load(data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        helper.assertTrue(restored.get(71).load().identity().equals(source.load().identity()),"World item ledger did not restore");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="real_item_lifecycle")
    public static void unresolvedRealItemsStayQuarantinedAndAreNotAnEmptyReusableLoad(GameTestHelper helper) {
        var raw=CargoContainerInstanceCodec.encode(asset(helper));
        raw.getCompound("Load").getCompound("Content").getCompound("Data").getCompound("Payload").putString("Item","missing:iron");
        var decoded=CargoContainerInstanceCodec.decode(raw,helper.getLevel().registryAccess());
        helper.assertTrue(decoded.hasCargo() && decoded.load().isInvalid(),"Missing item turned into empty cargo");
        helper.assertTrue(CargoContainerInstanceCodec.encode(decoded).getCompound("Load").equals(raw.getCompound("Load")),
            "Unknown real-item data was discarded");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="real_item_lifecycle")
    public static void malformedOrFutureLoadEnvelopesNeverBecomeEmptyCargo(GameTestHelper helper) {
        var malformed=CargoContainerInstanceCodec.encode(asset(helper));
        malformed.putString("Load","future unsupported load");
        var decoded=CargoContainerInstanceCodec.decode(malformed,helper.getLevel().registryAccess());
        helper.assertTrue(decoded.hasCargo() && decoded.load().isQuarantined(),"Malformed load became reusable empty cargo");
        helper.assertTrue(CargoContainerInstanceCodec.encode(decoded).get("Load").equals(malformed.get("Load")),"Malformed load was not preserved");
        var future=CargoContainerInstanceCodec.encode(asset(helper));
        future.getCompound("Load").getCompound("Content").getCompound("Data").putInt("FutureTransport",1);
        var futureDecoded=CargoContainerInstanceCodec.decode(future,helper.getLevel().registryAccess());
        helper.assertTrue(futureDecoded.load().isQuarantined(),"Future transport fields were silently dropped");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=25,batch="real_item_lifecycle")
    public static void unsupportedNativeKindsPreserveTheirWholeEnvelopeWithoutItemFallback(GameTestHelper helper) {
        for (var type : List.of("liquid", "gas", "living", "unknown")) {
            var raw = CargoContainerInstanceCodec.encode(asset(helper));
            raw.getCompound("Load").getCompound("Content").putString("Type", type);
            var decoded = CargoContainerInstanceCodec.decode(raw, helper.getLevel().registryAccess());
            helper.assertTrue(decoded.hasCargo() && decoded.load().isQuarantined() && decoded.load().isInvalid(),
                "Unsupported kind was treated as empty or as items: " + type);
            helper.assertTrue(raw.getCompound("Load").equals(CargoContainerInstanceCodec.encode(decoded).getCompound("Load")),
                "Unsupported native data was dropped: " + type);
        }
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=25,batch="real_item_lifecycle")
    public static void unobservedLoadsDoNotAccrueWallClockLoss(GameTestHelper helper) {
        var source=asset(helper);
        var spec=cn.or15.cargoverse.cargo.data.CargoAffixSpec.fromJson(com.google.gson.JsonParser.parseString(
            "{\"id\":\"cargoverse:time_limit\",\"protection_ticks\":0,\"loss_interval_ticks\":1,\"loss_count\":3}").getAsJsonObject(),"test");
        var transport=new ItemTransportProfile(ResourceLocation.parse("test:timed"),CargoClass.SOLID,2,List.of(spec),3,
            ItemAdmissionPolicy.STANDARD,ItemPropertyDefinition.DEFAULT_DECAL).snapshot();
        var repository=CargoInstanceRepository.get(helper.getLevel());
        long id=repository.allocateId();
        long now=helper.getLevel().getServer().overworld().getGameTime();
        var items=ItemCargoLoad.load(ItemCargoLoads.require(source.load()).payload(),transport,source.container(),now);
        var live=new CargoContainerInstance(id,source.ownerId(),"timed",source.containerDefinitionId(),source.container(),
            new CargoLoad(items,new CompoundTag(),240,"active","",0),null,"active","",now,0,BlockPos.ZERO);
        repository.save(live);
        helper.assertTrue(repository.findById(id).load().units()==12,"Time loss occurred before a full interval");
        helper.runAfterDelay(6,()->{
            var remaining=repository.findById(id);
            helper.assertTrue(remaining.isActive() && remaining.load().units()==12,"Unobserved load accrued offline/legacy time loss");
            repository.remove(id);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace="cargoverse_inspection",template="rail_empty",timeoutTicks=25,batch="inspection_content")
    public static void pdaUsesRealItemNameAndQuantityWithoutIntegrity(GameTestHelper helper) {
        var source=asset(helper);
        var viewer=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
            new com.mojang.authlib.GameProfile(source.ownerId(),"PdaTest"));
        var info=CargoInspectionProjection.create(helper.getLevel(),viewer,source);
        helper.assertTrue(info.cargoName().equals(Component.literal("Named iron")) && info.quantity().equals("12 pcs"),"PDA lost component name or item count");
        helper.assertTrue(info.readings().stream().noneMatch(row->row.key().contains("integrity")),
            "Removed integrity still appears on the PDA");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=25,batch="real_item_lifecycle")
    public static void sourceFreeLoadRoundTripsAndPartialWithdrawalPreservesItems(GameTestHelper helper) {
        var original = asset(helper);
        var encoded = CargoContainerInstanceCodec.encode(original);
        helper.assertTrue(!encoded.getCompound("Load").contains("TransportSources"),
            "Removed cargo provenance is still serialized");
        var restored = CargoContainerInstanceCodec.decode(encoded, helper.getLevel().registryAccess());
        var remaining = CargoLoadMutation.remove(restored.load(), 8);
        helper.assertTrue(remaining.units() == 4 && remaining.identity().equals(original.load().identity())
            && remaining.acquisitionCost() == 80 && Objects.equals(remaining.content().session(), restored.load().content().session()),
            "Partial withdrawal lost exact items, proportional cost or numerical transport session");
        var malformed = encoded.copy();
        malformed.getCompound("Load").getCompound("Content").getCompound("Data").getCompound("Payload").putInt("Count", 0);
        var quarantined = CargoContainerInstanceCodec.decode(malformed, helper.getLevel().registryAccess());
        helper.assertTrue(quarantined.hasCargo() && quarantined.load().isQuarantined(),
            "Invalid item count was accepted or erased");
        helper.assertTrue(CargoContainerInstanceCodec.encode(quarantined).get("Load").equals(malformed.get("Load")),
            "Quarantine failed to retain malformed item data");
        helper.succeed();
    }
}
