package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.network.UpdateTradePointInformationCabinetDefinitionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Administrator editor for the UUID anchor's trade-point definition. */
public final class TradePointInformationCabinetAdminScreen extends CargoScreen {
    static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/natural_trade_point.png");
    private static final int WIDTH = 250;
    private static final int HEIGHT = 104;
    private static final int APPLY_X = 225;
    private static final int APPLY_Y = 80;
    private static final int APPLY_SIZE = 18;
    private final BlockPos pos;
    private final String tradePointId;
    private String draft;
    private int left;
    private int top;
    private CargoGuiButton apply;

    public TradePointInformationCabinetAdminScreen(BlockPos pos, String tradePointId, String definitionId) {
        super(text("title"));
        this.pos = pos.immutable();
        this.tradePointId = tradePointId;
        this.draft = definitionId;
    }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        var definition = addRenderableWidget(new EditBox(font, left + 56, top + 30, 137, 12, text("trade_point_definition_id")));
        definition.setBordered(false);
        definition.setMaxLength(256);
        definition.setValue(draft);
        definition.setHint(text("trade_point_definition_id"));
        definition.setResponder(value -> {
            draft = value;
            apply.active = !draft.isBlank();
        });
        setInitialFocus(definition);

        var uuid = addRenderableWidget(new CargoGuiButton(left + 52, top + 48, 145, 19,
            text("trade_point_id"), button -> minecraft.keyboardHandler.setClipboard(tradePointId)) {
            @Override protected void renderFace(GuiGraphics g, int x, int y, float partialTick) {
                int textWidth = font.width(tradePointId);
                float scale = Math.min(1F, 137F / Math.max(1, textWidth));
                g.pose().pushPose();
                g.pose().translate(getX() + getWidth() / 2F, getY() + (getHeight() - font.lineHeight * scale) / 2F, 0);
                g.pose().scale(scale, scale, 1F);
                g.drawString(font, tradePointId, -textWidth / 2, 0, 0xFFE8E8E8, false);
                g.pose().popPose();
            }
        });
        uuid.setTooltip(Tooltip.create(text("copy_uuid", tradePointId)));
        apply = addRenderableWidget(CargoGuiButton.atlas(left + APPLY_X, top + APPLY_Y,
            APPLY_SIZE, APPLY_SIZE, text("apply"), this::confirm));
        apply.active = !draft.isBlank();
        apply.setTooltip(Tooltip.create(text("apply")));
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.blit(ATLAS, left, top, 0, 0, WIDTH, HEIGHT, 256, 256);
        g.drawString(font, title, left + 5, top + 3, 0xFF333333, false);
        renderables.forEach(widget -> widget.render(g, mouseX, mouseY, partialTick));
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            confirm();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private void confirm() {
        String definition = draft.trim();
        if (definition.isBlank()) return;
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                PacketDistributor.sendToServer(new UpdateTradePointInformationCabinetDefinitionPacket(pos, tradePointId, definition));
                onClose();
            } else {
                minecraft.setScreen(this);
            }
        }, text("apply"), text("confirm_reset", definition), text("apply"), Component.translatable("gui.cancel")));
    }

    @Override public boolean isPauseScreen() { return false; }

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.cargoverse.trade_point_information_cabinet_admin." + key, args);
    }
}
