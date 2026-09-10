package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Persistent item data used by CargoVerse's carried devices. */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENT_TYPES =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,
            CargoVerseMod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>,
        DataComponentType<SimpleFluidContent>> PORTABLE_TANK_FLUID =
        DATA_COMPONENT_TYPES.registerComponentType("portable_tank_fluid",
            builder -> builder.persistent(SimpleFluidContent.CODEC)
                .networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>,
        DataComponentType<Long>> VOID_BYTE_BALANCE =
        DATA_COMPONENT_TYPES.registerComponentType("void_byte_balance",
            builder -> builder.persistent(Codec.LONG)
                .networkSynchronized(ByteBufCodecs.VAR_LONG));

    private ModDataComponents() {
    }
}
