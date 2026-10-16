package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.trademap.TradeMapView;
import cn.or15.cargoverse.client.trademap.TradeMapViewHost;
import cn.or15.cargoverse.navigation.NavigationGuideConfiguration;
import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.network.OpenNavigationGuideMapPacket;
import cn.or15.cargoverse.network.UpdateNavigationGuideDestinationPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.Objects;

/** Immediate destination editor for one nearby guide. Closing does not clear its target. */
public final class NavigationGuideMapScreen extends Screen
    implements TradeMapViewHost {
    private final OpenNavigationGuideMapPacket snapshot;
    private NavigationTarget destination;
    private Component destinationLabel;
    private TradeMapView map;
    private Button centerButton;
    private Button clearButton;

    public NavigationGuideMapScreen(OpenNavigationGuideMapPacket snapshot) {
        super(text("title"));
        this.snapshot = snapshot;
        destination = snapshot.destination();
        updateDestinationLabel();
    }

    @Override protected void init() {
        if (map == null) {
            map = TradeMapClient.createInstrumentView(() -> destination, this::select);
            if (destination != null) map.centerOnPosition(destination.position());
        }
        map.setBounds(16, 40, width - 32, height - 70);
        centerButton = addRenderableWidget(Button.builder(text("center"), button -> {
            if (!map.focusNavigationDestination() && destination != null) map.centerOnPosition(destination.position());
        }).bounds(width - 184, 13, 66, 20).build());
        clearButton = addRenderableWidget(Button.builder(text("clear"), button -> select(null))
            .bounds(width - 114, 13, 66, 20).build());
        addRenderableWidget(Button.builder(Component.literal("×"), button -> onClose())
            .bounds(width - 44, 13, 28, 20).build());
        centerButton.setTooltip(Tooltip.create(text("center")));
        clearButton.setTooltip(Tooltip.create(text("clear")));
        updateButtons();
    }

    private void select(NavigationTarget target) {
        if (!canEdit()) { onClose(); return; }
        if (Objects.equals(destination, target)) return;
        destination = target;
        updateDestinationLabel();
        PacketDistributor.sendToServer(new UpdateNavigationGuideDestinationPacket(
            snapshot.dimension(), snapshot.pos(), target));
        updateButtons();
    }

    private void updateButtons() {
        centerButton.active = destination != null;
        clearButton.active = destination != null;
    }

    private boolean canEdit() {
        return minecraft != null && NavigationGuideConfiguration.accessibleGuide(
            minecraft.player, snapshot.dimension(), snapshot.pos()) != null;
    }

    private void updateDestinationLabel() {
        destinationLabel = destination == null
            ? Component.translatable("display.cargoverse.navigation_guide.unset")
            : text("destination", destination.displayName());
    }

    @Override public void tick() {
        if (!canEdit()) onClose();
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Blur only the world, before drawing any map/text/widgets.
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.flush();
        UiSkin.drawCargoVersePanel(graphics, 8, 8, width - 16, height - 16);
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), Math.max(1, width - 212)),
            16, 19, 0xFFE8D7B2, false);
        map.render(graphics, font, mouseX, mouseY);
        graphics.drawString(font, font.plainSubstrByWidth(destinationLabel.getString(), width - 32),
            16, height - 23, 0xFFE8D7B2, false);
        renderables.forEach(renderable -> renderable.render(graphics, mouseX, mouseY, partialTick));
        graphics.flush();
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX, mouseY, button) || map.mouseClicked(mouseX, mouseY, button);
    }
    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        return map.mouseDragged(mouseX, mouseY, button, dx, dy);
    }
    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) {
        map.stopDragging();
        return super.mouseReleased(mouseX, mouseY, button);
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        return map.mouseScrolled(mouseX, mouseY, dx, dy);
    }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_E
            || minecraft.options.keyInventory.matches(key, scanCode)) { onClose(); return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }
    @Override public void removed() { if (map != null) map.stopDragging(); super.removed(); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isTradeMapExpanded() { return true; }

    private static Component text(String key, Object... arguments) {
        return Component.translatable("screen.cargoverse.navigation_guide.map." + key, arguments);
    }
}
