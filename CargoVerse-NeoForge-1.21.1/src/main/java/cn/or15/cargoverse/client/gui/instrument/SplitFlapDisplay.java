package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;

/**
 * A reusable mechanical split-flap instrument assembled from two end caps and one repeated
 * character tile. The slot count is fixed by the instrument while the displayed value may change.
 */
public final class SplitFlapDisplay {
    public static final int TILE_WIDTH = 14;
    public static final int TILE_HEIGHT = 41;
    public static final int MAX_SLOTS = 64;

    private static final ResourceLocation LEFT_END = texture("left_end");
    private static final ResourceLocation MIDDLE = texture("middle");
    private static final ResourceLocation RIGHT_END = texture("right_end");
    private static final double GLYPH_WIDTH = 9.0D;
    private static final double GLYPH_HEIGHT_SCALE = 2.45D;
    private static final double GLYPH_X_OFFSET = 1.0D;
    private static final double GLYPH_Y_OFFSET = 2.0D;
    private static final double TEXT_LAYER_OFFSET = 0.0005D;
    private static final double MIN_VISIBLE_VERTICAL_FACTOR = 0.001D;
    static final long FLIP_DURATION_NANOS = 60_000_000L;
    static final int RANDOM_FLIP_COUNT = 12;
    static final long RANDOM_SEQUENCE_DURATION_NANOS =
        FLIP_DURATION_NANOS * RANDOM_FLIP_COUNT;
    static final long SLOT_STAGGER_NANOS = 200_000_000L;
    private static final String RANDOM_CHARACTERS =
        "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final List<String> RANDOM_GLYPHS = codePoints(RANDOM_CHARACTERS);

    private final int slotCount;
    private final Alignment alignment;
    private final int textColor;
    private final InstrumentInfo info;
    // This cache contains only immutable presentation data, never animation state.
    private final Map<String, List<SlotFrame>> stableValues = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, List<SlotFrame>> entry) {
            return size() > 128;
        }
    };

    /** Creates a right-aligned display using the shared brass accent color. */
    public SplitFlapDisplay(int slotCount) {
        this(slotCount, Alignment.RIGHT, CargoUiPalette.ACCENT,
            InstrumentInfo.localized("split_flap"));
    }

    public SplitFlapDisplay(int slotCount, Alignment alignment) {
        this(slotCount, alignment, CargoUiPalette.ACCENT,
            InstrumentInfo.localized("split_flap"));
    }

    public SplitFlapDisplay(int slotCount, Alignment alignment, int textColor) {
        this(slotCount, alignment, textColor,
            InstrumentInfo.localized("split_flap"));
    }

    public SplitFlapDisplay(int slotCount, Alignment alignment,
                            InstrumentInfo info) {
        this(slotCount, alignment, CargoUiPalette.ACCENT, info);
    }

    public SplitFlapDisplay(int slotCount, Alignment alignment, int textColor,
                            InstrumentInfo info) {
        if (slotCount < 1 || slotCount > MAX_SLOTS) {
            throw new IllegalArgumentException("slotCount must be between 1 and " + MAX_SLOTS);
        }
        this.slotCount = slotCount;
        this.alignment = Objects.requireNonNull(alignment, "alignment");
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    /** Draws this instrument into an ordinary screen rectangle while preserving its authored ratio. */
    public void render(GuiGraphics graphics, Font font, String value,
                       int x, int y, int width, int height) {
        renderGui(graphics, font, stableFrames(value), x, y, width, height);
    }

    /** Draws an animated screen instrument. Keep one state object per rendered instrument. */
    public void renderAnimated(GuiGraphics graphics, Font font, String value,
                               int x, int y, int width, int height,
                               AnimationState animationState) {
        renderGui(graphics, font, animatedFrames(value, animationState),
            x, y, width, height);
    }

    private void renderGui(GuiGraphics graphics, Font font, List<SlotFrame> frames,
                           int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = fit(x, y, width, height);
        RenderSystem.enableBlend();
        drawGuiTile(graphics, LEFT_END, layout, 0);
        for (int index = 0; index < this.slotCount; index++) {
            drawGuiTile(graphics, MIDDLE, layout, index + 1);
        }
        drawGuiTile(graphics, RIGHT_END, layout, this.slotCount + 1);

        SplitFlapFrameRenderer.renderGui(graphics, font, frames, this.textColor,
            (index, unscaledWidth, lineHeight, verticalFactor) ->
                glyphLayout(layout, index + 1, unscaledWidth,
                    lineHeight, verticalFactor));
    }

    /** Draws the same instrument on a world-facing UI surface. */
    public void render(WorldUiRenderContext context, String value,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, stableFrames(value), bounds, outward);
    }

    /** Draws an animated world-facing instrument. Keep one state object per rendered instrument. */
    public void renderAnimated(WorldUiRenderContext context, String value,
                               SurfaceRect bounds, double outward,
                               AnimationState animationState) {
        renderWorld(context, animatedFrames(value, animationState), bounds, outward);
    }

    private void renderWorld(WorldUiRenderContext context, List<SlotFrame> frames,
                             SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = fit(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        drawWorldTile(context, LEFT_END, layout, 0, outward);
        for (int index = 0; index < this.slotCount; index++) {
            drawWorldTile(context, MIDDLE, layout, index + 1, outward);
        }
        drawWorldTile(context, RIGHT_END, layout, this.slotCount + 1, outward);

        SplitFlapFrameRenderer.renderWorld(context, frames, this.textColor,
            outward + TEXT_LAYER_OFFSET,
            (index, unscaledWidth, lineHeight, verticalFactor) ->
                glyphLayout(layout, index + 1, unscaledWidth,
                    lineHeight, verticalFactor));
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, nativeWidth(), nativeHeight()), this.info);
    }

    /** Creates the persistent state required by the animated render overloads. */
    public AnimationState createAnimationState() {
        return new AnimationState(this.slotCount);
    }

    /** Returns the exact per-slot strings the instrument will display. */
    public List<String> displayedCharacters(String value) {
        List<String> source = codePoints(value == null ? "" : value);
        if (source.size() > this.slotCount) {
            int start = switch (this.alignment) {
                case LEFT -> 0;
                case CENTER -> (source.size() - this.slotCount) / 2;
                case RIGHT -> source.size() - this.slotCount;
            };
            source = new ArrayList<>(source.subList(start, start + this.slotCount));
        }

        int padding = this.slotCount - source.size();
        int leading = switch (this.alignment) {
            case LEFT -> 0;
            case CENTER -> padding / 2;
            case RIGHT -> padding;
        };
        List<String> result = new ArrayList<>(Collections.nCopies(this.slotCount, " "));
        for (int index = 0; index < source.size(); index++) {
            result.set(leading + index, source.get(index));
        }
        return List.copyOf(result);
    }

    public int slotCount() {
        return this.slotCount;
    }

    public int nativeWidth() {
        return (this.slotCount + 2) * TILE_WIDTH;
    }

    public int nativeHeight() {
        return TILE_HEIGHT;
    }

    private InstrumentLayout fit(double x, double y,
                                 double width, double height) {
        return InstrumentLayout.fit(x, y, width, height,
            nativeWidth(), nativeHeight());
    }

    private static void drawGuiTile(GuiGraphics graphics, ResourceLocation texture,
                                    InstrumentLayout layout, int tileIndex) {
        layout.drawGuiTexture(graphics, texture,
            tileIndex * TILE_WIDTH, 0, TILE_WIDTH, TILE_HEIGHT,
            TILE_WIDTH, TILE_HEIGHT);
    }

    private static void drawWorldTile(WorldUiRenderContext context, ResourceLocation texture,
                                      InstrumentLayout layout, int tileIndex, double outward) {
        context.drawTexture(texture, tileBounds(layout, tileIndex), outward);
    }

    private static SplitFlapFrameRenderer.Glyph glyphLayout(
        InstrumentLayout layout, int tileIndex, double unscaledWidth,
        double lineHeight, double verticalFactor) {
        double safeWidth = Math.max(1.0D, unscaledWidth);
        double horizontalScale = Math.min(GLYPH_WIDTH * layout.scale() / safeWidth,
            GLYPH_HEIGHT_SCALE * layout.scale());
        double verticalScale = GLYPH_HEIGHT_SCALE * layout.scale() * verticalFactor;
        double centerX = layout.x() + (tileIndex + 0.5D) * TILE_WIDTH * layout.scale()
            + GLYPH_X_OFFSET * layout.scale();
        double top = layout.y() + (TILE_HEIGHT * layout.scale()
            - lineHeight * verticalScale) * 0.5D
            + GLYPH_Y_OFFSET * layout.scale();
        return new SplitFlapFrameRenderer.Glyph(
            centerX - safeWidth * horizontalScale * 0.5D,
            top, horizontalScale, verticalScale);
    }

    private static SurfaceRect tileBounds(InstrumentLayout layout, int tileIndex) {
        return layout.bounds(tileIndex * TILE_WIDTH, 0, TILE_WIDTH, TILE_HEIGHT);
    }

    static List<String> codePoints(String value) {
        return value.codePoints()
            .map(codePoint -> Character.isISOControl(codePoint) ? ' ' : codePoint)
            .mapToObj(codePoint -> new String(Character.toChars(codePoint)))
            .toList();
    }

    synchronized List<SlotFrame> stableFrames(String value) {
        return stableValues.computeIfAbsent(value == null ? "" : value,
            text -> displayedCharacters(text).stream().map(SlotFrame::stable).toList());
    }

    List<SlotFrame> animatedFrames(String value, AnimationState state) {
        Objects.requireNonNull(state, "animationState");
        if (state.slotCount != this.slotCount) {
            throw new IllegalArgumentException("Animation state belongs to a different slot count");
        }
        return state.frames(this, value, System.nanoTime());
    }

    private static ResourceLocation texture(String name) {
        return InstrumentTextures.resolve("split_flap", name);
    }

    public enum Alignment {
        LEFT,
        CENTER,
        RIGHT
    }

    /** Mutable transition state; instantiate once for each independently rendered instrument. */
    public static final class AnimationState {
        private final int slotCount;
        private List<String> targets;
        private final Transition[] transitions;
        private List<SlotFrame> settledFrames;
        private boolean active;
        private long settlesAt;
        private SplitFlapDisplay source;
        private String sourceValue;
        private List<String> sourceCharacters;

        private AnimationState(int slotCount) {
            this.slotCount = slotCount;
            this.transitions = new Transition[slotCount];
        }

        synchronized List<SlotFrame> frames(SplitFlapDisplay display, String value, long nowNanos) {
            String normalized = value == null ? "" : value;
            if (source != display || !normalized.equals(sourceValue)) {
                source = display;
                sourceValue = normalized;
                sourceCharacters = display.displayedCharacters(normalized);
            }
            return frames(sourceCharacters, nowNanos);
        }

        synchronized List<SlotFrame> frames(List<String> requested, long nowNanos) {
            if (requested.size() != this.slotCount) {
                throw new IllegalArgumentException("Animation value does not match the slot count");
            }
            if (this.targets == null) {
                this.targets = List.copyOf(requested);
                this.settledFrames = this.targets.stream().map(SlotFrame::stable).toList();
                return this.settledFrames;
            }
            if (!this.targets.equals(requested)) {
                List<String> previousTargets = this.targets;
                this.targets = List.copyOf(requested);
                this.settledFrames = this.targets.stream().map(SlotFrame::stable).toList();
                int changedSlotOrder = 0;
                for (int index = 0; index < this.slotCount; index++) {
                    String oldCharacter = previousTargets.get(index);
                    String newCharacter = this.targets.get(index);
                    if (!oldCharacter.equals(newCharacter)) {
                        this.transitions[index] = new Transition(oldCharacter,
                            newCharacter,
                            nowNanos + changedSlotOrder * SLOT_STAGGER_NANOS,
                            isAdjacentDigit(oldCharacter, newCharacter)
                                ? TransitionMode.DIGIT_FLIP
                                : TransitionMode.RANDOM_SEQUENCE);
                        changedSlotOrder++;
                    }
                }
                this.active = true;
                this.settlesAt = Long.MIN_VALUE;
                for (Transition transition : transitions) {
                    if (transition != null) {
                        long duration = transition.mode() == TransitionMode.DIGIT_FLIP
                            ? FLIP_DURATION_NANOS : RANDOM_SEQUENCE_DURATION_NANOS;
                        this.settlesAt = Math.max(this.settlesAt, transition.startedNanos() + duration);
                    }
                }
            }

            if (!active) return settledFrames;
            if (nowNanos >= settlesAt) {
                Arrays.fill(transitions, null);
                active = false;
                return settledFrames;
            }

            List<SlotFrame> result = new ArrayList<>(this.slotCount);
            for (int index = 0; index < this.slotCount; index++) {
                result.add(frame(index, nowNanos));
            }
            return List.copyOf(result);
        }

        private SlotFrame frame(int index, long nowNanos) {
            Transition transition = this.transitions[index];
            if (transition == null) return this.settledFrames.get(index);
            if (nowNanos < transition.startedNanos()) {
                return transition.waitingFrame();
            }
            long elapsed = nowNanos - transition.startedNanos();
            if (transition.mode() == TransitionMode.DIGIT_FLIP) {
                if (elapsed < FLIP_DURATION_NANOS) {
                    return flipBetween(transition.from(), transition.to(),
                        elapsed, FLIP_DURATION_NANOS);
                }
            } else {
                if (elapsed < RANDOM_SEQUENCE_DURATION_NANOS) {
                    return randomSequenceFrame(transition, index, elapsed);
                }
            }
            this.transitions[index] = null;
            return this.settledFrames.get(index);
        }

        private static boolean isAdjacentDigit(String oldCharacter,
                                               String newCharacter) {
            if (oldCharacter.length() != 1 || newCharacter.length() != 1) return false;
            char oldDigit = oldCharacter.charAt(0);
            char newDigit = newCharacter.charAt(0);
            if (oldDigit < '0' || oldDigit > '9'
                || newDigit < '0' || newDigit > '9') {
                return false;
            }
            int oldValue = oldDigit - '0';
            int newValue = newDigit - '0';
            return (oldValue + 1) % 10 == newValue
                || (oldValue + 9) % 10 == newValue;
        }

        private static SlotFrame randomSequenceFrame(Transition transition,
                                                     int slotIndex, long elapsed) {
            long flipIndex = elapsed / FLIP_DURATION_NANOS;
            long flipElapsed = elapsed % FLIP_DURATION_NANOS;
            String from = flipIndex == 0L
                ? transition.from()
                : randomCharacter(transition, slotIndex, flipIndex - 1L);
            String to = flipIndex >= RANDOM_FLIP_COUNT - 1L
                ? transition.to()
                : randomCharacter(transition, slotIndex, flipIndex);
            return flipBetween(from, to, flipElapsed, FLIP_DURATION_NANOS);
        }

        private static SlotFrame flipBetween(String from, String to,
                                             long elapsed, long duration) {
            double progress = Math.clamp(elapsed / (double) duration, 0.0D, 1.0D);
            double verticalFactor = Math.abs(1.0D - progress * 2.0D);
            String character = progress < 0.5D ? from : to;
            return SlotFrame.animated(character, verticalFactor);
        }

        private static String randomCharacter(Transition transition,
                                              int slotIndex, long flipIndex) {
            // Same deterministic hash as Objects.hash, without its array and numeric boxing.
            int hash = 31 + transition.from().hashCode();
            hash = 31 * hash + transition.to().hashCode();
            hash = 31 * hash + Long.hashCode(transition.startedNanos());
            hash = 31 * hash + slotIndex;
            hash = 31 * hash + Long.hashCode(flipIndex);
            int characterIndex = Math.floorMod(hash, RANDOM_CHARACTERS.length());
            char candidate = RANDOM_CHARACTERS.charAt(characterIndex);
            if (transition.to().length() == 1 && candidate == transition.to().charAt(0)) {
                characterIndex = (characterIndex + 1) % RANDOM_CHARACTERS.length();
            }
            return RANDOM_GLYPHS.get(characterIndex);
        }
    }

    record SlotFrame(String character, boolean animated, double verticalFactor) {
        private static SlotFrame stable(String character) {
            return new SlotFrame(character, false, 1.0D);
        }

        private static SlotFrame animated(String character, double verticalFactor) {
            return new SlotFrame(character, true, verticalFactor);
        }

        boolean isVisible() {
            return !this.character.isBlank()
                && this.verticalFactor > MIN_VISIBLE_VERTICAL_FACTOR;
        }
    }

    private record Transition(String from, String to, long startedNanos,
                              TransitionMode mode, SlotFrame waitingFrame) {
        Transition(String from, String to, long startedNanos, TransitionMode mode) {
            this(from, to, startedNanos, mode, SlotFrame.stable(from));
        }
    }

    private enum TransitionMode {
        DIGIT_FLIP,
        RANDOM_SEQUENCE
    }

}
