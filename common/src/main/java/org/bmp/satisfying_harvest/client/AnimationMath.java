package org.bmp.satisfying_harvest.client;

/** Pure, continuous curves, shared by the renderer and numerical regression tests. */
public final class AnimationMath {
    private AnimationMath() {}
    public static double planting(double progress) {
        double t = Math.clamp(progress, 0, 1) - 1;
        return 0.12 + 0.88 * (1 + 2.15 * t * t * t + 1.15 * t * t);
    }
    public static double growth(double progress, boolean boneMeal) {
        double t = Math.clamp(progress, 0, 1);
        return 1 + (boneMeal ? 0.24 : 0.14) * Math.sin(t * Math.PI * 2) * Math.pow(1 - t, 1.4);
    }
    public static double wind(double seconds, int x, int z, double strength, double speed) {
        double phase = ((x * 73428767L ^ z * 912931L) & 1023) / 1023.0 * Math.PI * 2;
        double wave = seconds * 1.7 * speed - x * 0.19 - z * 0.13;
        return strength * (0.052 * Math.sin(wave) + 0.014 * Math.sin(wave * 1.83 + phase))
                * (0.85 + 0.15 * Math.sin(phase));
    }
    public static double bend(double height, double wind) { return height * height * wind; }
}
