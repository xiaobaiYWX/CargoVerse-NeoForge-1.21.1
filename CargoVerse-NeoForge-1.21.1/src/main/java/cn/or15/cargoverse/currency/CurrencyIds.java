package cn.or15.cargoverse.currency;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

/** Registry-independent IDs for the fixed settlement currency. */
public final class CurrencyIds {
    public static final ResourceLocation VOID_BYTE =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "void_byte");

    private CurrencyIds() {
    }
}
