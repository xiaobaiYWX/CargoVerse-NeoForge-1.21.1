package cn.or15.cargoverse.client.worldui.slider;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import cn.or15.cargoverse.network.UpdateWorldUiSliderPacket;
import cn.or15.cargoverse.client.gui.GuiExitKey;
import cn.or15.cargoverse.network.WorldUiSliderSessionPacket;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Create-style transient value board used by packaged world-UI sliders. */
public final class WorldUiSliderValueScreen extends ValueSettingsScreen {
    private static final int HEARTBEAT_INTERVAL_TICKS = 20;

    private final WorldUiSliderSessionPacket session;
    private int heartbeatTicks;
    private boolean finished;

    private WorldUiSliderValueScreen(WorldUiSliderSessionPacket session) {
        super(BlockPos.ZERO, board(session), initialSettings(session),
            ignored -> {}, 0);
        this.session = session;
    }

    public static void open(WorldUiSliderSessionPacket session) {
        Minecraft.getInstance().setScreen(
            new WorldUiSliderValueScreen(session));
    }

    @Override
    public void tick() {
        super.tick();
        if (++this.heartbeatTicks < HEARTBEAT_INTERVAL_TICKS) return;
        this.heartbeatTicks = 0;
        send(this.session.normalized(), false);
    }

    @Override
    protected void saveAndClose(double mouseX, double mouseY) {
        ValueSettings selected = getClosestCoordinate((int)mouseX,
            (int)mouseY);
        this.finished = true;
        send(normalized(selected.value(), this.session.stepCount()), true);
        super.onClose();
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (GuiExitKey.matches(minecraft, keyCode, scanCode)) {
            var window = minecraft.getWindow();
            saveAndClose(minecraft.mouseHandler.xpos() * width / window.getScreenWidth(),
                minecraft.mouseHandler.ypos() * height / window.getScreenHeight());
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (!this.finished) {
            this.finished = true;
            send(this.session.normalized(), true);
        }
        super.onClose();
    }

    private void send(double normalized, boolean complete) {
        PacketDistributor.sendToServer(new UpdateWorldUiSliderPacket(
            this.session.token(), normalized, complete));
    }

    private static ValueSettingsBoard board(
        WorldUiSliderSessionPacket session) {
        return new ValueSettingsBoard(
            Component.translatable("gui.cargoverse.world_ui_slider.title"),
            session.stepCount(), milestoneInterval(session.stepCount()),
            List.of(Component.empty()), new ValueSettingsFormatter(settings ->
                Component.literal(formatValue(session, settings.value()))));
    }

    private static ValueSettings initialSettings(
        WorldUiSliderSessionPacket session) {
        int index = (int)Math.round(session.normalized()
            * session.stepCount());
        return new ValueSettings(0, Math.clamp(index, 0,
            session.stepCount()));
    }

    private static int milestoneInterval(int stepCount) {
        if (stepCount <= 10) return 1;
        if (stepCount <= 50) return 5;
        return 10;
    }

    private static double normalized(int stepIndex, int stepCount) {
        return stepCount == 0 ? 0.0D : Math.clamp(
            stepIndex / (double)stepCount, 0.0D, 1.0D);
    }

    private static String formatValue(WorldUiSliderSessionPacket session,
                                      int stepIndex) {
        double value = session.minimum() + Math.clamp(stepIndex, 0,
            session.stepCount()) * session.step();
        int scale = Math.min(4, Math.max(0, BigDecimal.valueOf(session.step())
            .stripTrailingZeros().scale()));
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
    }
}
