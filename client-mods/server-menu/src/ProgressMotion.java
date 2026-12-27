package kr.dreamcraft.menu;

import java.util.ArrayDeque;

// Render-thread state only. All lengths are fractions of the same track.
final class ProgressMotion {
    private static final long FILL = 180_000_000L;
    private static final long FADE = 120_000_000L;
    private static final long LEG = 1_600_000_000L;
    private record Step(long start, double delta) {}
    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private int stage = -1;
    private int source;
    private long lastFrame, time, phaseStart, changed;
    private float target;
    private boolean pending;

    float left, width, oldLeft, oldWidth, blend;
    int percent;

    void update(int nextStage, int nextSource, float value, long now) {
        // Do not jump across the track when a resource reload blocks rendering.
        boolean fresh = stage < 0 || (source != nextSource && now - lastFrame > 500_000_000L);
        if (!fresh) time += Math.clamp(now - lastFrame, 0L, 50_000_000L);
        lastFrame = now;
        boolean restart = stage != nextStage || source != nextSource;
        // A transient missing sample during a reload must not flash the waiting bar.
        if (!restart && !pending && (!Float.isFinite(value) || value <= 0)) value = target;
        boolean waiting = !Float.isFinite(value) || value <= 0;
        if (fresh || waiting != pending || (restart && !waiting)) {
            oldLeft = left;
            oldWidth = fresh ? 0 : width;
            changed = time;
            if (waiting) phaseStart = time;
            steps.clear();
            target = 0;
        }
        stage = nextStage;
        source = nextSource;
        pending = waiting;
        blend = oldWidth == 0 ? 1 : Math.min(1f, (float)(time - changed) / FADE);
        if (waiting) {
            long cycle = (time - phaseStart) % (2 * LEG);
            double t = (double)Math.min(cycle, 2 * LEG - cycle) / LEG;
            left = 0.65f * ease(t);
            width = 0.35f;
            percent = -1;
            return;
        }

        // Each increment takes 180 ms, even if more callbacks arrive during the ramp.
        value = Math.min(1, value);
        if (value > target) {
            steps.addLast(new Step(time, (double)value - target));
            target = value;
        }
        while (!steps.isEmpty() && time - steps.getFirst().start >= FILL) steps.removeFirst();
        double visible = target;
        for (Step step : steps) visible -= step.delta * (1 - (double)(time - step.start) / FILL);
        left = 0;
        width = (float)Math.clamp(visible, 0, target);
        percent = (int)(width * 100);
    }

    // Invert the launcher's cubic-bezier(.45, 0, .55, 1) for the current time.
    private static float ease(double t) {
        double u = t;
        for (int i = 0; i < 4; i++) {
            double x = u * (1.35 + u * (-1.05 + 0.7 * u));
            u -= (x - t) / (1.35 - 2.1 * u * (1 - u));
        }
        return (float)(u * u * (3 - 2 * u));
    }
}
