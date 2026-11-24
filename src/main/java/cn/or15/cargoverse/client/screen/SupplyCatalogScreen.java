package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.network.SupplyCatalogPacket;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Read-only supply requirements and progress for the current station phase. */
public final class SupplyCatalogScreen extends CargoScreen {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/supply_catalog.png");
    private static final String LANG = "trade_point.cargoverse.supply.";
    private static final int PANEL_WIDTH = 227;
    private static final int PANEL_HEIGHT = 160;
    private static final int ATLAS_HEIGHT = 256;
    private static final int VISIBLE_ROWS = 3;
    private static final int ROW_START = 20;
    private static final int ROW_STEP = 36;
    private static final int FILL_WIDTH = 152;
    private static final int TEXT = 0xFFF2E3C9;
    private static final int COMPLETE = 0xFFB6DC79;

    private final List<SupplyCatalogPacket.Row> rows;
    private CargoGuiButton close;
    private int first;

    public SupplyCatalogScreen(SupplyCatalogPacket packet) {
        super(Component.translatable(LANG + "catalog"));
        rows = packet.rows();
    }

    @Override protected void init() {
        close = CargoGuiButton.atlas(left() + 202, top() + 135, 18, 18,
            Component.translatable("gui.done"), this::saveAndExit);
        addWidget(close);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        blit(graphics, x, y, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.drawString(font, title, x + 5, y + 4, 0xFFFFFFFF, false);

        if (rows.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(LANG + "unavailable"),
                x + PANEL_WIDTH / 2, y + 65, TEXT);
        }

        SupplyCatalogPacket.Row hovered = null;
        int end = Math.min(first + VISIBLE_ROWS, rows.size());
        for (int i = first; i < end; i++) {
            var row = rows.get(i);
            int rowY = y + ROW_START + (i - first) * ROW_STEP;
            renderRow(graphics, x, rowY, row);
            if (mouseX >= x + 7 && mouseX < x + 214 && mouseY >= rowY && mouseY < rowY + 33) {
                hovered = row;
            }
        }

        if (rows.size() > VISIBLE_ROWS) {
            graphics.drawCenteredString(font, (first + 1) + "–" + end + "/" + rows.size(),
                x + 98, y + 140, 0xFF393939);
        }
        close.render(graphics, mouseX, mouseY, partialTick);
        if (hovered != null) renderRequirementTooltip(graphics, hovered, mouseX, mouseY);
    }

    private void renderRow(GuiGraphics graphics, int x, int y, SupplyCatalogPacket.Row row) {
        blit(graphics, x + 7, y, 0, 217, 40, 33);
        blit(graphics, x + 55, y, 48, 217, 53, 20);
        blit(graphics, x + 58, y + 25, 51, 242, 156, 8);
        int fill = (int) Math.clamp((long) row.delivered() * FILL_WIDTH / row.target(), 0, FILL_WIDTH);
        if (fill > 0) blit(graphics, x + 60, y + 25, 0, 251, fill, 5);

        String key = row.good().toString();
        ItemCargoIcon.render(graphics, key, x + 18, y + 4, 18);
        String remaining = CargoSelectors.quantity(key, Math.max(0, row.target() - row.delivered()));
        float scale = Math.min(0.85F, 44.0F / Math.max(1, font.width(remaining)));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 84 - font.width(remaining) * scale / 2,
            y + 11 - font.lineHeight * scale / 2, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, remaining, 0, 0, fill == FILL_WIDTH ? COMPLETE : TEXT, false);
        graphics.pose().popPose();
    }

    private void renderRequirementTooltip(GuiGraphics graphics, SupplyCatalogPacket.Row row, int mouseX, int mouseY) {
        String key = row.good().toString();
        graphics.renderComponentTooltip(font, List.of(ItemCargoNames.name(key),
            Component.translatable(LANG + "catalog_progress", row.delivered(), CargoSelectors.quantity(key, row.target()))),
            mouseX, mouseY);
    }

    private static void blit(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(ATLAS, x, y, u, v, width, height, PANEL_WIDTH, ATLAS_HEIGHT);
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0 || rows.size() <= VISIBLE_ROWS) return super.mouseScrolled(x, y, scrollX, scrollY);
        first = Math.clamp(first + (scrollY > 0 ? -1 : 1), 0, rows.size() - VISIBLE_ROWS);
        return true;
    }

    private int left() { return (width - PANEL_WIDTH) / 2; }
    private int top() { return (height - PANEL_HEIGHT) / 2; }

    @Override public boolean isPauseScreen() { return false; }
}
