package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.instrument.InstrumentPerformanceScenarios;
import cn.or15.cargoverse.client.preview.PreviewPerformanceScenarios;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.SurfaceTransform;
import com.google.gson.GsonBuilder;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Opt-in, single-JVM CPU/allocation probe. No OpenGL, Font renderer, world sampling or network. */
public final class WorldUiPerformanceEvaluation {
    private static final int SAMPLES = 7, ITERATIONS = 20;
    private static final List<Map<String, Object>> RESULTS = new ArrayList<>();
    private static final com.sun.management.ThreadMXBean THREADS =
        ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean ? bean : null;
    private static volatile long sink;

    private WorldUiPerformanceEvaluation() {}

    public static void main(String[] args) throws Exception {
        if (THREADS != null && THREADS.isThreadAllocatedMemorySupported()) THREADS.setThreadAllocatedMemoryEnabled(true);
        for (int count : new int[] {128, 512, 2048}) hover(count);
        for (int count : new int[] {128, 512, 4096}) text(count);
        glyphPressure();
        visibility();
        InstrumentPerformanceScenarios.run();
        PreviewPerformanceScenarios.run();
        var report = new LinkedHashMap<String, Object>();
        report.put("timestamp", Instant.now().toString());
        report.put("java", System.getProperty("java.runtime.version"));
        report.put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        report.put("cpu", System.getenv("PROCESSOR_IDENTIFIER"));
        report.put("processors", Runtime.getRuntime().availableProcessors());
        report.put("samples", SAMPLES);
        report.put("iterationsPerSample", ITERATIONS);
        report.put("scope", "CPU-only synthetic operations; not a frame benchmark, GPU draw-call measurement or FPS prediction. Text uses a synthetic measurer, not real Font shaping. Preview uses a counting consumer, not BufferBuilder/GPU upload. Ordinary-world hover uses the shared identity-space ray; Sable lookup and transforms remain excluded.");
        report.put("results", RESULTS);
        Path output = Path.of(args[0]);
        Files.createDirectories(output.getParent());
        Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(report));
        System.out.println("CPU surface UI report: " + output);
    }

    /** Each invocation is one declared operation; measurements include only the supplied body. */
    public static Map<String, Object> measure(String name, int units, LongSupplier operation) {
        for (int i = 0; i < 40; i++) sink = operation.getAsLong();
        double[] millis = new double[SAMPLES], allocations = new double[SAMPLES];
        long thread = Thread.currentThread().threadId();
        for (int sample = 0; sample < SAMPLES; sample++) {
            long allocated = allocated(thread), started = System.nanoTime(), checksum = 0;
            for (int i = 0; i < ITERATIONS; i++) checksum += operation.getAsLong();
            long elapsed = System.nanoTime() - started, after = allocated(thread);
            sink = checksum;
            millis[sample] = elapsed / (1_000_000.0 * ITERATIONS);
            allocations[sample] = allocated < 0 || after < 0 ? -1 : (after - allocated) / (double) ITERATIONS;
        }
        Arrays.sort(millis); Arrays.sort(allocations);
        var row = new LinkedHashMap<String, Object>();
        row.put("scenario", name); row.put("units", units);
        row.put("medianMs", millis[SAMPLES / 2]); row.put("minMs", millis[0]); row.put("maxMs", millis[SAMPLES - 1]);
        row.put("medianAllocatedBytes", allocations[SAMPLES / 2]);
        RESULTS.add(row);
        System.out.printf(java.util.Locale.ROOT, "%s [%d]: %.4f ms, %.0f B/op%n",
            name, units, millis[SAMPLES / 2], allocations[SAMPLES / 2]);
        return row;
    }

    private static long allocated(long thread) {
        return THREADS != null && THREADS.isThreadAllocatedMemoryEnabled() ? THREADS.getThreadAllocatedBytes(thread) : -1;
    }

    private static SurfaceAnchor[] panels(int count, boolean distant) {
        var panels = new SurfaceAnchor[count];
        for (int i = 0; i < count; i++) panels[i] = new SurfaceAnchor(new BlockPos(i, 0, 0), "main",
            new Vec3(distant && i >= 8 ? 100 : 0, 0, -i * .0001), new Vec3(1, 0, 0),
            new Vec3(0, -1, 0), new Vec3(0, 0, 1), 1, 1, 128, 128, Direction.SOUTH);
        return panels;
    }

    private static void hover(int count) {
        var eye = new Vec3(.25, -.25, 2);
        var direction = new Vec3(0, 0, -1);
        var regions = new SurfaceRect[8];
        for (int i = 0; i < regions.length; i++) regions[i] = new SurfaceRect((i % 4) * 32, (i / 4) * 64, 32, 64);
        var near = panels(count, false);
        measure("hover/independent-component-rays", count, () -> {
            long found = 0;
            for (var anchor : near) for (var bounds : regions) {
                var hit = SurfaceTransform.rayHit(anchor, eye, direction, 5).orElse(null);
                if (hit != null && bounds.contains(hit.canvasX(), hit.canvasY())) found++;
            }
            return found;
        }).put("planeIntersectionsPerOperation", count * 8);
        measure("hover/shared-fresh-tables", count, () -> {
            var fresh = new WorldUiHoverCache(eye, direction, pos -> WorldUiHoverCache.Space.WORLD);
            long found = 0;
            for (var anchor : near) for (var bounds : regions) {
                var hit = fresh.hit(anchor, 5).orElse(null);
                if (hit != null && bounds.contains(hit.canvasX(), hit.canvasY())) found++;
            }
            return found;
        });
        for (boolean distant : new boolean[] {false, true}) {
            var panels = distant ? panels(count, true) : near;
            var cache = new WorldUiHoverCache(eye, direction, pos -> WorldUiHoverCache.Space.WORLD);
            var row = measure(distant ? "hover/shared-mostly-distant" : "hover/shared-near", count, () -> {
                cache.reset(eye, direction);
                long found = 0;
                for (var anchor : panels) for (var bounds : regions) {
                    var hit = cache.hit(anchor, 5).orElse(null);
                    if (hit != null && bounds.contains(hit.canvasX(), hit.canvasY())) found++;
                }
                return found;
            });
            row.put("planeIntersectionsPerOperation", cache.intersections());
        }
    }

    private static void text(int count) {
        var cache = new WorldUiTextCache();
        var values = new String[count];
        for (int i = 0; i < count; i++) values[i] = "CARGO-" + i;
        var measures = new long[1];
        java.util.function.ToIntFunction<net.minecraft.util.FormattedCharSequence> measurer = sequence -> {
            measures[0]++;
            var width = new int[1];
            sequence.accept((index, style, codepoint) -> { width[0] += 6; return true; });
            return width[0];
        };
        var row = measure("text/literal-working-set", count, () -> {
            long widths = 0;
            for (String value : values) widths += cache.literal(value, Style.EMPTY, measurer).width();
            return widths;
        });
        row.put("syntheticMeasurementsIncludingWarmup", measures[0]);
        row.put("layoutCapacity", WorldUiTextCache.MAX_LAYOUTS);
    }

    private static void visibility() {
        var anchor = panels(1, false)[0];
        var origin = Vec3.ZERO;
        var poses = new Matrix4f[2048];
        var normals = new Matrix3f[2048];
        for (int i = 0; i < poses.length; i++) {
            poses[i] = new Matrix4f().translation(0, 0, i % 2 == 0 ? -4 : -100).rotateY(i % 3 == 0 ? 3.14f : .2f);
            normals[i] = new Matrix3f(poses[i]).normal();
        }
        measure("visibility/mixed-camera-space", poses.length, () -> {
            long readable = 0;
            for (int i = 0; i < poses.length; i++) {
                var visibility = WorldUiVisibility.evaluate(anchor, origin, poses[i], normals[i], 600);
                if (visibility.text(9, 1, -1)) readable++;
            }
            return readable;
        });
        var camera = new Matrix4f().rotationZ(.2f);
        measure("visibility/compose-and-evaluate", poses.length, () -> {
            long readable = 0;
            for (var pose : poses) {
                var view = new Matrix4f(camera).mul(pose);
                var visibility = WorldUiVisibility.evaluate(anchor, origin, view, new Matrix3f(view).normal(), 600);
                if (visibility.text(9, 1, -1)) readable++;
            }
            return readable;
        });
    }

    private static void glyphPressure() {
        var cache = new WorldUiTextCache();
        var names = new String[4096];
        for (int i = 0; i < names.length; i++) names[i] = "CARGO-" + i;
        var glyphs = new String[] {"A", "货", "🚢"};
        var shaped = new int[1];
        java.util.function.ToIntFunction<net.minecraft.util.FormattedCharSequence> measure = sequence -> { shaped[0]++; return 9; };
        var row = measure("text/glyphs-under-label-pressure", names.length, () -> {
            long widths = 0;
            for (String name : names) {
                widths += cache.literal(name, Style.EMPTY, ignored -> 48).width();
                for (String glyph : glyphs) widths += cache.literal(glyph, Style.EMPTY, measure).width();
            }
            return widths;
        });
        row.put("glyphMeasurementsIncludingWarmup", shaped[0]);
        row.put("glyphCapacity", WorldUiTextCache.MAX_GLYPHS);
    }
}
