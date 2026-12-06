package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the actual reload listener, not a parallel test-only publication model. */
@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class CargoReloadPublicationGameTests {
    @GameTest(template="rail_empty",timeoutTicks=30,batch="cargo_reload_failure")
    public static void failedPreparationKeepsTheEntirePublishedGeneration(GameTestHelper h) {
        var listener=CargoDataReloadListener.INSTANCE;
        var before=listener.snapshot();long revision=listener.revision();
        var actual=h.getLevel().getServer().getResourceManager();
        var broken=(ResourceManager)Proxy.newProxyInstance(ResourceManager.class.getClassLoader(),new Class<?>[]{ResourceManager.class},
            (proxy,method,args)->{
                if (method.getName().equals("listResources") && ItemPropertyDefinition.DIRECTORY.equals(args[0]))
                    throw new IllegalArgumentException("Injected resource preparation failure");
                try { return method.invoke(actual,args); }
                catch (InvocationTargetException failure) { throw failure.getCause(); }
            });
        boolean rejected=false;
        try { listener.prepare(broken,InactiveProfiler.INSTANCE); }
        catch (IllegalArgumentException expected) { rejected=expected.getMessage().equals("Injected resource preparation failure"); }
        h.assertTrue(rejected,"Real reload preparation did not reject invalid resource input");
        h.assertTrue(listener.snapshot()==before && listener.get()==before.cargo() && listener.revision()==revision,
            "Failed reload replaced part of the published generation");
        h.succeed();
    }
    private CargoReloadPublicationGameTests() {}
}
