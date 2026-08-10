package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** Reusable narrow slider that maps normalized position to a list offset. */
final class CargoVerticalScrollSlider extends AbstractSliderButton {
    private final IntConsumer onChange;
    private int maxOffset;

    CargoVerticalScrollSlider(int x, int y, int width, int height, IntConsumer onChange) {
        super(x, y, width, height, Component.empty(), 0.0D);
        this.onChange = onChange;
    }

    @Override protected void updateMessage() { setMessage(Component.empty()); }
    @Override protected void applyValue() { this.onChange.accept((int) Math.round(this.value * this.maxOffset)); }

    void setMaxOffset(int maxOffset) {
        this.maxOffset = Math.max(0, maxOffset);
        if (this.maxOffset == 0) this.value = 0.0D;
    }

    void syncFromOffset(int offset) {
        this.value = this.maxOffset <= 0 ? 0.0D
            : Math.max(0.0D, Math.min(1.0D, (double) offset / this.maxOffset));
    }
}
