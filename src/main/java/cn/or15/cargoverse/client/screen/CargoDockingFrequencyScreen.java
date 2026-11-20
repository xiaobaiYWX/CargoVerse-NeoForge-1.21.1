package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.blockentity.CargoDockingFrequency;
import cn.or15.cargoverse.menu.CargoDockingFrequencyMenu;
import cn.or15.cargoverse.network.UpdateCargoDockingFrequencyPacket;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Atlas-backed A-Z/0-9 editor using the same scroll controls as Create's modulating receiver. */
public final class CargoDockingFrequencyScreen extends CargoMenuScreen<CargoDockingFrequencyMenu> {
    private static final int WIDTH = 174, HEIGHT = 97;
    private static final int TEXTURE_WIDTH = 256, TEXTURE_HEIGHT = 256;
    private static final int INPUT_X = 82, BAND_Y = 21, CHANNEL_Y = 44;
    private static final int INPUT_WIDTH = 77, INPUT_HEIGHT = 18;
    private static final int LABEL_X = 104, VALUE_X = 139;
    private static final int PREVIEW_X = 41, PREVIEW_Y = 37;
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/cargo_docking_frequency.png");
    private ScrollInput bandInput;
    private ScrollInput channelInput;
    private CargoGuiButton confirm;
    private int band, channel;
    private int submitted = -1;
    private boolean initialized;

    public CargoDockingFrequencyScreen(CargoDockingFrequencyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override protected void init() {
        super.init();
        if (!initialized) {
            band = CargoDockingFrequency.band(menu.frequency());
            channel = CargoDockingFrequency.channel(menu.frequency());
            initialized = true;
        }
        bandInput = addRenderableWidget(new ScrollInput(leftPos + INPUT_X, topPos + BAND_Y, INPUT_WIDTH, INPUT_HEIGHT)
            .withRange(0, CargoDockingFrequency.BAND_COUNT)
            .withShiftStep(5)
            .titled(Component.translatable("screen.cargoverse.docking_frequency.band"))
            .format(value -> Component.literal(Character.toString((char) ('A' + value))))
            .setState(band).calling(value -> band = value));
        channelInput = addRenderableWidget(new ScrollInput(leftPos + INPUT_X, topPos + CHANNEL_Y, INPUT_WIDTH, INPUT_HEIGHT)
            .withRange(0, CargoDockingFrequency.CHANNEL_COUNT)
            .withShiftStep(5)
            .titled(Component.translatable("screen.cargoverse.docking_frequency.channel"))
            .setState(channel).calling(value -> channel = value));
        var save = Component.translatable("screen.cargoverse.docking_frequency.save");
        confirm = addRenderableWidget(CargoGuiButton.atlas(leftPos + 149, topPos + 73, 18, 18, save, this::saveAndExit));
        confirm.setTooltip(Tooltip.create(save));
        setControlsActive(submitted < 0);
    }

    @Override protected void saveAndExit() { confirmSelection(); }

    private void confirmSelection() {
        if (submitted >= 0) return;
        int value = CargoDockingFrequency.encode(band, channel);
        if (value == menu.frequency()) { onClose(); return; }
        submitted = value;
        setControlsActive(false);
        PacketDistributor.sendToServer(new UpdateCargoDockingFrequencyPacket(menu.containerId, value));
    }

    private void setControlsActive(boolean active) {
        bandInput.active = active;
        channelInput.active = active;
        confirm.active = active;
    }

    @Override protected void containerTick() {
        super.containerTick();
        bandInput.tick();
        channelInput.tick();
        // Wait for the server's menu-data acknowledgement before closing the bound menu.
        if (submitted >= 0 && menu.frequency() == submitted) onClose();
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (bandInput.isMouseOver(mouseX, mouseY)) {
            if (bandInput.active) bandInput.mouseScrolled(mouseX, mouseY, horizontal, vertical);
            return true;
        }
        if (channelInput.isMouseOver(mouseX, mouseY)) {
            if (channelInput.active) channelInput.mouseScrolled(mouseX, mouseY, horizontal, vertical);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        GuiButtonFeedback.draw(graphics, leftPos + INPUT_X, topPos + BAND_Y, INPUT_WIDTH, INPUT_HEIGHT,
            bandInput.active && bandInput.isMouseOver(mouseX, mouseY));
        GuiButtonFeedback.draw(graphics, leftPos + INPUT_X, topPos + CHANNEL_Y, INPUT_WIDTH, INPUT_HEIGHT,
            channelInput.active && channelInput.isMouseOver(mouseX, mouseY));
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(font, title, imageWidth / 2, 4, 0xff442500);
        graphics.drawCenteredString(font, Component.translatable("screen.cargoverse.docking_frequency.band"), LABEL_X, BAND_Y + 5, 0xffeeeeee);
        graphics.drawCenteredString(font, Component.translatable("screen.cargoverse.docking_frequency.channel"), LABEL_X, CHANNEL_Y + 5, 0xffeeeeee);
        graphics.drawCenteredString(font, Character.toString((char) ('A' + band)), VALUE_X, BAND_Y + 5, 0xffeeeeee);
        graphics.drawCenteredString(font, Integer.toString(channel), VALUE_X, CHANNEL_Y + 5, 0xffeeeeee);
        graphics.drawCenteredString(font, CargoDockingFrequency.format(CargoDockingFrequency.encode(band, channel)), PREVIEW_X, PREVIEW_Y, 0xffffffaa);
        graphics.drawString(font, Component.translatable("screen.cargoverse.docking_frequency.current",
            CargoDockingFrequency.format(menu.frequency())), 8, 79, 0xff444444, false);
    }
}
