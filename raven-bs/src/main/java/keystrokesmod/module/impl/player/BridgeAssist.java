package keystrokesmod.module.impl.player;

import keystrokesmod.event.ClientRotationEvent;
import keystrokesmod.event.PrePlayerInputEvent;
import keystrokesmod.event.RightClickDelayTickEvent;
import keystrokesmod.event.RightClickMouseEvent;
import keystrokesmod.event.SendPacketEvent;
import keystrokesmod.mixin.impl.accessor.IAccessorMinecraft;
import keystrokesmod.module.DelayStream;
import keystrokesmod.module.DynamicDelay;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.GroupSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.script.model.SimulatedPlayer;
import keystrokesmod.utility.BlockUtils;
import keystrokesmod.utility.RotationUtils;
import keystrokesmod.utility.Utils;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.*;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class BridgeAssist extends Module implements DynamicDelay {
    private static final EnumFacing[] SIDES = {
            EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST
    };

    private final SliderSetting edgeOffset;
    private final SliderSetting shiftDelayMin;
    private final SliderSetting shiftDelayMax;
    private final SliderSetting sneakOnJump;
    private final ButtonSetting sneakBeforePlace;
    private final SliderSetting bridgingSpeed;
    private final SliderSetting rightClickSpacing;
    private final ButtonSetting sneakKeyPressed;
    private final ButtonSetting holdingBlocks;
    private final ButtonSetting lookingDown;
    private final ButtonSetting notMovingForward;

    private final ButtonSetting prePlace;

    private boolean sneakingFromModule;
    private boolean placed;
    private boolean forceRelease;
    private int sneakJumpDelayTicks = -1;
    private int sneakJumpStartTick = -1;
    private int unsneakDelayTicks = -1;
    private int unsneakStartTick = -1;
    private long nextRightClickAt;
    private boolean forcedClickPending;

    public BridgeAssist() {
        super("Bridge Assist", category.player);

        this.registerSetting(prePlace = new ButtonSetting("Pre place", false));
        this.registerSetting(bridgingSpeed = new SliderSetting("Bridging speed", 0,
                new String[]{"1 - Slow (shift only)", "2 - Speed"}));
        bridgingSpeed.resetWhenProfileKeyMissing();
        bridgingSpeed.setTooltip("Slow keeps shift only; Speed adds controlled right-click placements.");
        this.registerSetting(rightClickSpacing = new SliderSetting("Click spacing", " ms", 35, 0, 85, 1));
        rightClickSpacing.resetWhenProfileKeyMissing();
        rightClickSpacing.setTooltip("Random delay after each placed block in Speed mode (0-85 ms; applied on a client tick).");
        rightClickSpacing.visible = false;

        GroupSetting sneakingGroup = new GroupSetting("Sneaking");
        this.registerSetting(sneakingGroup);
        this.registerSetting(edgeOffset = new SliderSetting(sneakingGroup, "Edge offset", " blocks", 0, 0, 0.3, 0.01));
        this.registerSetting(shiftDelayMin = new SliderSetting(sneakingGroup, "Min shift delay", " ms",
                50, 50, 75, 1));
        shiftDelayMin.withLegacyProfileKeys("Sneaking.Unsneak delay", "Unsneak delay");
        shiftDelayMin.resetWhenProfileKeyMissing();
        shiftDelayMin.setTooltip("Lower bound of the varied 50-75 ms shift hold (applied on a client tick).");
        this.registerSetting(shiftDelayMax = new SliderSetting(sneakingGroup, "Max shift delay", " ms",
                75, 50, 75, 1));
        shiftDelayMax.resetWhenProfileKeyMissing();
        shiftDelayMax.setTooltip("Upper bound of the varied 50-75 ms shift hold (applied on a client tick).");
        this.registerSetting(sneakOnJump = new SliderSetting(sneakingGroup, "Sneak on jump", "ms", 0, 0, 500, 5));
        this.registerSetting(sneakBeforePlace = new ButtonSetting(sneakingGroup, "Sneak before place", true));
        sneakBeforePlace.resetWhenProfileKeyMissing();
        sneakBeforePlace.setTooltip("Speed mode will not place a block at the bridge edge until you or the module is already sneaking, so a block cannot land before the shift.");

        GroupSetting conditionsGroup = new GroupSetting("Conditions");
        this.registerSetting(conditionsGroup);
        this.registerSetting(sneakKeyPressed = new ButtonSetting(conditionsGroup, "Sneak key pressed", false));
        this.registerSetting(holdingBlocks = new ButtonSetting(conditionsGroup, "Holding blocks", false));
        this.registerSetting(lookingDown = new ButtonSetting(conditionsGroup, "Looking down", false));
        this.registerSetting(notMovingForward = new ButtonSetting(conditionsGroup, "Not moving forward", false));

        this.closetModule = true;
    }

    @Override
    public String getInfo() {
        double offset = edgeOffset.getInput();
        return offset == Math.rint(offset) ? Integer.toString((int) offset) : Double.toString(Utils.round(offset, 2));
    }

    @Override
    public void guiUpdate() {
        clampShiftDelays();
        rightClickSpacing.setVisible(bridgingSpeed.getInput() >= 1.0D, this);
        sneakBeforePlace.setVisible(bridgingSpeed.getInput() >= 1.0D, this);
    }

    @Override
    public void onEnable() {
        clampShiftDelays();
        resetBridgeClicks();
        forcedClickPending = false;
    }

    @Override
    public void onDisable() {
        sneakingFromModule = false;
        resetUnsneak();
        resetBridgeClicks();
        forcedClickPending = false;
    }

    @Override
    public void onSettingsLoaded() {
        clampShiftDelays();
        resetBridgeClicks();
        forcedClickPending = false;
    }

    @SubscribeEvent
    public void onPrePlayerInput(PrePlayerInputEvent e) {
        if (!Utils.nullCheck() || mc.currentScreen != null || mc.thePlayer.capabilities.isFlying) return;

        boolean manualSneak = isManualSneak();
        boolean requireSneak = sneakKeyPressed.isToggled();

        if (manualSneak && !requireSneak) {
            resetUnsneak();
            return;
        }

        if (requireSneak && (!manualSneak || (e.getForward() == 0 && e.getStrafe() == 0))) {
            if (!manualSneak) resetUnsneak();
            repressSneak(e);
            return;
        }

        if (notMovingForward.isToggled() && e.getForward() > 0) {
            clearSneak(e);
            return;
        }
        if (lookingDown.isToggled() && mc.thePlayer.rotationPitch < 70) {
            clearSneak(e);
            return;
        }
        if (holdingBlocks.isToggled()) {
            ItemStack held = mc.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemBlock)) {
                clearSneak(e);
                return;
            }
        }

        if (e.isJump() && mc.thePlayer.onGround && (e.getForward() != 0 || e.getStrafe() != 0) && sneakOnJump.getInput() > 0) {
            if (!requireSneak || forceRelease) {
                sneakJumpStartTick = mc.thePlayer.ticksExisted;
                sneakJumpDelayTicks = nextSneakJumpDelayTicks(Math.random());
                pressSneak(e, true);
                return;
            }
        }

        SimulatedPlayer sim = SimulatedPlayer.fromClientPlayer(mc.thePlayer.movementInput);
        sim.movementInput.sneak = false;
        sim.tick();

        double offset = computeEdgeOffset(sim.getEntityBoundingBox());

        if (Double.isNaN(offset)) {
            if (e.isJump() && (sneakOnJump.getInput() <= 0 || (e.getForward() == 0 && e.getStrafe() == 0))) {
                if (sneakingFromModule) tryReleaseSneak(e, true);
            } else if (mc.thePlayer.onGround) {
                pressSneak(e, true);
            } else if (sneakingFromModule) {
                tryReleaseSneak(e, true);
            }
            return;
        }

        if (offset > edgeOffset.getInput()) {
            pressSneak(e, true);
        } else if (sneakingFromModule) {
            tryReleaseSneak(e, true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSendPacket(SendPacketEvent e) {
        if (e.isCanceled() || !(e.getPacket() instanceof C08PacketPlayerBlockPlacement)) {
            return;
        }

        C08PacketPlayerBlockPlacement c08 = (C08PacketPlayerBlockPlacement) e.getPacket();
        if (c08.getPlacedBlockDirection() == 255) {
            return;
        }

        ItemStack placedStack = c08.getStack();
        if (placedStack == null || !(placedStack.getItem() instanceof ItemBlock)) {
            return;
        }

        if (sneakingFromModule && sneakKeyPressed.isToggled()) {
            placed = true;
        }
        if (isSpeedBridgingActive()) {
            nextRightClickAt = System.currentTimeMillis() + nextClickSpacing();
        }
    }

    /**
     * Feeds a held right click only when Bridge Assist's speed-bridging
     * conditions are active. Fast Place may also be zeroing the vanilla timer;
     * running this listener last means the spacing below still has the final
     * say instead of either module double-clicking.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRightClickDelayTick(RightClickDelayTickEvent e) {
        if (!isSpeedPlacementContext()) {
            resetBridgeClicks();
            return;
        }
        if (!isAimedAtBlock()) {
            // Do not consume or reset the spacing for a chest, entity, or a
            // transient miss; vanilla handles those interactions normally.
            return;
        }
        if (shouldBlockPlacementBeforeSneak()) {
            // Speed mode must not let any right-click (vanilla, Fast Place or
            // Right Clicker) land at the edge before the shift is active.
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(2);
            forcedClickPending = false;
            return;
        }
        if (!isSpeedBridgingActive()) {
            resetBridgeClicks();
            return;
        }

        if (nextRightClickAt == 0L || System.currentTimeMillis() >= nextRightClickAt) {
            // Only force the gate when a click is actually due. The current-target
            // gate in onRightClickMouse decides whether that attempt may proceed.
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(0);
            forcedClickPending = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRightClickMouse(RightClickMouseEvent e) {
        if (e.isCanceled()) {
            forcedClickPending = false;
            return;
        }
        if (shouldBlockPlacementBeforeSneak()) {
            forcedClickPending = false;
            cancelRightClick(e);
            return;
        }
        if (!isSpeedBridgingActive() || !isAimedAtBlock()) {
            if (forcedClickPending) {
                forcedClickPending = false;
                cancelRightClick(e);
            }
            return;
        }

        long now = System.currentTimeMillis();
        if (nextRightClickAt == 0L || now >= nextRightClickAt) {
            // Schedule provisionally; a successful placement refines this in
            // onSendPacket using the same randomized spacing.
            forcedClickPending = false;
            nextRightClickAt = now + nextClickSpacing();
            return;
        }
        forcedClickPending = false;
        cancelRightClick(e);
    }

    private void cancelRightClick(RightClickMouseEvent e) {
        e.setCanceled(true);
        if (RightClicker.isPerformingExtraClick()) {
            // Right Clicker replaces a normal click with this extra. Cancelling
            // it must also release that normal click, not just drop the pair.
            RightClicker.markPerformingExtraCanceled();
        }
    }

    private boolean isSpeedBridgingActive() {
        if (!isSpeedPlacementContext()) {
            return false;
        }
        if (!Utils.isBindDown(mc.gameSettings.keyBindUseItem)) {
            return false;
        }
        if (sneakBeforePlace.isToggled() && !isSneakActiveNow()) {
            // Speed mode used to force a placement even when the shift had not
            // been applied yet, which can bridge a block without sneaking.
            return false;
        }
        return true;
    }

    /**
     * Conditions shared by the force-click path and the pre-sneak placement
     * veto. This deliberately excludes the use key and the sneak requirement.
     */
    private boolean isSpeedPlacementContext() {
        if (bridgingSpeed.getInput() < 1.0D || !Utils.nullCheck() || mc.currentScreen != null
                || !mc.inGameHasFocus || mc.thePlayer.capabilities.isFlying) {
            return false;
        }

        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return false;
        }
        if (lookingDown.isToggled() && mc.thePlayer.rotationPitch < 70.0F) {
            return false;
        }
        if (notMovingForward.isToggled() && mc.thePlayer.movementInput.moveForward > 0.0F) {
            return false;
        }
        return !sneakKeyPressed.isToggled() || isManualSneak();
    }

    private boolean shouldBlockPlacementBeforeSneak() {
        return sneakBeforePlace.isToggled()
                && isSpeedPlacementContext()
                && !isSneakActiveNow()
                && isAimedAtBlock()
                && isAtBridgeEdgeNow();
    }

    private boolean isSneakActiveNow() {
        return sneakingFromModule || isManualSneak() || mc.thePlayer.isSneaking();
    }

    /**
     * Re-simulates the current movement because the click events run before
     * this tick's PrePlayerInput, so a cached edge flag can be one tick stale.
     */
    private boolean isAtBridgeEdgeNow() {
        double currentOffset = computeEdgeOffset(mc.thePlayer.getEntityBoundingBox());
        if (!Double.isNaN(currentOffset) && currentOffset > edgeOffset.getInput()) {
            return true;
        }

        SimulatedPlayer sim = SimulatedPlayer.fromClientPlayer(mc.thePlayer.movementInput);
        sim.movementInput.sneak = false;
        sim.tick();
        double simulatedOffset = computeEdgeOffset(sim.getEntityBoundingBox());
        return !Double.isNaN(simulatedOffset) && simulatedOffset > edgeOffset.getInput();
    }

    private long nextClickSpacing() {
        return nextClickSpacing(Math.random());
    }

    private long nextClickSpacing(double roll) {
        double maximum = Math.max(0.0D, Math.min(85.0D, rightClickSpacing.getInput()));
        return (long) (roll * (maximum + 1.0D));
    }

    @Override
    public List<DelayStream> sampleDelays(int count) {
        Random random = new Random();
        List<DelayStream> streams = new ArrayList<>(3);
        streams.add(DelayStream.sample("Click spacing", "ms", count,
                () -> nextClickSpacing(random.nextDouble())));
        streams.add(DelayStream.sample("Shift hold", "ticks", count,
                () -> (long) nextShiftDelayTicks(random.nextDouble(), random.nextDouble())));
        streams.add(DelayStream.sample("Sneak on jump", "ticks", count,
                () -> (long) nextSneakJumpDelayTicks(random.nextDouble())));
        return streams;
    }

    private boolean isAimedAtBlock() {
        return mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
    }

    private int nextShiftDelayTicks() {
        return nextShiftDelayTicks(Math.random(), Math.random());
    }

    private int nextShiftDelayTicks(double selection, double rounding) {
        double minimum = Math.min(shiftDelayMin.getInput(), shiftDelayMax.getInput());
        double maximum = Math.max(shiftDelayMin.getInput(), shiftDelayMax.getInput());
        double selectedMs = minimum + selection * (maximum - minimum);
        double rawTicks = selectedMs / 50.0D;
        int wholeTicks = Math.max(1, (int) Math.floor(rawTicks));
        double fraction = Math.max(0.0D, Math.min(1.0D, rawTicks - wholeTicks));
        // The client can only observe shift holds on ticks. Randomly round the
        // selected sub-tick delay up or down so the two sliders still vary even
        // when both bounds are inside the same 50 ms bucket.
        return wholeTicks + (rounding < fraction ? 1 : 0);
    }

    private int nextSneakJumpDelayTicks(double roll) {
        double raw = sneakOnJump.getInput() / 50.0;
        int base = (int) raw;
        return base + (roll < (raw - base) ? 1 : 0);
    }

    private void clampShiftDelays() {
        if (shiftDelayMin == null || shiftDelayMax == null) {
            return;
        }
        if (shiftDelayMin.getInput() > shiftDelayMax.getInput()) {
            shiftDelayMax.setValue(shiftDelayMin.getInput());
        }
    }

    private void resetBridgeClicks() {
        nextRightClickAt = 0L;
    }

    @SubscribeEvent
    public void onClientRotation(ClientRotationEvent e) {
        if (!prePlace.isToggled()) return;
        if (!Utils.nullCheck() || mc.currentScreen != null || mc.thePlayer.capabilities.isFlying) return;
        if (ModuleManager.bedAura != null && ModuleManager.bedAura.shouldOverrideMouseOver()) {
            return;
        }

        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) return;
        if (lookingDown.isToggled() && mc.thePlayer.rotationPitch < 70f) return;
        if (notMovingForward.isToggled() && mc.thePlayer.movementInput.moveForward > 0f) return;

        float basePitch = e.pitch != null ? e.pitch : RotationUtils.serverRotations[1];
        double reach = mc.playerController.getBlockReachDistance();

        TargetResult target = findTarget(basePitch, reach);
        if (target == null) return;

        float baseYaw = e.yaw != null ? e.yaw : RotationUtils.serverRotations[0];
        float[] sm = RotationUtils.smoothRotation(baseYaw, basePitch, target.yaw, target.pitch, 15, 20f);

        e.setYaw(sm[0]);
        e.setPitch(sm[1]);
    }

    private void pressSneak(PrePlayerInputEvent e, boolean resetDelay) {
        e.setSneak(true);
        sneakingFromModule = true;
        if (resetDelay) unsneakStartTick = -1;
        repressSneak(e);
    }

    private void tryReleaseSneak(PrePlayerInputEvent e, boolean resetDelay) {
        int existed = mc.thePlayer.ticksExisted;
        if (unsneakStartTick == -1 && sneakJumpStartTick == -1) {
            unsneakStartTick = existed;
            unsneakDelayTicks = nextShiftDelayTicks();
        }

        if (sneakJumpStartTick != -1 && existed - sneakJumpStartTick < sneakJumpDelayTicks) {
            pressSneak(e, false);
            return;
        }
        if (unsneakStartTick != -1 && existed - unsneakStartTick < unsneakDelayTicks) {
            pressSneak(e, false);
            return;
        }

        releaseSneak(e, resetDelay);
    }

    private void releaseSneak(PrePlayerInputEvent e, boolean resetDelay) {
        if (!sneakKeyPressed.isToggled()) {
            e.setSneak(false);
        } else if (sneakingFromModule && isManualSneak() && (placed || !mc.thePlayer.onGround)) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), false);
            e.setSneak(false);
            forceRelease = true;
        } else if (forceRelease) {
            e.setSneak(false);
        }

        sneakingFromModule = false;
        placed = false;
        if (resetDelay) resetUnsneak();
    }

    private void repressSneak(PrePlayerInputEvent e) {
        if (forceRelease && isManualSneak()) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), true);
            e.setSneak(true);
        }
        forceRelease = false;
    }

    private void clearSneak(PrePlayerInputEvent e) {
        sneakingFromModule = false;
        resetUnsneak();
        if (sneakKeyPressed.isToggled()) repressSneak(e);
    }

    private void resetUnsneak() {
        unsneakStartTick = -1;
        sneakJumpStartTick = -1;
        sneakJumpDelayTicks = -1;
        unsneakDelayTicks = -1;
    }

    private boolean isManualSneak() {
        return Utils.isBindDown(mc.gameSettings.keyBindSneak);
    }

    private double computeEdgeOffset(AxisAlignedBB simBox) {
        AxisAlignedBB groundCheck = new AxisAlignedBB(
                simBox.minX, simBox.minY - 0.01, simBox.minZ,
                simBox.maxX, simBox.minY, simBox.maxZ
        );

        List<AxisAlignedBB> groundBoxes = mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, groundCheck);
        if (groundBoxes.isEmpty()) return Double.NaN;

        double feetX = (simBox.minX + simBox.maxX) / 2.0;
        double feetZ = (simBox.minZ + simBox.maxZ) / 2.0;

        double minDist = Double.MAX_VALUE;
        for (AxisAlignedBB box : groundBoxes) {
            double closestX = Math.max(box.minX, Math.min(feetX, box.maxX));
            double closestZ = Math.max(box.minZ, Math.min(feetZ, box.maxZ));
            double dx = Math.abs(feetX - closestX);
            double dz = Math.abs(feetZ - closestZ);
            double dist = Math.max(dx, dz);
            minDist = Math.min(minDist, dist);
        }

        return minDist;
    }

    private TargetResult findTarget(float currentPitch, double reach) {
        float yaw = mc.thePlayer.rotationYaw;

        AxisAlignedBB bbox = mc.thePlayer.getEntityBoundingBox();
        int standY = MathHelper.floor_double(bbox.minY) - 1;
        int minX = MathHelper.floor_double(bbox.minX);
        int maxX = MathHelper.floor_double(bbox.maxX);
        int minZ = MathHelper.floor_double(bbox.minZ);
        int maxZ = MathHelper.floor_double(bbox.maxZ);

        ArrayList<FaceTarget> targets = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockPos standBlock = new BlockPos(x, standY, z);
                if (BlockUtils.replaceable(standBlock)) continue;
                for (EnumFacing face : SIDES) {
                    BlockPos placed = standBlock.offset(face);
                    if (!BlockUtils.replaceable(placed)) continue;
                    targets.add(new FaceTarget(standBlock, face));
                }
            }
        }
        if (targets.isEmpty()) return null;

        float bestDelta = Float.MAX_VALUE;
        float bestPitch = Float.NaN;
        BlockPos bestSupport = null;
        EnumFacing bestFace = null;
        float randScale = 0.2f;

        for (float pitch = 60f; pitch <= 90f; ) {
            float step = 1.0f + (float) (Math.random() * 2 - 1) * (0.3f + randScale * 0.4f);
            if (step < 0.4f) step = 0.4f;
            if (step > 1.8f) step = 1.8f;
            pitch += step;
            float samplePitch = Math.min(pitch, 90f);
            MovingObjectPosition mop = RotationUtils.rayCastBlock(reach, yaw, samplePitch);
            if (mop == null) continue;
            EnumFacing hitFace = mop.sideHit;
            if (hitFace == EnumFacing.UP || hitFace == EnumFacing.DOWN) continue;

            BlockPos hitBlock = mop.getBlockPos();
            for (FaceTarget t : targets) {
                if (hitBlock.equals(t.block) && hitFace == t.face) {
                    float delta = Math.abs(samplePitch - currentPitch);
                    if (delta < bestDelta) {
                        bestDelta = delta;
                        bestPitch = samplePitch;
                        bestSupport = t.block;
                        bestFace = t.face;
                    }
                    break;
                }
            }
            if (pitch >= 90f) break;
        }

        if (bestSupport == null || bestFace == null || Float.isNaN(bestPitch)) return null;
        return new TargetResult(yaw, bestPitch, bestSupport, bestFace);
    }

    private static class FaceTarget {
        final BlockPos block;
        final EnumFacing face;
        FaceTarget(BlockPos block, EnumFacing face) {
            this.block = block;
            this.face = face;
        }
    }

    private static class TargetResult {
        final float yaw, pitch;
        final BlockPos support;
        final EnumFacing face;
        TargetResult(float yaw, float pitch, BlockPos support, EnumFacing face) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.support = support;
            this.face = face;
        }
    }
}
