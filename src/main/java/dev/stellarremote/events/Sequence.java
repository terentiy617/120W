package dev.stellarremote.events;

/** Server and client share the same phase offsets, in game ticks. */
public record Sequence(int cinematicTicks) {
    public static final int CHARGE = 54;
    public static final int IMPACT_OFFSET = 15;
    public static final int BEAM = 64;
    public static final int RESIDUAL = 134;

    public int beamStart() { return CHARGE + cinematicTicks; }
    public int impact() { return beamStart() + IMPACT_OFFSET; }
    public int residualStart() { return beamStart() + BEAM; }
    public int end() { return residualStart() + RESIDUAL; }

    public static float smooth(float start, float end, float age) {
        float t = Math.max(0, Math.min(1, (age - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }
}
