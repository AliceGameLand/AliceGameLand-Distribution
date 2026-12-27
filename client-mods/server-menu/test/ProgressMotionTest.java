package kr.dreamcraft.menu;

// Run without a game client: javac -d build/test src/ProgressMotion.java test/ProgressMotionTest.java
public class ProgressMotionTest {
    private static void near(float actual, float expected) {
        if (Math.abs(actual - expected) > 0.00001f || !Float.isFinite(actual))
            throw new AssertionError(actual + " != " + expected);
    }

    public static void main(String[] args) {
        ProgressMotion m = new ProgressMotion();
        for (int frame = 0; frame <= 320; frame++) {
            m.update(frame < 70 ? 0 : 1, 10, -1, frame * 10_000_000L);
            near(m.width, 0.35f);
            if (frame % 80 == 0) near(m.left, new float[]{0, .325f, .65f, .325f, 0}[frame / 80]);
            if (m.percent != -1) throw new AssertionError();
        }
        m.update(2, 11, .6f, 3_200_000_000L);
        near(m.oldWidth, .35f);
        near(m.blend, 0);
        for (int i = 1; i <= 30; i++) {
            float value = i < 6 ? .6f : i == 9 ? Float.NaN : i == 10 ? 0 : i == 12 ? .3f : 1;
            m.update(2, 11, value, 3_200_000_000L + i * 10_000_000L);
            near(m.blend, Math.min(1, i / 12f));
            near(m.width, .6f * Math.min(1, i / 18f) + .4f * Math.clamp((i - 6) / 18f, 0, 1));
        }
        if (m.percent != 100) throw new AssertionError();
        m.update(4, 12, -1, 3_510_000_000L);
        near(m.oldWidth, 1);
        near(m.blend, 0);
        near(m.width, .35f);
        m.update(4, 12, 1, 3_520_000_000L);
        m.update(4, 12, 1, 4_520_000_000L);
        near(m.width, 50f / 180);
        m.update(4, 13, .2f, 4_530_000_000L);
        near(m.width, 0);
        for (int fps : new int[]{30, 60, 144}) {
            ProgressMotion bar = new ProgressMotion();
            float last = 0;
            for (int i = 0; i <= fps; i++) {
                long now = i * 1_000_000_000L / fps;
                bar.update(3, 1, i < fps / 2 ? .4f : 1, now);
                if (bar.width < last || bar.percent != (int)(100 * bar.width)) throw new AssertionError();
                near(bar.width, .4f * Math.min(1, now / 180_000_000f)
                    + .6f * Math.clamp((now - 500_000_000L) / 180_000_000f, 0, 1));
                last = bar.width;
            }
            near(last, 1);
        }
    }
}
