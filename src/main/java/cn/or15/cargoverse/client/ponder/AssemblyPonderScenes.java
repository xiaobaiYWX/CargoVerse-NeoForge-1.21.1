package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.assembly.AssemblyRecipe;
import cn.or15.cargoverse.network.AssemblyScenesPacket;
import com.simibubi.create.AllItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.PonderStoryBoardEntry;
import net.createmod.ponder.foundation.registration.PonderLocalization;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class AssemblyPonderScenes {
    private static final List<AssemblyScenesPacket.Scene> pending = new ArrayList<>();
    private static Map<ResourceLocation, List<AssemblyScenesPacket.Scene>> byOutput = Map.of();

    private AssemblyPonderScenes() {}

    public static void receive(AssemblyScenesPacket packet) {
        if (packet.first()) pending.clear();
        pending.addAll(packet.scenes());
        if (!packet.last()) return;
        var index = new HashMap<ResourceLocation, List<AssemblyScenesPacket.Scene>>();
        for (var recipe : pending) {
            recipe.results().stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem())).distinct()
                .forEach(item -> index.computeIfAbsent(item, key -> new ArrayList<>()).add(recipe));
        }
        pending.clear();
        byOutput = index;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending.clear();
        byOutput = Map.of();
    }

    public static boolean hasScenes(ResourceLocation item) {
        return byOutput.containsKey(item);
    }

    public static List<PonderScene> prepend(ResourceLocation item, List<PonderScene> original) {
        var recipes = byOutput.get(item);
        var clientLevel = Minecraft.getInstance().level;
        if (recipes == null || clientLevel == null) return original;
        var result = new ArrayList<PonderScene>(recipes.size() + original.size());
        for (var recipe : recipes) {
            result.add(build(item, recipe, new PonderLevel(BlockPos.ZERO, clientLevel)));
        }
        result.addAll(original);
        return result;
    }

    private static PonderScene build(ResourceLocation item, AssemblyScenesPacket.Scene recipe, PonderLevel level) {
        var min = recipe.cells().getFirst().pos();
        var max = min;
        for (var cell : recipe.cells()) {
            var pos = cell.pos();
            min = new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max = new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
        }
        var span = max.subtract(min);
        int size = Math.max(span.getX(), span.getZ()) + 3;
        var shift = new BlockPos(1 + (size - 3 - span.getX()) / 2, 1, 1 + (size - 3 - span.getZ()) / 2).subtract(min);
        var core = recipe.anchor().offset(shift);
        for (var pos : BlockPos.betweenClosed(0, 0, 0, size - 1, 0, size - 1)) {
            level.setBlock(pos.immutable(), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (var cell : recipe.cells()) level.setBlock(cell.pos().offset(shift), cell.state(), Block.UPDATE_CLIENTS);
        level.createBackup();

        var sceneId = ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "assembly/" + recipe.id().getNamespace() + "/" + recipe.id().getPath());
        var board = new PonderStoryBoardEntry((scene, util) -> {
            String output = recipe.results().stream()
                .map(stack -> stack.getCount() + "× " + stack.getHoverName().getString())
                .collect(java.util.stream.Collectors.joining(", "));
            scene.title(sceneId.getPath(), I18n.get("ponder.cargoverse.assembly.title", output));
            scene.configureBasePlate(0, 0, size);
            scene.scaleSceneView(Math.min(1.0F, 6.0F / Math.max(size, span.getY() + 3)));
            scene.showBasePlate();
            scene.idle(12);

            int previousY = 0;
            for (AssemblyRecipe.Cell cell : recipe.cells()) {
                int y = cell.pos().getY() + shift.getY();
                if (y == previousY) continue;
                previousY = y;
                scene.addKeyframe();
                scene.world().showSection(util.select().layer(y), Direction.DOWN);
                if (y == core.getY()) {
                    scene.overlay().showText(50).pointAt(Vec3.atCenterOf(core))
                        .text(I18n.get("ponder.cargoverse.assembly.core"));
                    scene.idle(50);
                } else {
                    scene.idle(15);
                }
            }

            var center = Vec3.atCenterOf(core);
            scene.overlay().showControls(center, Pointing.DOWN, 45).withItem(AllItems.WRENCH.asStack()).rightClick();
            scene.overlay().showText(45).text(I18n.get("ponder.cargoverse.assembly.wrench")).attachKeyFrame();
            scene.idle(45);
            for (AssemblyRecipe.Cell cell : recipe.cells()) {
                scene.world().destroyBlock(cell.pos().offset(shift));
            }
            for (var stack : recipe.results()) {
                scene.world().createItemEntity(center, new Vec3(0, 0.12, 0), stack.copy());
            }
            scene.idle(45);
            scene.markAsFinished();
        }, CargoVerseMod.MOD_ID, sceneId, item);
        var scene = PonderSceneRegistry.compileScene(new RecipeLocalization(), board, level);
        // Simulated renders scene shadows before Ponder's first playback tick.
        scene.begin();
        return scene;
    }

    /** Generated labels are computed from the recipe and the active client language. */
    private static final class RecipeLocalization extends PonderLocalization {
        @Override
        public String getSpecific(ResourceLocation scene, String key) {
            return specific.getOrDefault(scene, Map.of()).getOrDefault(key, key);
        }

        @Override
        public String getSpecific(ResourceLocation scene, String key, Object... args) {
            return getSpecific(scene, key).formatted(args);
        }
    }
}
