package keystrokesmod.utility;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;

import java.util.Random;

/**
 * Client-side camera jitter shared by modules that inject clicks.
 *
 * <p>A call to {@link #jitter(double, double)} picks a small random yaw/pitch
 * offset scaled by the requested intensity, fading back to zero in under a
 * tenth of a second. The optional vibration mode replaces that single bump with
 * a short, rapid oscillation. The render mixins add the current offset to the
 * camera angles only, so the player's rotation, aim, interaction ray traces and
 * movement packets are untouched; the shake is pure rendering and never reaches
 * the server. No shake starts (and any active one is cleared) while a block is
 * being broken.</p>
 */
public final class CameraShake {
    public enum Mode {
        JITTER,
        VIBRATION
    }

    private static final Random RANDOM = new Random();
    private static final long JITTER_DURATION_NANOS = 90000000L;
    private static final long VIBRATION_DURATION_NANOS = 160000000L;
    private static final double VIBRATION_FREQUENCY_HZ = 26.0D;
    private static final float MAX_YAW_DEGREES = 1.0F;
    private static final float MAX_PITCH_DEGREES = 0.8F;

    private static float yaw;
    private static float pitch;
    private static long startNanos;
    private static Mode mode = Mode.JITTER;
    private static double vibrationPhase;

    private CameraShake() {
    }

    /**
     * Starts one short jitter. Called when a module injects a click.
     *
     * @param intensityPercent 0-100; 100 uses the full 1.0/0.8 degree offsets,
     *                         50 (the default) uses the original 0.5/0.4 shake,
     *                         0 is no shake
     * @param chancePercent    0-100 chance that this click shakes at all;
     *                         100 always shakes
     */
    public static void jitter(double intensityPercent, double chancePercent) {
        jitter(intensityPercent, chancePercent, Mode.JITTER);
    }

    public static void jitter(double intensityPercent, double chancePercent, Mode requestedMode) {
        if (isBreakingBlock() || !rollChance(chancePercent)) {
            return;
        }
        double clamped = Double.isFinite(intensityPercent) ? Math.max(0.0D, Math.min(100.0D, intensityPercent)) : 0.0D;
        float scale = (float) (clamped / 100.0D);
        mode = requestedMode == null ? Mode.JITTER : requestedMode;
        yaw = (RANDOM.nextFloat() * 2.0F - 1.0F) * MAX_YAW_DEGREES * scale;
        pitch = (RANDOM.nextFloat() * 2.0F - 1.0F) * MAX_PITCH_DEGREES * scale;
        vibrationPhase = RANDOM.nextDouble() * Math.PI * 2.0D;
        startNanos = System.nanoTime();
    }

    /** Whether the local player is currently breaking a block. */
    public static boolean isBreakingBlock() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.playerController == null) {
            return false;
        }
        if (mc.playerController.getIsHittingBlock()) {
            return true;
        }
        // Covers the wind-up and instant-mine cases where the controller has
        // not marked the block as being hit yet.
        return mc.gameSettings.keyBindAttack.isKeyDown()
                && mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
    }

    public static float getYawOffset() {
        return currentOffset(yaw, 0.0D);
    }

    public static float getPitchOffset() {
        return currentOffset(pitch, Math.PI / 2.0D);
    }

    private static float currentOffset(float offset, double axisPhase) {
        if (isBreakingBlock()) {
            yaw = 0.0F;
            pitch = 0.0F;
            return 0.0F;
        }
        if (mode == Mode.VIBRATION) {
            return vibrationOffset(offset, axisPhase);
        }
        return decay(offset);
    }

    private static float vibrationOffset(float offset, double axisPhase) {
        long elapsed = System.nanoTime() - startNanos;
        if (elapsed >= VIBRATION_DURATION_NANOS) {
            return 0.0F;
        }
        double seconds = elapsed / 1_000_000_000.0D;
        float envelope = 1.0F - (float) elapsed / (float) VIBRATION_DURATION_NANOS;
        double wave = Math.sin(seconds * Math.PI * 2.0D * VIBRATION_FREQUENCY_HZ
                + vibrationPhase + axisPhase);
        return offset * envelope * (float) wave;
    }

    private static boolean rollChance(double chancePercent) {
        if (!Double.isFinite(chancePercent)) {
            return false;
        }
        double chance = Math.max(0.0D, Math.min(100.0D, chancePercent));
        return chance >= 100.0D || RANDOM.nextDouble() * 100.0D < chance;
    }

    private static float decay(float offset) {
        long elapsed = System.nanoTime() - startNanos;
        if (elapsed >= JITTER_DURATION_NANOS) {
            return 0.0F;
        }
        return offset * (1.0F - (float) elapsed / (float) JITTER_DURATION_NANOS);
    }
}
