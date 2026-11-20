package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.navigation.NavigationPidSettings;
import cn.or15.cargoverse.network.OpenNavigationGuideSettingsPacket;
import cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Explicit apply/cancel: closing the screen never accidentally changes the controller. */
public final class NavigationGuideSettingsScreen extends CargoScreen {
    private static final int PANEL_WIDTH = 264;
    private static final int PANEL_HEIGHT = 218;
    private static final int TEXT = 0xFFE8D7B2;
    private static final String[] KEYS = {"p", "i", "d", "dead_zone"};
    private final OpenNavigationGuideSettingsPacket snapshot;
    private final EditBox[] fields = new EditBox[4];
    private Button applyButton;
    private String[] values;
    private NavigationPidSettings validatedSettings;

    public NavigationGuideSettingsScreen(OpenNavigationGuideSettingsPacket snapshot) {
        super(text("title"));
        this.snapshot = snapshot;
        values = values(snapshot.settings());
    }

    @Override protected void init() {
        // Preserve edits when GUI scale or window size changes.
        if (fields[0] != null) for (int index = 0; index < 4; index++) values[index] = fields[index].getValue();
        int left = (width - PANEL_WIDTH) / 2, top = (height - PANEL_HEIGHT) / 2;
        for (int index = 0; index < 4; index++) {
            var field = new EditBox(font, left + 132, top + 31 + index * 27, 118, 20, text(KEYS[index]));
            field.setMaxLength(24);
            field.setFilter(value -> value.matches("[0-9eE+\\-.]*"));
            field.setValue(values[index]);
            field.setTooltip(Tooltip.create(text(KEYS[index] + ".help")));
            field.setResponder(value -> updateApplyButton());
            fields[index] = addRenderableWidget(field);
        }
        applyButton = addRenderableWidget(new CargoGuiButton(left + 14, top + 181, 72, 20, text("apply"), button -> saveAndExit()));
        addRenderableWidget(new CargoGuiButton(left + 96, top + 181, 72, 20, text("reset"), button -> {
            String[] defaults = values(NavigationPidSettings.DEFAULT);
            for (int index = 0; index < 4; index++) fields[index].setValue(defaults[index]);
        }));
        addRenderableWidget(new CargoGuiButton(left + 178, top + 181, 72, 20,
            Component.translatable("gui.cancel"), button -> onClose()));
        updateApplyButton();
        setInitialFocus(fields[0]);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.flush();
        graphics.fill(0, 0, width, height, 0x99000000);
        int left = (width - PANEL_WIDTH) / 2, top = (height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.drawCenteredString(font, title, width / 2, top + 12, TEXT);
        for (int index = 0; index < 4; index++) {
            graphics.drawString(font, text(KEYS[index]), left + 14, top + 37 + index * 27, TEXT, false);
        }
        graphics.drawString(font, text("limits"), left + 14, top + 146, TEXT, false);
        if (parsed() == null) graphics.drawString(font, text("invalid"), left + 14, top + 162, 0xFFFF7777, false);
        // Screen.render invokes the background blur again; render only widgets after the panel/text.
        renderables.forEach(renderable -> renderable.render(graphics, mouseX, mouseY, partialTick));
        graphics.flush();
    }

    private NavigationPidSettings parsed() {
        return validatedSettings;
    }

    private NavigationPidSettings readFields() {
        try {
            return new NavigationPidSettings(Double.parseDouble(fields[0].getValue()),
                Double.parseDouble(fields[1].getValue()), Double.parseDouble(fields[2].getValue()),
                Double.parseDouble(fields[3].getValue()));
        } catch (IllegalArgumentException | NullPointerException exception) {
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
        var settings = parsed();
        if (settings == null) return;
        PacketDistributor.sendToServer(new UpdateNavigationGuideSettingsPacket(snapshot.dimension(), snapshot.pos(),
            settings.p(), settings.i(), settings.d(), settings.deadZone()));
        onClose();
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) { apply(); return true; }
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
