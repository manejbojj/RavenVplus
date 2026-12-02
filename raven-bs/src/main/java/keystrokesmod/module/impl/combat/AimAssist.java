package keystrokesmod.module.impl.combat;

import com.google.gson.JsonObject;
import keystrokesmod.event.ClientRotationEvent;
import keystrokesmod.helper.RotationHelper;
import keystrokesmod.mixin.impl.accessor.IAccessorMouseHelper;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.impl.world.AntiBot;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.RotationUtils;
import keystrokesmod.utility.Utils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class AimAssist extends Module {

    private static final long MOUSE_FREEDOM_GRACE_MS = 200L;
    private static final float MOUSE_FREEDOM_STRENGTH = 0.45F;
    private static final float AIM_SETTLE_DEGREES = 0.35F;
    private static final int MAX_AIM_SAMPLES = 60;

    private SliderSetting mode;
    private SliderSetting strength;
    private SliderSetting smoothing;
    private SliderSetting speed;
    private SliderSetting reactionDelay;
    private SliderSetting multipointHorizontal;
    private SliderSetting multipointVertical;
    private SliderSetting randomization;
    private SliderSetting fov;
    private SliderSetting range;
    private SliderSetting sortMode;

    private ButtonSetting aimInvis;
    private ButtonSetting clickAim;
    private ButtonSetting mouseFreedom;
    private ButtonSetting ignoreTeammates;
    private ButtonSetting ignoreBehindWalls;
    private ButtonSetting ignoreBehindEntities;
    private ButtonSetting stopWhenBreaking;
    private ButtonSetting keepMoveDirection;
    private SliderSetting hoverDelay;
    private ButtonSetting weaponOnly;

    private long miningStartTime = -1;

    private final ArrayDeque<AimSample> aimSamples = new ArrayDeque<>();
    private Entity trackedTarget;
    private boolean trackingInitialized;
    private float trackedYaw;
    private float trackedPitch;
    private long lastManualMouseAt;
    private int lastMode = -1;

    private String[] AIM_MODES = new String[]{"Normal", "Silent"};
    private String[] SORT_MODES = new String[]{"Health", "Angle", "Hurt time", "Distance"};

    public AimAssist() {
        super("Aim Assist", category.combat);
        this.registerSetting(mode = new SliderSetting("Mode", 0, AIM_MODES));
        this.registerSetting(strength = new StrengthSetting());
        strength.setTooltip("Strength percentage. 100% applies half of the previous full aim strength. Speed remains the turn-speed control.");
        this.registerSetting(smoothing = new SliderSetting("Smoothing", "%", 35, 0, 100, 1));
        smoothing.withLegacyProfileKeys("Tracking smoothing");
        smoothing.resetWhenProfileKeyMissing();
        smoothing.setTooltip("Higher values lag and smooth the aim; 0% is immediate.");
        // Speed is the pre-revision turn-speed control; Strength is a separate
        // 0-100 multiplier so existing Speed values keep their original meaning.
        this.registerSetting(speed = new SliderSetting("Speed", 8, 1, 30, 1));
        speed.setTooltip("How quickly the aim approaches the target; Strength scales the final step.");
        this.registerSetting(reactionDelay = new SliderSetting("Reaction delay", " ms", 100, 0, 500, 10));
        this.registerSetting(multipointHorizontal = new SliderSetting("Multipoint horizontal", "%", 0, 0, 100, 1));
        this.registerSetting(multipointVertical = new SliderSetting("Multipoint vertical", "%", 0, 0, 100, 1));
        this.registerSetting(randomization = new SliderSetting("Randomization", "%", 50, 0, 100, 1));
        this.registerSetting(fov = new SliderSetting("FOV", 90.0D, 15.0D, 360.0D, 1.0D));
        this.registerSetting(range = new SliderSetting("Range", 4.5D, 0.0D, 5.0D, 0.1D));
        this.registerSetting(sortMode = new SliderSetting("Sort", 1, SORT_MODES));
        this.registerSetting(ignoreBehindWalls = new ButtonSetting("Ignore behind walls", false));
        this.registerSetting(ignoreBehindEntities = new ButtonSetting("Ignore behind entities", false));
        this.registerSetting(aimInvis = new ButtonSetting("Aim invis", false));
        this.registerSetting(clickAim = new ButtonSetting("Require mouse", true));
        this.registerSetting(mouseFreedom = new ButtonSetting("Mouse freedom", true));
        this.registerSetting(ignoreTeammates = new ButtonSetting("Ignore teammates", true));
        this.registerSetting(stopWhenBreaking = new ButtonSetting("Stop when breaking", false));
        this.registerSetting(keepMoveDirection = new ButtonSetting("Keep move direction", true));
        this.registerSetting(hoverDelay = new SliderSetting("Hover delay", " ms", 100, 0, 500, 10));
        this.registerSetting(weaponOnly = new ButtonSetting("Weapon only", false));
    }

    @Override
    public String getInfo() {
        return AIM_MODES[(int) mode.getInput()];
    }

    @Override
    public void guiUpdate() {
        hoverDelay.setVisible(stopWhenBreaking.isToggled(), this);
        keepMoveDirection.setVisible(mode.getInput() == 1, this);
    }

    @Override
    public void onEnable() {
        resetTracking();
        lastManualMouseAt = 0;
        lastMode = (int) mode.getInput();
        miningStartTime = -1;
    }

    @Override
    public void onDisable() {
        resetTracking();
        lastManualMouseAt = 0;
        lastMode = -1;
        miningStartTime = -1;
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onClientRotation(ClientRotationEvent e) {
        int currentMode = (int) mode.getInput();
        if (lastMode != currentMode) {
            resetTracking();
            lastMode = currentMode;
        }
        if (currentMode == 0) {
            return;
        }
        if (ModuleManager.bedAura != null && ModuleManager.bedAura.shouldOverrideMouseOver()) {
            resetTracking();
            return;
        }
        if (ModuleManager.killAura != null && ModuleManager.killAura.isEnabled() && KillAura.target != null) {
            resetTracking();
            return;
        }
        if (!conditionsMet()) {
            resetTracking();
            return;
        }
        Entity en = getEnemy(true);
        if (en == null) {
            resetTracking();
            return;
        }

        float baseYaw = e.yaw != null ? e.yaw : RotationUtils.serverRotations[0];
        float basePitch = e.pitch != null ? e.pitch : RotationUtils.serverRotations[1];
        float[] rot = getAssistedRotation(en, baseYaw, basePitch, System.currentTimeMillis());
        if (rot == null) {
            return;
        }
        RotationHelper.get().forceMovementFix = true;
        RotationHelper.get().setServerRelativeMovementInputs(!keepMoveDirection.isToggled());
        e.yaw = rot[0];
        e.pitch = rot[1];
    }

    @Override
    public void onUpdate() {
        int currentMode = (int) mode.getInput();
        if (lastMode != currentMode) {
            resetTracking();
            lastMode = currentMode;
        }
        if (currentMode == 1) {
            return;
        }
        if (ModuleManager.killAura != null && ModuleManager.killAura.isEnabled() && KillAura.target != null) {
            resetTracking();
            return;
        }
        if (!conditionsMet()) {
            resetTracking();
            return;
        }
        Entity en = getEnemy(false);
        if (en == null) {
            resetTracking();
            return;
        }

        float baseYaw = mc.thePlayer.rotationYaw;
        float basePitch = mc.thePlayer.rotationPitch;
        float[] rot = getAssistedRotation(en, baseYaw, basePitch, System.currentTimeMillis());
        if (rot == null) {
            return;
        }
        mc.thePlayer.rotationYaw = rot[0];
        mc.thePlayer.rotationPitch = rot[1];
    }

    /**
     * Builds the next assisted rotation from a delayed, smoothed target point.
     * Returns null when there is no valid aim point for this tick.
     */
    private float[] getAssistedRotation(Entity target, float baseYaw, float basePitch, long now) {
        boolean newTarget = target != trackedTarget;
        if (newTarget) {
            aimSamples.clear();
            trackingInitialized = false;
            trackedTarget = target;
        }

        double multipointH = multipointHorizontal.getInput();
        double multipointV = multipointVertical.getInput();
        boolean useBackup = ignoreBehindWalls.isToggled() || ignoreBehindEntities.isToggled();
        Vec3 aimPoint = useBackup
                ? RotationUtils.getAimPointWithBackup(target, multipointH, multipointV, range.getInput(),
                        !ignoreBehindWalls.isToggled(), !ignoreBehindEntities.isToggled())
                : RotationUtils.getAimPoint(target, multipointH, multipointV);
        if (aimPoint == null) {
            return null;
        }

        addAimSample(aimPoint, now, newTarget);
        Vec3 delayedPoint = getDelayedAimPoint(now);
        if (delayedPoint == null) {
            return null;
        }

        float[] desired = RotationUtils.getRotationsToPoint(
                delayedPoint.xCoord, delayedPoint.yCoord, delayedPoint.zCoord, baseYaw, basePitch);
        if (desired == null) {
            return null;
        }

        if (!trackingInitialized) {
            trackedYaw = baseYaw;
            trackedPitch = basePitch;
            trackingInitialized = true;
        }

        float smoothing = (float) (this.smoothing.getInput() / 100.0D);
        float alpha = 1.0F - 0.9F * smoothing;
        trackedYaw += MathHelper.wrapAngleTo180_float(desired[0] - trackedYaw) * alpha;
        trackedPitch += (desired[1] - trackedPitch) * alpha;
        trackedPitch = RotationUtils.clampPitch(trackedPitch);

        // The new Strength percentage is intentionally half-strength: the
        // displayed 100% is 50% of the old full-strength behaviour.
        float configuredStrength = (float) (this.strength.getInput() / 100.0D);
        configuredStrength = Math.max(0.0F, Math.min(1.0F, configuredStrength)) * 0.5F;
        float manualStrength = 1.0F;
        if (mouseFreedom.isToggled() && now - lastManualMouseAt < MOUSE_FREEDOM_GRACE_MS) {
            manualStrength = MOUSE_FREEDOM_STRENGTH;
        }
        return stepTowards(baseYaw, basePitch, trackedYaw, trackedPitch,
                manualStrength * configuredStrength);
    }

    /**
     * Deliberately gentle step curve: lower effective strength than the old
     * speed / 30 linear ramp, with a small settle radius so the view is not
     * pinned robotically onto the target.
     */
    private float[] stepTowards(float baseYaw, float basePitch, float targetYaw, float targetPitch, float strength) {
        float deltaYaw = MathHelper.wrapAngleTo180_float(targetYaw - baseYaw);
        float deltaPitch = targetPitch - basePitch;
        float magnitude = (float) MathHelper.sqrt_double(deltaYaw * deltaYaw + deltaPitch * deltaPitch);
        if (magnitude <= AIM_SETTLE_DEGREES) {
            return new float[]{baseYaw, RotationUtils.clampPitch(basePitch)};
        }

        float t = (float) speed.getInput() / 30.0F;
        float stepSize = t * t * 140.0F;

        float proximity = Math.min(1.0F, magnitude / 18.0F);
        stepSize *= 0.55F + 0.45F * proximity;

        float randomizationPercent = (float) randomization.getInput();
        float rangeVal = 0.6F * (randomizationPercent / 100.0F);
        if (rangeVal > 0.001F) {
            stepSize *= 1.0F - rangeVal / 2.0F + (float) (Math.random() * rangeVal);
        }

        // Scale after the cap so mouse freedom also yields on small errors;
        // scaling beforehand would allow min(step, error) to correct 100% of
        // a fine-aim offset and defeat the freedom entirely.
        float stepLength = Math.min(stepSize, magnitude)
                * Math.max(0.0F, Math.min(1.0F, strength));
        float scale = stepLength / magnitude;
        return new float[]{
                baseYaw + deltaYaw * scale,
                RotationUtils.clampPitch(basePitch + deltaPitch * scale)
        };
    }

    /**
     * Tracks real mouse deltas once per rendered frame. This is strictly input
     * from the mouse, so other rotation modules cannot accidentally trigger
     * mouse freedom.
     */
    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent e) {
        if (!(mc.mouseHelper instanceof IAccessorMouseHelper)) {
            return;
        }
        IAccessorMouseHelper mouse = (IAccessorMouseHelper) mc.mouseHelper;
        if (mouse.getDeltaX() != 0 || mouse.getDeltaY() != 0) {
            lastManualMouseAt = System.currentTimeMillis();
        }
    }

    private void addAimSample(Vec3 point, long now, boolean seedDelay) {
        if (seedDelay && reactionDelay.getInput() > 0.0D) {
            aimSamples.addLast(new AimSample(now - Math.round(reactionDelay.getInput()),
                    point.xCoord, point.yCoord, point.zCoord));
        }
        if (!aimSamples.isEmpty() && now - aimSamples.peekLast().time < 5L) {
            aimSamples.removeLast();
        }
        aimSamples.addLast(new AimSample(now, point.xCoord, point.yCoord, point.zCoord));
        while (aimSamples.size() > MAX_AIM_SAMPLES
                || (aimSamples.size() > 1 && now - aimSamples.peekFirst().time > 1500L)) {
            aimSamples.removeFirst();
        }
    }

    /**
     * Returns the target point from {@code reactionDelay} milliseconds ago.
     * Linear interpolation between ticks keeps the lagged point from stepping.
     */
    private Vec3 getDelayedAimPoint(long now) {
        if (aimSamples.isEmpty()) {
            return null;
        }
        double delay = reactionDelay.getInput();
        if (delay <= 0.0D) {
            AimSample latest = aimSamples.peekLast();
            return new Vec3(latest.x, latest.y, latest.z);
        }

        long targetTime = now - Math.round(delay);
        AimSample previous = null;
        for (AimSample sample : aimSamples) {
            if (sample.time >= targetTime) {
                if (previous == null || sample.time == previous.time) {
                    return new Vec3(sample.x, sample.y, sample.z);
                }
                double fraction = (double) (targetTime - previous.time) / (double) (sample.time - previous.time);
                fraction = Math.max(0.0D, Math.min(1.0D, fraction));
                return new Vec3(
                        previous.x + (sample.x - previous.x) * fraction,
                        previous.y + (sample.y - previous.y) * fraction,
                        previous.z + (sample.z - previous.z) * fraction);
            }
            previous = sample;
        }

        AimSample oldest = aimSamples.peekFirst();
        return new Vec3(oldest.x, oldest.y, oldest.z);
    }

    private void resetTracking() {
        aimSamples.clear();
        trackedTarget = null;
        trackingInitialized = false;
    }

    private Entity getEnemy(boolean silentMode) {
        final int fovVal = (int) this.fov.getInput();
        float viewYaw = mc.thePlayer.rotationYaw;
        if (silentMode) {
            Float serverYaw = RotationHelper.get().getServerYaw();
            if (serverYaw != null) {
                viewYaw = serverYaw;
            }
        }

        List<EntityPlayer> candidates = new ArrayList<>();
        for (EntityPlayer entityPlayer : mc.theWorld.playerEntities) {
            if (entityPlayer == mc.thePlayer || entityPlayer.deathTime != 0) {
                continue;
            }
            if (Utils.isFriended(entityPlayer)) {
                continue;
            }
            if (ignoreTeammates.isToggled() && Utils.isTeammate(entityPlayer)) {
                continue;
            }
            if (!aimInvis.isToggled() && entityPlayer.isInvisible()) {
                continue;
            }
            if (RotationUtils.distanceSqFromEyeToClosestOnAABB(entityPlayer) > range.getInput() * range.getInput()) {
                continue;
            }
            if (AntiBot.isBot(entityPlayer)) {
                continue;
            }
            if (fovVal != 360) {
                float angleToEntity = RotationUtils.angle(entityPlayer.posX, entityPlayer.posZ);
                if (!Utils.inFov(viewYaw, (float) fovVal, angleToEntity)) {
                    continue;
                }
            }
            candidates.add(entityPlayer);
        }

        if (candidates.isEmpty()) {
            return null;
        }

        Comparator<EntityPlayer> primary;
        switch ((int) sortMode.getInput()) {
            case 0: // Health (lower first)
                primary = Comparator.comparingDouble(p -> p.getHealth() + p.getAbsorptionAmount());
                break;
            case 1: // Angle (smaller first) - use local player view, not server rotations
                primary = Comparator.comparingDouble(p -> {
                    double yawDelta = Math.abs(Utils.aimDifference(p, false));
                    double pitchDelta = Math.abs(Utils.pitchDifference(p, false));
                    return yawDelta + pitchDelta;
                });
                break;
            case 2: // Hurt time (lower first)
                primary = Comparator.<EntityPlayer>comparingInt(p -> p.hurtTime);
                break;
            case 3: // Distance (closer first)
                primary = Comparator.comparingDouble(p -> mc.thePlayer.getDistanceSqToEntity(p));
                break;
            default:
                primary = Comparator.comparingDouble(p -> {
                    double yawDelta = Math.abs(Utils.aimDifference(p, false));
                    double pitchDelta = Math.abs(Utils.pitchDifference(p, false));
                    return yawDelta + pitchDelta;
                });
        }
        candidates.sort(primary.thenComparingDouble(p -> mc.thePlayer.getDistanceSqToEntity(p)));

        if (ignoreBehindWalls.isToggled() || ignoreBehindEntities.isToggled()) {
            double multipointH = multipointHorizontal.getInput();
            double multipointV = multipointVertical.getInput();
            double rangeVal = range.getInput();
            boolean allowThroughBlocks = !ignoreBehindWalls.isToggled();
            boolean allowThroughEntities = !ignoreBehindEntities.isToggled();
            for (EntityPlayer candidate : candidates) {
                if (RotationUtils.hasValidAimPoint(candidate, multipointH, multipointV, rangeVal, allowThroughBlocks, allowThroughEntities)) {
                    return candidate;
                }
            }
            return null;
        }

        return candidates.get(0);
    }

    private boolean conditionsMet() {
        if (mc.currentScreen != null || !mc.inGameHasFocus) {
            return false;
        }
        if (weaponOnly.isToggled() && !Utils.holdingWeapon()) {
            return false;
        }
        if (clickAim.isToggled() && !Mouse.isButtonDown(0)) {
            return false;
        }
        if (stopWhenBreaking.isToggled() && Utils.isMining()) {
            if (miningStartTime == -1) {
                miningStartTime = System.currentTimeMillis();
            }
            long elapsed = System.currentTimeMillis() - miningStartTime;
            if (elapsed >= hoverDelay.getInput()) {
                return false;
            }
        } else {
            miningStartTime = -1;
        }
        return true;
    }

    /**
     * Strength is stored as a 0-100 display value. A legacy profile can hold
     * a Strength value on the old half-scale; it is doubled only when the new
     * Smoothing key is absent, then clamped. Profiles with no Strength key at
     * all get the new default instead of inheriting a previous profile value.
     */
    private static final class StrengthSetting extends SliderSetting {
        private static final double DEFAULT_STRENGTH = 100.0D;
        private static final String CURRENT_SMOOTHING_KEY = "Smoothing";

        StrengthSetting() {
            super("Strength", "%", DEFAULT_STRENGTH, 0.0D, 100.0D, 1.0D);
        }

        @Override
        public void loadProfile(JsonObject data) {
            if (data == null) {
                return;
            }
            String key = getProfileKey();
            if (!data.has(key) || !data.get(key).isJsonPrimitive()
                    || !data.get(key).getAsJsonPrimitive().isNumber()) {
                // Old profiles had no Strength setting; do not inherit a
                // previous profile's value when loading one.
                setValue(DEFAULT_STRENGTH);
                return;
            }

            double value;
            try {
                value = data.get(key).getAsDouble();
            }
            catch (Exception ignored) {
                setValue(DEFAULT_STRENGTH);
                return;
            }
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                setValue(DEFAULT_STRENGTH);
                return;
            }

            // A profile without the new Smoothing key predates this revision;
            // its Strength value used half the displayed scale.
            boolean legacyProfile = !data.has(CURRENT_SMOOTHING_KEY);
            if (legacyProfile) {
                value *= 2.0D;
            }
            setValue(value);
        }
    }

    private static final class AimSample {
        final long time;
        final double x;
        final double y;
        final double z;

        AimSample(long time, double x, double y, double z) {
            this.time = time;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}
