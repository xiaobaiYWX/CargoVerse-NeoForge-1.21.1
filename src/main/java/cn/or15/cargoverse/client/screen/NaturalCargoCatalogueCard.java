package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

final class NaturalCargoCatalogueCard {
    static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/natural_cargo_sales.png");
    private static final int LOCK_SHADE = 0x99000000;
    private static final int STATUS_DEPTH = 200;
    private static final int QUANTITY_DEPTH = 250;

    private NaturalCargoCatalogueCard() {}

    static void render(GuiGraphics graphics, Font font, int x, int y, String key, String amount,
                       boolean selected, boolean locked, boolean soldOut) {
        graphics.blit(ATLAS, x, y, 0, 223, 40, 33, 227, 256);
        ItemCargoIcon.render(graphics, key, x + 10, y + 3, 20);
        if (selected && !locked) {
            graphics.fill(x + 1, y + 1, x + 39, y + 32, 0x22ffffff);
            graphics.renderOutline(x, y, 40, 33, 0xffffffff);
            graphics.blit(ATLAS, x + 15, y - 2, 40, 234, 10, 7, 227, 256);
        }
        if (locked || soldOut) {
            // Draw status overlays above the raised item models.
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, STATUS_DEPTH);
            if (locked) renderLock(graphics, x, y);
            else graphics.blit(ATLAS, x, y + 5, 40, 14, 40, 241, 44, 15, 227, 256);
            graphics.pose().popPose();
        }

        int width = font.width(amount);
        float scale = Math.min(.7F, 30F / Math.max(1, width));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 20, y + 26, QUANTITY_DEPTH);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, amount, -width / 2, 0, 0xffffffff, false);
        graphics.pose().popPose();
    }

    private static void renderLock(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 9, y + 1, LOCK_SHADE);
        graphics.fill(x + 31, y, x + 40, y + 1, LOCK_SHADE);
        graphics.fill(x, y + 1, x + 40, y + 26, LOCK_SHADE);
        graphics.fill(x + 7, y + 26, x + 33, y + 33, LOCK_SHADE);
        graphics.blit(ATLAS, x + 15, y + 6, 129, 241, 11, 15, 227, 256);
    }

    static List<Component> lockTooltip(String key, int unlockLevel, Component tradeUnit) {
        return List.of(ItemCargoNames.name(key),
            Component.translatable("screen.cargoverse.natural_cargo.unlock_prosperity", unlockLevel)
                .withStyle(ChatFormatting.GOLD), tradeUnit);
    }
}
