package keystrokesmod.module.impl.combat;

import keystrokesmod.module.CommandRangeProvider;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.RotationUtils;
import keystrokesmod.utility.Utils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.List;

public class Reach extends Module implements CommandRangeProvider {
    public static SliderSetting min;
    public static SliderSetting max;
    public static ButtonSetting weaponOnly;
    public static ButtonSetting movingOnly;
    public static ButtonSetting sprintOnly;
    public static ButtonSetting hitThroughBlocks;
    public static ButtonSetting chanceAboveLowest;
    public static SliderSetting chance;

    public Reach() {
        super("Reach", category.combat, 0);
        this.registerSetting(min = new SliderSetting("Min", 3.1D, 3.0D, 6.0D, 0.05D));
        this.registerSetting(max = new SliderSetting("Max", 3.3D, 3.0D, 6.0D, 0.05D));
        this.registerSetting(weaponOnly = new ButtonSetting("Weapon only", false));
        this.registerSetting(movingOnly = new ButtonSetting("Moving only", false));
        this.registerSetting(sprintOnly = new ButtonSetting("Sprint only", false));
        this.registerSetting(hitThroughBlocks = new ButtonSetting("Hit through blocks", false));
        this.registerSetting(chanceAboveLowest = new ButtonSetting("Chance above lowest", false));
        chanceAboveLowest.resetWhenProfileKeyMissing();
        chanceAboveLowest.setTooltip("Keeps reach at the minimum, then rolls a value above it at the configured chance. The separate Chance of above lowest reach module takes precedence if enabled.");
        this.registerSetting(chance = new SliderSetting("Chance", "%", 50.0D, 0.0D, 100.0D, 1.0D));
        chance.resetWhenProfileKeyMissing();
        chance.visible = false;
        chance.setTooltip("Chance for a click to use a reach above the minimum. Used when Chance above lowest is on.");
        this.closetModule = true;
    }

    @Override
    public void guiUpdate() {
        Utils.correctValue(min, max);
        chance.setVisible(chanceAboveLowest.isToggled(), this);
    }

    @Override
    public SliderSetting[] getCommandRange() {
        return new SliderSetting[]{min, max};
    }

    @SubscribeEvent
    public void onMouse(MouseEvent ev) {
        if (ev.button >= 0 && ev.buttonstate && Utils.nullCheck()) {
            call();
        }
    }

    public static boolean call() {
        if (!Utils.nullCheck()) {
            return false;
        }
        else if (isExternalChanceActive()) {
            return false;
        }
        else if (!isAnyReachActive()) {
            return false;
        }
        else if (weaponOnly.isToggled() && !Utils.holdingWeapon()) {
            return false;
        }
        else if (movingOnly.isToggled() && (double) mc.thePlayer.moveForward == 0.0D && (double) mc.thePlayer.moveStrafing == 0.0D) {
            return false;
        }
        else if (sprintOnly.isToggled() && !mc.thePlayer.isSprinting()) {
            return false;
        }
        else {
            if (!hitThroughBlocks.isToggled() && isLookingAtBlock()) {
                return false;
            }

            return applyReach(sampleActiveReach());
        }
    }

    /** Whether the crosshair is currently over a non-air block. */
    public static boolean isLookingAtBlock() {
        if (mc.objectMouseOver == null || mc.theWorld == null) {
            return false;
        }
        BlockPos pos = mc.objectMouseOver.getBlockPos();
        return pos != null && mc.theWorld.getBlockState(pos).getBlock() != Blocks.air;
    }

    /** Whether the standalone chance-based reach module is controlling clicks. */
    public static boolean isExternalChanceActive() {
        return ModuleManager.reachChance != null && ModuleManager.reachChance.isEnabled();
    }

    /** Whether Reach's own chance-above-lowest mode is active. */
    public static boolean isOwnChanceActive() {
        return ModuleManager.reach != null
                && ModuleManager.reach.isEnabled()
                && chanceAboveLowest != null
                && chanceAboveLowest.isToggled();
    }

    /** Whether either chance implementation is currently controlling clicks. */
    public static boolean isChanceActive() {
        return isExternalChanceActive() || isOwnChanceActive();
    }

    /** Whether either reach module is currently controlling clicks. */
    public static boolean isAnyReachActive() {
        return (ModuleManager.reach != null && ModuleManager.reach.isEnabled())
                || (ModuleManager.reachChance != null && ModuleManager.reachChance.isEnabled());
    }

    /**
     * Samples the reach that click handling should use. The standalone chance
     * module takes precedence when both reach modules are enabled.
     */
    public static double sampleActiveReach() {
        if (isExternalChanceActive()) {
            return ReachChance.sampleReach();
        }
        if (ModuleManager.reach != null && ModuleManager.reach.isEnabled()) {
            if (chanceAboveLowest != null && chanceAboveLowest.isToggled()) {
                return sampleChanceReach(min.getInput(), max.getInput(), chance.getInput());
            }
            return Utils.getRandomValue(min, max, Utils.getRandom());
        }
        return 3.0D;
    }

    /**
     * Returns the minimum reach unless the chance roll succeeds, in which case
     * it returns a value at least one slider step above the minimum.
     */
    public static double sampleChanceReach(double minimum, double maximum, double chancePercent) {
        double lowest = Math.min(minimum, maximum);
        double highest = Math.max(minimum, maximum);
        if (highest <= lowest) {
            return lowest;
        }

        double chance = Double.isFinite(chancePercent)
                ? Math.max(0.0D, Math.min(100.0D, chancePercent))
                : 0.0D;
        if (Utils.getRandom().nextDouble() * 100.0D >= chance) {
            return lowest;
        }

        double above = Math.min(highest, lowest + 0.05D);
        if (above >= highest) {
            return highest;
        }
        return above + Utils.getRandom().nextDouble() * (highest - above);
    }

    /**
     * Applies a specific reach to the current look vector. Both reach modules
     * share the same raycast and hit handling.
     */
    public static boolean applyReach(double reach) {
        Object[] entity = getEntity(reach, 0.0D, null);
        if (entity == null) {
            return false;
        }
        Entity en = (Entity) entity[0];
        mc.objectMouseOver = new MovingObjectPosition(en, (Vec3) entity[1]);
        mc.pointedEntity = en;
        return true;
    }

    public static Object[] getEntity(double reach, double expand, float[] rotations) {
        Entity zz2 = mc.getRenderViewEntity();
        Entity entity = null;
        if (zz2 == null) {
            return null;
        } else {
            Vec3 zz3 = zz2.getPositionEyes(1.0F);
            Vec3 zz4;
            if (rotations != null) {
                zz4 = RotationUtils.getVectorForRotation(rotations[1], rotations[0]);
            }
            else {
                zz4 = zz2.getLook(1.0F);
            }
            Vec3 zz5 = zz3.addVector(zz4.xCoord * reach, zz4.yCoord * reach, zz4.zCoord * reach);
            Vec3 hitVec = null;
            List zz8 = mc.theWorld.getEntitiesWithinAABBExcludingEntity(zz2, zz2.getEntityBoundingBox().addCoord(zz4.xCoord * reach, zz4.yCoord * reach, zz4.zCoord * reach).expand(1.0D, 1.0D, 1.0D));
            double zz9 = reach;

            for (int zz10 = 0; zz10 < zz8.size(); ++zz10) {
                Entity zz11 = (Entity) zz8.get(zz10);
                if (zz11.canBeCollidedWith()) {
                    float ex = (float) ((double) zz11.getCollisionBorderSize() * HitBox.getExpand(zz11));
                    AxisAlignedBB zz13 = zz11.getEntityBoundingBox().expand(ex, ex, ex);
                    zz13 = zz13.expand(expand, expand, expand);
                    MovingObjectPosition zz14 = zz13.calculateIntercept(zz3, zz5);
                    if (zz13.isVecInside(zz3)) {
                        if (0.0D < zz9 || zz9 == 0.0D) {
                            entity = zz11;
                            hitVec = zz14 == null ? zz3 : zz14.hitVec;
                            zz9 = 0.0D;
                        }
                    } else if (zz14 != null) {
                        double zz15 = zz3.distanceTo(zz14.hitVec);
                        if (zz15 < zz9 || zz9 == 0.0D) {
                            if (zz11 == zz2.ridingEntity) {
                                if (zz9 == 0.0D) {
                                    entity = zz11;
                                    hitVec = zz14.hitVec;
                                }
                            } else {
                                entity = zz11;
                                hitVec = zz14.hitVec;
                                zz9 = zz15;
                            }
                        }
                    }
                }
            }

            if (zz9 < reach && !(entity instanceof EntityLivingBase) && !(entity instanceof EntityItemFrame)) {
                entity = null;
            }

            if (entity != null && hitVec != null) {
                return new Object[]{entity, hitVec};
            }
            else {
                return null;
            }
        }
    }
}
