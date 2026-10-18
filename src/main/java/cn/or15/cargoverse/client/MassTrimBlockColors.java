package cn.or15.cargoverse.client;

import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Only the core is tinted; its brightest texture retains all original shading. */
public final class MassTrimBlockColors {
    private static final int MIN_BRIGHTNESS = 26;
    private static final int MAX_BRIGHTNESS = 255;
    private static final int[] CORE_COLORS = new int[16];

    static {
        for (int power = 0; power < CORE_COLORS.length; power++) {
            // The exported unpowered texture is approximately 10% of the powered one.
            int brightness = MIN_BRIGHTNESS + ((MAX_BRIGHTNESS - MIN_BRIGHTNESS) * power + 7) / 15;
            CORE_COLORS[power] = 0xFF000000 | (brightness << 16) | (brightness << 8) | brightness;
        }
    }

    private MassTrimBlockColors() {
    }

    public static int coreColor(int power) {
        return CORE_COLORS[Math.clamp(power, 0, 15)];
    }

    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> tintIndex == 0
                ? coreColor(state.getValue(MassTrimBlock.POWER))
                : 0xFFFFFFFF,
            ModBlocks.MASS_TRIM_BLOCK.get());
    }

    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        // Inventory and dropped items have no signal and always show the inactive core.
        event.register((stack, tintIndex) -> tintIndex == 0 ? coreColor(0) : 0xFFFFFFFF,
            ModItems.MASS_TRIM_BLOCK.get());
    }
}
