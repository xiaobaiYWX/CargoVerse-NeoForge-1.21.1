package cn.or15.cargoverse.client.gui;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemCargoIconHitTest {
    @Test
    void includesTopLeftAndExcludesRightAndBottomEdges() {
        var pose = new Matrix4f();
        assertTrue(ItemCargoIcon.isHovered(pose, 5, 8, 16, 5, 8));
        assertTrue(ItemCargoIcon.isHovered(pose, 5, 8, 16, 20.9, 23.9));
        assertFalse(ItemCargoIcon.isHovered(pose, 5, 8, 16, 21, 8));
        assertFalse(ItemCargoIcon.isHovered(pose, 5, 8, 16, 5, 24));
        assertFalse(ItemCargoIcon.isHovered(pose, 5, 8, 16, 4.9, 8));
    }

    @Test
    void followsContainerTranslationAndMapPanelScaleWithoutMovingThePose() {
        var pose = new Matrix4f().translate(100, 60, 200).scale(0.5F, 0.5F, 1);
        var before = new Matrix4f(pose);
        assertTrue(ItemCargoIcon.isHovered(pose, 10, 20, 16, 105, 70));
        assertFalse(ItemCargoIcon.isHovered(pose, 10, 20, 16, 113, 70));
        assertFalse(ItemCargoIcon.isHovered(pose, 10, 20, 16, 105, 78));
        assertEquals(before, pose);
    }

    @Test
    void hiddenOrDegenerateIconsCannotHover() {
        assertFalse(ItemCargoIcon.isHovered(new Matrix4f(), 0, 0, 0, 0, 0));
        assertFalse(ItemCargoIcon.isHovered(new Matrix4f().scale(0), 0, 0, 16, 0, 0));
        assertFalse(ItemCargoIcon.isHovered(new Matrix4f(), 0, 0, 16, Double.NaN, 0));
    }
}
