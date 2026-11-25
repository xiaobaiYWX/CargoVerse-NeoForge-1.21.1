package cn.or15.cargoverse.cargo.content;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.item.*;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class StackCargoGameTests {
    @GameTest(template="rail_empty",timeoutTicks=25,batch="stack_cargo")
    public static void itemCapacityIsPerPieceAndStackComponentsStillDetermineTransfer(GameTestHelper helper) {
        var data=CargoDataReloadListener.INSTANCE.get();
        var box=new CargoContainerSnapshot("Stack test","","test:template","test:maker","S",1,17,0,List.of("solid"),List.of(),"",0);
        for(var stack:List.of(new ItemStack(Items.STONE),new ItemStack(Items.ENDER_PEARL),new ItemStack(Items.DIAMOND_SWORD))) {
            var identity=ItemCargoIdentity.capture(stack,helper.getLevel().registryAccess());
            var rules=data.option(identity,data.rules().resolve(identity.itemId())).transport();
            helper.assertTrue(rules.stackSize()==stack.getMaxStackSize() && box.capacityFor(rules)==17,
                "Container capacity changed with the item's stack size");
        }
        var stack=new ItemStack(Items.STONE); stack.set(DataComponents.MAX_STACK_SIZE,16);
        var identity=ItemCargoIdentity.capture(stack,helper.getLevel().registryAccess());
        var rules=data.option(identity,data.rules().resolve(identity.itemId())).transport();
        var load=ItemCargoLoad.load(new ItemCargoPayload(identity,17),rules,box,0);
        helper.assertTrue(load.capacityIn(box)==17 && load.amount()==17 && load.measure().transferStep()==16
            && load.cargoMass()==1.7,"Component-specific transfer step affected piece mass");
        var raw=ItemCargoLoadCodec.encode(load);
        var decoded=(ItemCargoLoadCodec.Resolved)ItemCargoLoadCodec.decode(raw,helper.getLevel().registryAccess());
        helper.assertTrue(decoded.load().transport().equals(load.transport()) && decoded.load().payload().equals(load.payload())
            && decoded.load().measure().transferStep()==16 && decoded.load().cargoMass()==1.7,"Frozen step, identity or mass did not round-trip");
        helper.assertTrue(load.measure().priceFor(1,10)==1 && load.measure().priceFor(17,10)==11,"Tail quote did not round upward once");
        helper.succeed();
    }
    private StackCargoGameTests() {}
}
