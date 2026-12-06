package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.client.gui.GuiTextLayout;
import cn.or15.cargoverse.network.OpenMassTrimSettingsPacket;
import cn.or15.cargoverse.network.UpdateMassTrimSettingsPacket;
import cn.or15.cargoverse.physics.MassTrimSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class MassTrimSettingsScreen extends CargoScreen {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/mass_trim.png");
    private static final int PANEL_WIDTH = 214;
    private static final int PANEL_HEIGHT = 111;
    private static final int TRACK_X = 38;
    private static final int TRACK_WIDTH = 120;
    private static final int TRACK_HEIGHT = 16;
    private static final int HANDLE_WIDTH = 6;
    private static final int HANDLE_HEIGHT = 20;
    private final OpenMassTrimSettingsPacket snapshot;
    private RangeSlider signal;
    private RangeSlider mass;
    private int left;
    private int top;

    public MassTrimSettingsScreen(OpenMassTrimSettingsPacket snapshot) {
        super(Component.translatable("block.cargoverse.mass_trim_block"));
        this.snapshot = snapshot;
    }

    @Override protected void init() {
        MassTrimSettings values = signal == null ? snapshot.settings() : settings();
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        signal = addRenderableWidget(new RangeSlider(25, 112, 130, MassTrimSettings.SIGNAL_LIMIT,
            values.minSignal(), values.maxSignal(), "signal"));
        mass = addRenderableWidget(new RangeSlider(60, 148, 166, MassTrimSettings.MASS_LIMIT,
            values.minMass(), values.maxMass(), "mass"));
        var confirm = addRenderableWidget(CargoGuiButton.atlas(left + 189, top + 87, 18, 18, text("apply"), this::saveAndExit));
        confirm.setTooltip(Tooltip.create(text("apply")));
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        blit(graphics, left, top, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        GuiTextLayout.drawFitted(graphics, font, title, left + 4, top + 1, PANEL_WIDTH - 8, 12,
            1.0F, 0.65F, GuiTextLayout.Alignment.CENTER, 0xFF392912);
        renderables.forEach(widget -> widget.render(graphics, mouseX, mouseY, partialTick));
    }

    @Override protected void saveAndExit() {
        MassTrimSettings values = settings();
        if (!snapshot.settings().equals(values)) {
            PacketDistributor.sendToServer(new UpdateMassTrimSettingsPacket(snapshot.target(), values));
        }
        onClose();
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            saveAndExit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    private MassTrimSettings settings() {
        return new MassTrimSettings(signal.minimum, signal.maximum, mass.minimum, mass.maximum);
    }

    private static Component text(String key) {
        return Component.translatable("screen.cargoverse.mass_trim." + key);
    }

    private static void blit(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(ATLAS, x, y, u, v, width, height, 256, 256);
    }

    private final class RangeSlider extends AbstractWidget {
        private final int activeV;
        private final int inactiveV;
        private final int limit;
        private final String key;
        private int minimum;
        private int maximum;
        private boolean editMaximum;
        private boolean dragging;

        RangeSlider(int trackY, int activeV, int inactiveV, int limit, int minimum, int maximum, String key) {
            super(left + TRACK_X - HANDLE_WIDTH / 2, top + trackY - 2,
                TRACK_WIDTH + HANDLE_WIDTH, HANDLE_HEIGHT, text(key));
            this.activeV = activeV;
            this.inactiveV = inactiveV;
            this.limit = limit;
            this.minimum = minimum;
            this.maximum = maximum;
            this.key = key;
            setTooltip(Tooltip.create(text(key + ".help")));
        }

        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int trackX = left + TRACK_X;
            int trackY = getY() + 2;
            int low = position(minimum);
            int high = position(maximum);
            blit(graphics, trackX, trackY, 0, inactiveV, TRACK_WIDTH, TRACK_HEIGHT);
            if (low < high) blit(graphics, low, trackY, low - trackX, activeV, high - low + 1, TRACK_HEIGHT);
            boolean keyboard = isFocused() && minecraft.getLastInputType().isKeyboard();
            if (low == high) {
                drawHandle(graphics, low, keyboard, dragging, mouseX, mouseY);
            } else {
                drawHandle(graphics, low, !editMaximum && keyboard, !editMaximum && dragging, mouseX, mouseY);
                drawHandle(graphics, high, editMaximum && keyboard, editMaximum && dragging, mouseX, mouseY);
            }
            GuiTextLayout.drawFitted(graphics, font, valueText(), left + 164, trackY, 35, TRACK_HEIGHT,
                0.9F, 0.6F, GuiTextLayout.Alignment.CENTER, 0xFFFFFFFF);
        }

        private void drawHandle(GuiGraphics graphics, int center, boolean keyboard, boolean pressed, int mouseX, int mouseY) {
            int x = center - HANDLE_WIDTH / 2;
            blit(graphics, x, getY(), 250, 0, HANDLE_WIDTH, HANDLE_HEIGHT);
            boolean hovered = GuiButtonFeedback.contains(x, getY(), HANDLE_WIDTH, HANDLE_HEIGHT, mouseX, mouseY);
            GuiButtonFeedback.draw(graphics, x, getY() + 1, HANDLE_WIDTH, HANDLE_HEIGHT - 2,
                hovered || pressed || keyboard, pressed);
        }

        @Override public void onClick(double mouseX, double mouseY) {
            int low = position(minimum);
            int high = position(maximum);
            editMaximum = mouseX >= (low + high) / 2.0D;
            dragging = true;
            if (Math.abs(mouseX - (editMaximum ? high : low)) >= HANDLE_WIDTH / 2.0D) moveTo(mouseX);
        }

        @Override protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
            moveTo(mouseX);
        }

        @Override public void onRelease(double mouseX, double mouseY) {
            dragging = false;
        }

        @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver(mouseX, mouseY) || scrollY == 0.0D) return false;
            editMaximum = mouseX >= (position(minimum) + position(maximum)) / 2.0D;
            int current = editMaximum ? maximum : minimum;
            setEndpoint(current + (scrollY > 0 ? 1 : -1));
            return true;
        }

        @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN -> editMaximum = keyCode == GLFW.GLFW_KEY_DOWN;
                case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                    int current = editMaximum ? maximum : minimum;
                    setEndpoint(current + (keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1));
                }
                default -> { return super.keyPressed(keyCode, scanCode, modifiers); }
            }
            return true;
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
            output.add(NarratedElementType.USAGE, text(key + ".help"));
        }

        private Component valueText() {
            return Component.translatable("screen.cargoverse.mass_trim." + key + ".value", minimum, maximum);
        }

        private int position(int value) {
            return left + TRACK_X + Math.round(value * (TRACK_WIDTH - 1F) / limit);
        }

        private void moveTo(double x) {
            setEndpoint((int) Math.round((x - left - TRACK_X) * limit / (TRACK_WIDTH - 1)));
        }

        private void setEndpoint(int value) {
            if (editMaximum) maximum = Math.clamp(value, minimum, limit);
            else minimum = Math.clamp(value, 0, maximum);
            setMessage(Component.empty().append(text(key)).append(" ").append(valueText()));
        }
    }
}
