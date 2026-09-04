package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Reusable CargoClass decal icon with transformed hover detection. */
public final class CargoClassIcon {
    private CargoClassIcon() {
    }

    public static void render(GuiGraphics graphics, String cargoClassId,
                              int x, int y, int size) {
        if (size <= 0) return;
        CargoClass cargoClass = CargoClass.from(cargoClassId);
        float scale = size / (float) Math.max(cargoClass.decalWidth(),
            cargoClass.decalHeight());
        int width = Math.max(1,
            Math.round(cargoClass.decalWidth() * scale));
        int height = Math.max(1,
            Math.round(cargoClass.decalHeight() * scale));
        graphics.blit(cargoClass.iconTexture(), x + (size - width) / 2,
            y + (size - height) / 2, width, height, 0.0F, 0.0F,
            cargoClass.decalWidth(), cargoClass.decalHeight(),
            cargoClass.decalWidth(), cargoClass.decalHeight());

        Minecraft client = Minecraft.getInstance();
        var window = client.getWindow();
        double mouseX = client.mouseHandler.xpos()
            * window.getGuiScaledWidth() / window.getScreenWidth();
        double mouseY = client.mouseHandler.ypos()
            * window.getGuiScaledHeight() / window.getScreenHeight();
        if (client.screen != null
            && graphics.containsPointInScissor((int) Math.floor(mouseX),
                (int) Math.floor(mouseY))
            && CargoGoodIcon.isHovered(graphics.pose().last().pose(), x, y,
                size, mouseX, mouseY)) {
            client.screen.setTooltipForNextRenderPass(
                Component.translatable(cargoClass.translationKey()));
        }
    }

    public static void renderGrid(GuiGraphics graphics,
                                  List<String> cargoClassIds,
                                  int x, int y, int width,
                                  int size, int gap) {
        if (cargoClassIds == null || size <= 0 || width <= 0) return;
        int step = size + Math.max(0, gap);
        int columns = Math.max(1, (width + Math.max(0, gap)) / step);
        for (int index = 0; index < cargoClassIds.size(); index++) {
            render(graphics, cargoClassIds.get(index),
                x + index % columns * step, y + index / columns * step,
                size);
        }
    }
}
