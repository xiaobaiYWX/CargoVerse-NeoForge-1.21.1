package cn.or15.cargoverse.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;

final class CargoVerseGuiScaleGuard {
    private static int activeScreens;
    private static Integer previousGuiScale;

    private CargoVerseGuiScaleGuard() {
    }

    static void acquire(int requiredWidth, int requiredHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.options == null || minecraft.getWindow() == null) {
            return;
        }

        OptionInstance<Integer> option = minecraft.options.guiScale();
        int currentSetting = option.get();
        if (activeScreens++ == 0) {
            previousGuiScale = currentSetting;
        }

        if (fits(minecraft, requiredWidth, requiredHeight)) {
            return;
        }

        int bestSetting = currentSetting;
        for (int setting = currentSetting == 0 ? 4 : currentSetting; setting >= 1; setting--) {
            option.set(setting);
            minecraft.resizeDisplay();
            if (fits(minecraft, requiredWidth, requiredHeight)) {
                bestSetting = setting;
                break;
            }
        }

        if (bestSetting != option.get()) {
            option.set(bestSetting);
            minecraft.resizeDisplay();
        }
    }

    static void release() {
        if (activeScreens <= 0) {
            activeScreens = 0;
            previousGuiScale = null;
            return;
        }

        activeScreens--;
        if (activeScreens > 0 || previousGuiScale == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.options != null) {
            minecraft.options.guiScale().set(previousGuiScale);
            minecraft.resizeDisplay();
        }
        previousGuiScale = null;
    }

    private static boolean fits(Minecraft minecraft, int requiredWidth, int requiredHeight) {
        int padding = 12;
        return minecraft.getWindow().getGuiScaledWidth() >= requiredWidth + padding
            && minecraft.getWindow().getGuiScaledHeight() >= requiredHeight + padding;
    }
}
