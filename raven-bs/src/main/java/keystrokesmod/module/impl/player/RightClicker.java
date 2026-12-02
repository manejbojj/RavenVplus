package keystrokesmod.module.impl.player;

import keystrokesmod.event.ClientClickEvent;
import keystrokesmod.event.PostMouseSelectionEvent;
import keystrokesmod.event.RightClickDelayTickEvent;
import keystrokesmod.event.RightClickMouseEvent;
import keystrokesmod.mixin.impl.accessor.IAccessorMinecraft;
import keystrokesmod.module.DoubleClickScheduler;
import keystrokesmod.module.Module;
import keystrokesmod.module.setting.impl.BlockListSetting;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.ItemListSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.CameraShake;
import keystrokesmod.utility.Utils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmorStand;
import net.minecraft.item.ItemBed;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBoat;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemHangingEntity;
import net.minecraft.item.ItemMinecart;
import net.minecraft.item.ItemRedstone;
import net.minecraft.item.ItemReed;
import net.minecraft.item.ItemSeeds;
import net.minecraft.item.ItemSign;
import net.minecraft.item.ItemSkull;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Simulates right clicks at a configurable CPS.
 *
 * <p>Only blocks and other placeable items are clicked with, so food, potions,
 * swords, bows and buckets keep their normal behaviour. Eligibility is checked
 * before the click on every tick; when a condition rejects a click the vanilla
 * delay timer is left untouched, so normal right-clicking still works.</p>
 */
public class RightClicker extends Module {
    public ButtonSetting requireRightClick;
    public SliderSetting rightClickCps;
    public SliderSetting activationTime;
    public ButtonSetting pitchCheck;
    public ButtonSetting cameraShake;
    public SliderSetting cameraShakeIntensity;
    public SliderSetting cameraShakeChance;
    public SliderSetting cameraShakeMode;
    public ButtonSetting ignoredHeldItemsToggle;
    public ItemListSetting ignoredHeldItems;
    public ButtonSetting blockBlacklistToggle;
    public BlockListSetting blockBlacklist;
    private final DoubleClickScheduler doubleClickScheduler;
    private static boolean scheduledClickActive;
    private static boolean performingExtraClick;
    private static boolean extraClickCanceled;
    private long rightClickStartTime;
    private long nextRightClickTime;
    private boolean pendingAutonomousClick;
    private boolean requireClickPending;
    private boolean lastRightClickCanceled;
    private int pendingExtraClicks;

    public RightClicker() {
        super("Right Clicker", Module.category.player, 0);
        this.registerSetting(new DescriptionSetting("Simulates right clicks with blocks and other placeable items."));
        this.registerSetting(requireRightClick = new ButtonSetting("Require right click", false));
        requireRightClick.setTooltip("On: only clicks while you hold right click. Off (default): clicks by itself with placeable items.");
        this.registerSetting(rightClickCps = new SliderSetting("Right click CPS", 10.0, 1.0, 20.0, 0.5));
        rightClickCps.setTooltip("Clicks per second (1-20).");
        this.registerSetting(activationTime = new SliderSetting("Activation time", "ms", 0.0, 0.0, 100.0, 5.0));
        this.registerSetting(pitchCheck = new ButtonSetting("Pitch check", false));
        this.registerSetting(cameraShake = new ButtonSetting("Camera shake", false));
        cameraShake.setTooltip("Slightly jitters the camera on each simulated click (client-side only).");
        this.registerSetting(cameraShakeIntensity = new SliderSetting("Camera shake intensity", "%", 50.0, 0.0, 100.0, 1.0));
        cameraShakeIntensity.resetWhenProfileKeyMissing();
        cameraShakeIntensity.visible = false;
        cameraShakeIntensity.setTooltip("How far the camera jitters (0-100%). 50% is the default and keeps the original shake; 100% is twice as strong.");
        this.registerSetting(cameraShakeChance = new SliderSetting("Camera shake chance", "%", 100.0, 0.0, 100.0, 1.0));
        cameraShakeChance.resetWhenProfileKeyMissing();
        cameraShakeChance.visible = false;
        cameraShakeChance.setTooltip("Chance for each simulated click to shake the camera (0-100%).");
        this.registerSetting(cameraShakeMode = new SliderSetting("Camera shake mode", 0, new String[]{"Jitter", "Vibration"}));
        cameraShakeMode.resetWhenProfileKeyMissing();
        cameraShakeMode.visible = false;
        cameraShakeMode.setTooltip("Jitter: one random bump per click. Vibration: a short rapid buzz.");
        this.doubleClickScheduler = new DoubleClickScheduler(this);
        this.registerSetting(ignoredHeldItemsToggle = new ButtonSetting("Held item blacklist", false, "Ignore held items", "Restrict held items", "Allow while holding"));
        this.registerSetting(ignoredHeldItems = new ItemListSetting("Held items", "Items"));
        this.registerSetting(blockBlacklistToggle = new ButtonSetting("Block blacklist", false, "Blocks.Block blacklist"));
        this.registerSetting(blockBlacklist = new BlockListSetting("Blacklisted blocks", "Block blacklist", "Blocks.Block blacklist", "Blocks.Blacklisted blocks"));
        this.closetModule = true;
    }

    @Override
    public void onEnable() {
        resetClickState();
    }

    @Override
    public void onDisable() {
        resetClickState();
    }

    @Override
    public void guiUpdate() {
        cameraShakeIntensity.setVisible(cameraShake.isToggled(), this);
        cameraShakeChance.setVisible(cameraShake.isToggled(), this);
        cameraShakeMode.setVisible(cameraShake.isToggled(), this);
        doubleClickScheduler.updateVisibility(this);
        ignoredHeldItems.setVisible(ignoredHeldItemsToggle.isToggled(), this);
        blockBlacklist.setVisible(blockBlacklistToggle.isToggled(), this);
    }

    @Override
    public void onSettingsLoaded() {
        resetClickState();
    }

    @SubscribeEvent
    public void onRightClickDelayTick(RightClickDelayTickEvent e) {
        scheduledClickActive = false;
        if (!Utils.nullCheck() || !mc.inGameHasFocus) {
            resetClickState();
            return;
        }

        boolean autonomous = !requireRightClick.isToggled();
        if (!isRightClickActive() && !autonomous) {
            resetClickState();
            return;
        }

        long now = System.currentTimeMillis();
        if (rightClickStartTime == 0L) {
            rightClickStartTime = now;
        }
        requireClickPending = false;
        handleRightClicker(now);
    }

    /**
     * Owns the right-click rate. When Require right click is on, a due tick
     * zeroes vanilla's delay timer so {@code rightClickMouse} runs later in the
     * same tick with the fresh hit result, and every other eligible tick keeps
     * the timer at 4 to block vanilla's own held clicks. When Require right
     * click is off, the click is deferred until PostMouseSelectionEvent has
     * refreshed the crosshair target, then invoked directly so it works with no
     * physical input. A rejected condition leaves the timer untouched, so vanilla
     * placement keeps working instead of being suppressed.
     */
    private void handleRightClicker(long now) {
        if (!doubleClickScheduler.isEnabled()) {
            // Turning the feature off also drops any staged extra and its skip.
            pendingExtraClicks = 0;
            doubleClickScheduler.reset();
        }
        if (!canRightClickNow(now)) {
            // A pause in valid clicks ends the continuous-clicking window. Drop
            // staged extras and all pending skips so the first click after the
            // pause is not swallowed.
            doubleClickScheduler.cancelStagedExtras(pendingExtraClicks);
            pendingExtraClicks = 0;
            doubleClickScheduler.reset();
            return;
        }

        long interval = Math.max(1L, (long) (1000.0D / Math.max(1.0D, rightClickCps.getInput())));
        if (nextRightClickTime == 0L) {
            nextRightClickTime = now + interval;
        }

        pendingExtraClicks += doubleClickScheduler.pollDueExtras(now);

        if (now < nextRightClickTime) {
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(4);
            return;
        }

        nextRightClickTime = now + interval;
        if (pendingExtraClicks == 0 && doubleClickScheduler.consumeNormalSkip()) {
            // A queued extra click takes this normal click's place, so the
            // configured long-term CPS does not increase. Keep the timer
            // blocked so a held physical click cannot fill the skipped slot.
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(4);
            return;
        }

        if (requireRightClick.isToggled()) {
            scheduledClickActive = true;
            requireClickPending = true;
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(0);
            MinecraftForge.EVENT_BUS.post(new ClientClickEvent(1));
            shakeIfEnabled();
        }
        else {
            // Wait for the game to refresh objectMouseOver so the direct click
            // targets what the player is looking at now, not last frame's block.
            pendingAutonomousClick = true;
        }

        DoubleClickScheduler.DoubleClickResult result = doubleClickScheduler
                .tryScheduleDoubleClick(now, interval);
        if (result == DoubleClickScheduler.DoubleClickResult.IMMEDIATE) {
            performExtraClick();
            if (requireClickPending) {
                scheduledClickActive = true;
                ((IAccessorMinecraft) mc).setRightClickDelayTimer(0);
            }
        }
    }

    private void performExtraClick() {
        lastRightClickCanceled = false;
        extraClickCanceled = false;
        scheduledClickActive = true;
        performingExtraClick = true;
        try {
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(0);
            ((IAccessorMinecraft) mc).callRightClickMouse();
        }
        finally {
            performingExtraClick = false;
        }
        if (lastRightClickCanceled || extraClickCanceled) {
            // Another module vetoed the placement. Do not count it or replace a
            // real click with it.
            extraClickCanceled = false;
            doubleClickScheduler.cancelStagedExtras(1);
            return;
        }
        extraClickCanceled = false;
        MinecraftForge.EVENT_BUS.post(new ClientClickEvent(1));
        shakeIfEnabled();
    }

    @SubscribeEvent
    public void onPostMouseSelection(PostMouseSelectionEvent e) {
        if (!e.isRunTick()) {
            return;
        }

        if (pendingExtraClicks > 0 && !doubleClickScheduler.isEnabled()) {
            pendingExtraClicks = 0;
            doubleClickScheduler.reset();
        }

        if (pendingExtraClicks > 0) {
            if (!Utils.nullCheck() || !mc.inGameHasFocus || mc.currentScreen != null
                    || !canRightClickNow(System.currentTimeMillis())) {
                doubleClickScheduler.cancelStagedExtras(pendingExtraClicks);
                pendingExtraClicks = 0;
                pendingAutonomousClick = false;
                requireClickPending = false;
                doubleClickScheduler.reset();
                return;
            }

            int extras = pendingExtraClicks;
            pendingExtraClicks = 0;
            for (int i = 0; i < extras; i++) {
                performExtraClick();
            }
            // Keep vanilla from filling the rest of this tick with a held click.
            // A normal scheduled click below will zero the timer again.
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(4);
            if (requireClickPending) {
                // The extra click cleared the flag through RightClickMouseEvent;
                // restore it so the normal scheduled click is still marked as ours.
                scheduledClickActive = true;
                ((IAccessorMinecraft) mc).setRightClickDelayTimer(0);
            }
        }

        requireClickPending = false;
        if (!pendingAutonomousClick) {
            return;
        }
        pendingAutonomousClick = false;
        if (!Utils.nullCheck() || !mc.inGameHasFocus || mc.currentScreen != null
                || !canRightClickNow(System.currentTimeMillis())) {
            doubleClickScheduler.reset();
            return;
        }

        scheduledClickActive = true;
        ((IAccessorMinecraft) mc).callRightClickMouse();
        MinecraftForge.EVENT_BUS.post(new ClientClickEvent(1));
        shakeIfEnabled();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onRightClickMouse(RightClickMouseEvent e) {
        // Fast Place's shake listener runs before this and sees the flag; clear
        // it afterwards so a physical click later in the tick still shakes.
        scheduledClickActive = false;
        lastRightClickCanceled = e.isCanceled();
    }

    private void shakeIfEnabled() {
        if (cameraShake.isToggled()) {
            CameraShake.jitter(cameraShakeIntensity.getInput(), cameraShakeChance.getInput(),
                    cameraShakeMode.getInput() >= 1.0D ? CameraShake.Mode.VIBRATION : CameraShake.Mode.JITTER);
        }
    }

    private boolean canRightClickNow(long now) {
        if (mc.playerController == null || mc.playerController.getIsHittingBlock() || mc.objectMouseOver == null) {
            return false;
        }
        return isPlaceableItem(mc.thePlayer.getHeldItem()) && passesConditions(now);
    }

    /**
     * True for a moment around a scheduled click. Fast Place also listens to
     * RightClickMouseEvent, so this keeps its own camera shake from firing for
     * clicks that belong to this module.
     */
    static boolean isHandlingScheduledClick() {
        return scheduledClickActive;
    }

    /**
     * True only while Right Clicker is executing an intentional double-click
     * extra. Bridge Assist uses this to let the extra through instead of
     * cancelling a click that has already replaced a normal one.
     */
    static boolean isPerformingExtraClick() {
        return performingExtraClick;
    }

    /** Lets another module flag that it vetoed the extra click in flight. */
    static void markPerformingExtraCanceled() {
        if (performingExtraClick) {
            extraClickCanceled = true;
        }
    }

    private void resetClickState() {
        rightClickStartTime = 0L;
        nextRightClickTime = 0L;
        pendingAutonomousClick = false;
        requireClickPending = false;
        lastRightClickCanceled = false;
        extraClickCanceled = false;
        pendingExtraClicks = 0;
        scheduledClickActive = false;
        doubleClickScheduler.reset();
    }

    private boolean isBlockedHoverBlock() {
        if (!blockBlacklistToggle.isToggled() || mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }

        BlockPos hoveredPos = mc.objectMouseOver.getBlockPos();
        if (hoveredPos == null) {
            return false;
        }

        IBlockState state = mc.theWorld.getBlockState(hoveredPos);
        Block hoveredBlock = state.getBlock();
        if (hoveredBlock == null || Block.blockRegistry.getNameForObject(hoveredBlock) == null) {
            return false;
        }

        String registryId = Block.blockRegistry.getNameForObject(hoveredBlock).toString();
        int meta = hoveredBlock.getMetaFromState(state);
        String storageId = meta != 0 ? registryId + ":" + meta : registryId;
        return blockBlacklist.contains(storageId) || blockBlacklist.contains(registryId);
    }

    private boolean isRightClickActive() {
        return Utils.isBindDown(mc.gameSettings.keyBindUseItem) || mc.thePlayer.isUsingItem();
    }

    private boolean passesConditions(long now) {
        if (pitchCheck.isToggled() && mc.thePlayer.rotationPitch < 70.0f) {
            return false;
        }
        if (ignoredHeldItemsToggle.isToggled() && ignoredHeldItems.matches(mc.thePlayer.getHeldItem())) {
            return false;
        }
        if (isBlockedHoverBlock()) {
            return false;
        }
        return now - rightClickStartTime >= (long) activationTime.getInput();
    }

    private static boolean isPlaceableItem(ItemStack stack) {
        if (stack == null) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof ItemBlock
                || item instanceof ItemBed
                || item instanceof ItemSeeds
                || item instanceof ItemReed
                || item instanceof ItemDoor
                || item instanceof ItemBoat
                || item instanceof ItemMinecart
                || item instanceof ItemArmorStand
                || item instanceof ItemHangingEntity
                || item instanceof ItemSign
                || item instanceof ItemSkull
                || item instanceof ItemRedstone;
    }
}
