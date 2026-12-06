package cn.or15.cargoverse.client.effect.animation;

import cn.or15.cargoverse.CargoVerseMod;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.resources.ResourceLocation;

/** Central factory for independently animated model parts, mirroring Aeronautics. */
public final class ModPartialModels {
    private ModPartialModels() {
    }

    public static PartialModel block(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/" + path));
    }
}
