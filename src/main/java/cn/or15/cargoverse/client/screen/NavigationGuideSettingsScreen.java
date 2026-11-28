package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import cn.or15.cargoverse.network.OpenNavigationGuideSettingsPacket;
import cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Explicit apply/cancel: closing the screen never accidentally changes the controller. */
public final class NavigationGuideSettingsScreen extends CargoScreen {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/navigation_guide_pid.png");
    private static final int PANEL_WIDTH = 206;
    private static final int PANEL_HEIGHT = 152;
    private static final int INPUT_X = 78;
    private static final int FIRST_INPUT_Y = 29;
    private static final int ROW_HEIGHT = 23;
    private static final int BUTTON_Y = 128;
    private static final int PANEL_TEXT_COLOR = 0xFF333333;
    private static final int TEXT_COLOR = 0xFFE8D7B2;
    private static final String[] KEYS = {"p", "i", "d", "dead_zone"};
    private static final String[] LABELS = {"P", "I", "D", "±°"};
    private final OpenNavigationGuideSettingsPacket snapshot;
    private final EditBox[] fields = new EditBox[4];
    private CargoGuiButton applyButton;
    private String[] values;
    private NavigationPidSettings validatedSettings;
    private int left;
    private int top;

    public NavigationGuideSettingsScreen(OpenNavigationGuideSettingsPacket snapshot) {
        super(text("title"));
        this.snapshot = snapshot;
        values = values(snapshot.settings());
    }

    @Override protected void init() {
        // Preserve edits when GUI scale or window size changes.
        if (fields[0] != null) {
            for (int index = 0; index < fields.length; index++) values[index] = fields[index].getValue();
        }
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        for (int index = 0; index < fields.length; index++) {
            var field = new EditBox(font, left + INPUT_X, top + FIRST_INPUT_Y + index * ROW_HEIGHT,
                64, 12, text(KEYS[index]));
            field.setBordered(false);
            field.setMaxLength(24);
            field.setFilter(value -> value.matches("[0-9eE+\\-.]*"));
            field.setValue(values[index]);
            field.setTooltip(Tooltip.create(text(KEYS[index] + ".help")));
            field.setResponder(value -> updateApplyButton());
            fields[index] = addRenderableWidget(field);
        }
        var reset = addRenderableWidget(CargoGuiButton.atlas(left + 145, top + BUTTON_Y, 18, 18, text("reset"), () -> {
            String[] defaults = values(NavigationPidSettings.DEFAULT);
            for (int index = 0; index < fields.length; index++) fields[index].setValue(defaults[index]);
        }));
        reset.setTooltip(Tooltip.create(text("reset")));
        applyButton = addRenderableWidget(CargoGuiButton.atlas(left + 173, top + BUTTON_Y, 18, 18, text("apply"), this::apply));
        applyButton.setTooltip(Tooltip.create(text("apply")));
        updateApplyButton();
        setInitialFocus(fields[0]);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(ATLAS, left, top, 0, 0, PANEL_WIDTH, PANEL_HEIGHT, 256, 256);
        graphics.drawString(font, title, left + 5, top + 4, PANEL_TEXT_COLOR, false);
        for (int index = 0; index < fields.length; index++) {
            int labelWidth = font.width(LABELS[index]);
            graphics.drawString(font, LABELS[index], left + 68 - labelWidth,
                top + FIRST_INPUT_Y + index * ROW_HEIGHT, TEXT_COLOR, false);
        }
        graphics.drawString(font, text("gain_limits"), left + 6, top + 127, PANEL_TEXT_COLOR, false);
        graphics.drawString(font, text("dead_zone_limits"), left + 6, top + 139, PANEL_TEXT_COLOR, false);
        if (validatedSettings == null) {
            var error = text("invalid");
            graphics.drawString(font, error, left + 99 - font.width(error) / 2, top + 112, 0xFFFFA29C, false);
        }
        renderables.forEach(renderable -> renderable.render(graphics, mouseX, mouseY, partialTick));
    }

    private NavigationPidSettings readFields() {
        try {
            return new NavigationPidSettings(Double.parseDouble(fields[0].getValue()),
                Double.parseDouble(fields[1].getValue()), Double.parseDouble(fields[2].getValue()),
                Double.parseDouble(fields[3].getValue()));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private void updateApplyButton() {
        // Parse when text changes, not on every rendered frame.
        validatedSettings = readFields();
        if (applyButton != null) applyButton.active = validatedSettings != null;
    }

    @Override protected void saveAndExit() { apply(); }

    private void apply() {
        var settings = validatedSettings;
        if (settings == null) return;
        PacketDistributor.sendToServer(new UpdateNavigationGuideSettingsPacket(snapshot.dimension(), snapshot.pos(),
            settings.p(), settings.i(), settings.d(), settings.deadZone()));
        onClose();
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { apply(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    private static String[] values(NavigationPidSettings settings) {
        return new String[]{Double.toString(settings.p()), Double.toString(settings.i()),
            Double.toString(settings.d()), Double.toString(settings.deadZone())};
    }

    private static Component text(String key) {
        return Component.translatable("screen.cargoverse.navigation_guide." + key);
    }
}
