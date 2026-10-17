package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiPerformanceEvaluation;

/** Test-side access to package-local geometry/state; no benchmark API in the shipped mod. */
public final class InstrumentPerformanceScenarios {
    private InstrumentPerformanceScenarios() {}

    public static void run() {
        for (int count : new int[] {128, 512, 2048}) {
            var created = new int[1];
            var states = new InstrumentStateCache<long[]>(256, key -> { created[0]++; return new long[] {key}; });
            var row = WorldUiPerformanceEvaluation.measure("animation/active-state-lookup", count, () -> {
                long sum = 0;
                for (int i = 0; i < count; i++) sum += states.stateFor(i)[0];
                return sum;
            });
            row.put("statesCreatedIncludingWarmup", created[0]);
            row.put("activeStates", states.size());
        }
        for (int workingSet : new int[] {1, 256, 1024}) {
            var row = WorldUiPerformanceEvaluation.measure("attitude/mesh-working-set", workingSet, () -> {
                long quads = 0;
                for (int i = 0; i < workingSet; i++)
                    quads += AttitudeIndicatorGeometry.mesh(i % 360 - 180, i / 360 - 1).size();
                return quads;
            });
            row.put("meshCapacity", 512);
            row.put("representativeQuads", AttitudeIndicatorGeometry.mesh(30, 10).size());
        }
        for (int workingSet : new int[] {1, 256, 1024}) {
            var instrument = new AttitudeIndicator();
            var states = new AttitudeIndicator.RenderState[workingSet];
            for (int i = 0; i < states.length; i++) states[i] = instrument.createRenderState();
            var row = WorldUiPerformanceEvaluation.measure("attitude/instance-mesh-working-set", workingSet, () -> {
                long quads = 0;
                for (int i = 0; i < workingSet; i++) quads += states[i].mesh(i % 360 - 180, i / 360 - 1).size();
                return quads;
            });
            row.put("retainedMeshReferences", workingSet);
        }
        var display = new SplitFlapDisplay(16);
        var state = display.createAnimationState();
        state.frames(display, "CARGO", 0);
        var stable = state.frames(display, "CARGO", 10_000_000_000L);
        WorldUiPerformanceEvaluation.measure("flap/settled-2048-displays", 2048, () -> {
            long reused = 0;
            for (int i = 0; i < 2048; i++)
                if (state.frames(display, "CARGO", 10_000_000_000L) == stable) reused++;
            return reused;
        });
        var changing = new SplitFlapDisplay.AnimationState[2048];
        for (int i = 0; i < changing.length; i++) changing[i] = display.createAnimationState();
        var frame = new long[1];
        var values = new String[] {"CARGO", "FREIGHT"};
        var row = WorldUiPerformanceEvaluation.measure("flap/changing-2048-displays", changing.length, () -> {
            long tick = frame[0]++, glyphs = 0;
            for (int i = 0; i < changing.length; i++)
                glyphs += changing[i].frames(display, values[(int) ((tick / 15 + i) % 2)], tick * 16_666_667L).size();
            return glyphs;
        });
        row.put("slotsPerDisplay", 16);
        row.put("targetChangeIntervalMillis", 250);
    }
}
