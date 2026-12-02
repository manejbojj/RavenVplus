package keystrokesmod.module.impl.combat;

import keystrokesmod.event.PrePlayerInteractEvent;
import keystrokesmod.module.DelayStream;
import keystrokesmod.module.DoubleClickScheduler;
import keystrokesmod.module.DynamicDelay;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.utility.ReflectionUtils;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.GroupSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.CameraShake;
import keystrokesmod.utility.Utils;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemBucketMilk;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockPos;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import org.lwjgl.input.Mouse;

import net.minecraft.inventory.Slot;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class AutoClicker extends Module implements DynamicDelay {
    public SliderSetting targetCPS;
    public ButtonSetting simulateExhaust;
    public ButtonSetting cameraShake;
    public SliderSetting cameraShakeIntensity;
    public SliderSetting cameraShakeChance;
    public SliderSetting cameraShakeMode;
    public ButtonSetting goldenApples;
    public ButtonSetting food;
    public ButtonSetting drinkablePotions;
    public ButtonSetting milkBucket;
    public ButtonSetting bow;
    public ButtonSetting swordBlock;
    public ButtonSetting otherItems;
    public ButtonSetting breakBlocks;
    public ButtonSetting weaponOnly;
    public ButtonSetting disableCreative;
    public ButtonSetting inventory;
    public SliderSetting inventoryStartDelay;

    private final DoubleClickScheduler doubleClickScheduler;
    private long nextClickTime;
    private long inventoryNextClickTime;
    private boolean isHoldingBlockBreak;

    private Random rand;
    private static Field hoveredSlotField;

    public AutoClicker() {
        super("Auto Clicker", category.combat, 0);
        this.registerSetting(new DescriptionSetting("Best with delay remover."));
        this.registerSetting(targetCPS = new SliderSetting("Target CPS", 10.0, 1.0, 20.0, 0.5));
        this.registerSetting(simulateExhaust = new ButtonSetting("Simulate exhaust", true));
        this.registerSetting(cameraShake = new ButtonSetting("Camera shake", false));
        cameraShake.setTooltip("Slightly jitters the camera when this module clicks (client-side only).");
        this.registerSetting(cameraShakeIntensity = new SliderSetting("Camera shake intensity", "%", 50.0, 0.0, 100.0, 1.0));
        cameraShakeIntensity.resetWhenProfileKeyMissing();
        cameraShakeIntensity.visible = false;
        cameraShakeIntensity.setTooltip("How far the camera jitters (0-100%). 50% is the default and keeps the original shake; 100% is twice as strong.");
        this.registerSetting(cameraShakeChance = new SliderSetting("Camera shake chance", "%", 100.0, 0.0, 100.0, 1.0));
        cameraShakeChance.resetWhenProfileKeyMissing();
        cameraShakeChance.visible = false;
        cameraShakeChance.setTooltip("Chance for each click to shake the camera (0-100%).");
        this.registerSetting(cameraShakeMode = new SliderSetting("Camera shake mode", 0, new String[]{"Jitter", "Vibration"}));
        cameraShakeMode.resetWhenProfileKeyMissing();
        cameraShakeMode.visible = false;
        cameraShakeMode.setTooltip("Jitter: one random bump per click. Vibration: a short rapid buzz.");

        this.doubleClickScheduler = new DoubleClickScheduler(this);

        GroupSetting pauseWhileUsingGroup = new GroupSetting("Pause while using");
        this.registerSetting(goldenApples = new ButtonSetting(pauseWhileUsingGroup, "Golden apples", true));
        goldenApples.setTooltip("Golden and enchanted golden apples (gaps).");
        this.registerSetting(food = new ButtonSetting(pauseWhileUsingGroup, "Food", true));
        food.setTooltip("Any food that is not a golden apple.");
        this.registerSetting(drinkablePotions = new ButtonSetting(pauseWhileUsingGroup, "Drinkable potions", true));
        drinkablePotions.setTooltip("Drinkable potions only; splash potions are thrown instantly.");
        this.registerSetting(milkBucket = new ButtonSetting(pauseWhileUsingGroup, "Milk bucket", true));
        milkBucket.setTooltip("While drinking milk.");
        this.registerSetting(bow = new ButtonSetting(pauseWhileUsingGroup, "Bow", true));
        bow.setTooltip("While the bow is being drawn.");
        this.registerSetting(swordBlock = new ButtonSetting(pauseWhileUsingGroup, "Sword block", false));
        swordBlock.setTooltip("Off by default so 1.8 block-hitting keeps clicking.");
        this.registerSetting(otherItems = new ButtonSetting(pauseWhileUsingGroup, "Other items", true));
        otherItems.setTooltip("Any other item with a use animation, such as modded consumables.");

        this.registerSetting(breakBlocks = new ButtonSetting("Break blocks", false));
        this.registerSetting(weaponOnly = new ButtonSetting("Weapon only", false));
        this.registerSetting(disableCreative = new ButtonSetting("Disable in creative", false));
        this.registerSetting(inventory = new ButtonSetting("Inventory", false));
        this.registerSetting(inventoryStartDelay = new SliderSetting("Start delay", "ms", 100.0, 0.0, 250.0, 10.0));
        this.closetModule = true;
    }

    @Override
    public String getInfo() {
        double cps = targetCPS.getInput();
        return cps == Math.rint(cps) ? Integer.toString((int) cps) : Double.toString(Utils.round(cps, 1));
    }

    @Override
    public void onEnable() {
        this.rand = new Random();
        resetClickTimer();
        this.inventoryNextClickTime = 0L;
        this.isHoldingBlockBreak = false;
        ensureHoveredSlotField();
    }

    @Override
    public void onDisable() {
        resetClickTimer();
        this.inventoryNextClickTime = 0L;
        this.isHoldingBlockBreak = false;
    }

    @Override
    public void guiUpdate() {
        cameraShakeIntensity.setVisible(cameraShake.isToggled(), this);
        cameraShakeChance.setVisible(cameraShake.isToggled(), this);
        cameraShakeMode.setVisible(cameraShake.isToggled(), this);
        doubleClickScheduler.updateVisibility(this);
    }

    @Override
    public void onSettingsLoaded() {
        doubleClickScheduler.reset();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        if (!inventory.isToggled()) {
            return;
        }
        if (!Utils.nullCheck()) {
            return;
        }
        if (!(mc.currentScreen instanceof GuiContainer)) {
            inventoryNextClickTime = 0L;
            return;
        }
        if (!Mouse.isButtonDown(0)) {
            inventoryNextClickTime = 0L;
            return;
        }

        ensureHoveredSlotField();
        if (hoveredSlotField == null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (inventoryNextClickTime == 0L) {
            inventoryNextClickTime = now + (long) inventoryStartDelay.getInput();
        }

        int clicks = 0;
        while (inventoryNextClickTime <= now) {
            clicks++;
            inventoryNextClickTime += nextDelay();
        }
        if (clicks <= 0) {
            return;
        }

        GuiContainer gui = (GuiContainer) mc.currentScreen;
        Slot slot = getHoveredSlot(gui);
        if (slot == null || slot.slotNumber < 0) {
            return;
        }

        int windowId = gui.inventorySlots.windowId;
        int slotId = slot.slotNumber;
        int mode = net.minecraft.client.gui.GuiScreen.isShiftKeyDown() ? 1 : 0;

        if (mc.playerController == null || mc.thePlayer == null) {
            return;
        }

        for (int i = 0; i < clicks; i++) {
            mc.playerController.windowClick(windowId, slotId, 0, mode, mc.thePlayer);
        }
    }

    @SubscribeEvent
    public void onPrePlayerInteract(PrePlayerInteractEvent e) {
        if (!Utils.nullCheck()) {
            // A world change leaves the module enabled; clear the timer so a
            // loading gap cannot be paid out as one burst on the first tick.
            resetClickTimer();
            return;
        }

        if (shouldPauseForItemUse()) {
            stopClicking();
            return;
        }

        if (ModuleManager.killAura != null && ModuleManager.killAura.isEnabled() && KillAura.target != null) {
            // KillAura owns the attacks while it has a target. Clearing the
            // pending click time stops the elapsed ticks from being paid out
            // as one burst when the target is lost.
            resetClickTimer();
            return;
        }

        int key = mc.gameSettings.keyBindAttack.getKeyCode();
        if (Mouse.isButtonDown(0)) {
            long now = System.currentTimeMillis();
            if (nextClickTime == 0) {
                nextClickTime = now + nextDelay();
            }

            int clicks = 0;
            while (nextClickTime <= now) {
                clicks++;
                nextClickTime += nextDelay();
            }

            if (disableCreative.isToggled() && mc.thePlayer.capabilities.isCreativeMode) {
                doubleClickScheduler.reset();
                return;
            }
            if (mc.currentScreen != null || !mc.inGameHasFocus) {
                doubleClickScheduler.reset();
                return;
            }
            if (weaponOnly.isToggled() && !Utils.holdingWeapon()) {
                doubleClickScheduler.reset();
                return;
            }

            if (breakBlocks.isToggled()) {
                if (!mc.thePlayer.capabilities.allowEdit) {
                    if (this.isHoldingBlockBreak) {
                        KeyBinding.setKeyBindState(key, false);
                        ReflectionUtils.setButton(0, false);
                        this.isHoldingBlockBreak = false;
                    }
                }
                else if (mc.objectMouseOver != null) {
                BlockPos pos = mc.objectMouseOver.getBlockPos();
                if (pos != null) {
                    Block block = mc.theWorld.getBlockState(pos).getBlock();
                    if (block != Blocks.air && !(block instanceof BlockLiquid)) {
                        if (!this.isHoldingBlockBreak) {
                            KeyBinding.setKeyBindState(key, true);
                            ReflectionUtils.setButton(0, true);
                            this.isHoldingBlockBreak = true;
                        }
                        doubleClickScheduler.reset();
                        return;
                    }
                    if (this.isHoldingBlockBreak) {
                        KeyBinding.setKeyBindState(key, false);
                        ReflectionUtils.setButton(0, false);
                        this.isHoldingBlockBreak = false;
                        doubleClickScheduler.reset();
                        return;
                    }
                } else {
                    this.isHoldingBlockBreak = false;
                }
                }
            }

            int extraClicks = doubleClickScheduler.pollDueExtras(now);
            for (int i = 0; i < extraClicks; i++) {
                emitClick(key);
            }

            for (int i = 0; i < clicks; i++) {
                if (doubleClickScheduler.consumeNormalSkip()) {
                    // A queued extra click takes this normal click's place, so
                    // the configured long-term CPS does not increase.
                    continue;
                }
                emitClick(key);
                DoubleClickScheduler.DoubleClickResult result = doubleClickScheduler
                        .tryScheduleDoubleClick(now, nextClickTime - now);
                if (result == DoubleClickScheduler.DoubleClickResult.IMMEDIATE) {
                    emitClick(key);
                }
            }
        } else {
            resetClickTimer();
            this.isHoldingBlockBreak = false;
            KeyBinding.setKeyBindState(key, false);
            ReflectionUtils.setButton(0, false);
        }
    }

    /**
     * Whether the item currently being used (right-click held) belongs to a
     * category that should pause the autoclicker. The item actually in use is
     * checked, not the held slot, so scrolling the hotbar mid-use cannot
     * misclassify it.
     */
    private boolean shouldPauseForItemUse() {
        if (!mc.thePlayer.isUsingItem()) {
            return false;
        }
        ItemStack using = mc.thePlayer.getItemInUse();
        if (using != null) {
            Item item = using.getItem();
            // ItemAppleGold extends ItemFood, so it has to be checked first.
            if (item instanceof ItemAppleGold) {
                return goldenApples.isToggled();
            }
            if (item instanceof ItemFood) {
                return food.isToggled();
            }
            if (item instanceof ItemPotion) {
                return drinkablePotions.isToggled();
            }
            if (item instanceof ItemBucketMilk) {
                return milkBucket.isToggled();
            }
            if (item instanceof ItemBow) {
                return bow.isToggled();
            }
            if (item instanceof ItemSword) {
                return swordBlock.isToggled();
            }
        }
        return otherItems.isToggled();
    }

    /**
     * Stops injecting clicks for as long as the item is being used. The click
     * timer is reset so the pause does not build up a burst of clicks that all
     * fire on the tick the item use ends, and a held break-block click is
     * released so it cannot keep mining through the pause.
     */
    private void stopClicking() {
        resetClickTimer();
        if (this.isHoldingBlockBreak) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindAttack.getKeyCode(), false);
            ReflectionUtils.setButton(0, false);
            this.isHoldingBlockBreak = false;
        }
    }

    /**
     * Clears the pending click time. Every path that stops injecting clicks
     * goes through here, so stale ticks can never fire as one CPS burst when
     * clicking resumes.
     */
    private void resetClickTimer() {
        this.nextClickTime = 0L;
        doubleClickScheduler.reset();
    }

    private void emitClick(int key) {
        KeyBinding.onTick(key);
        ReflectionUtils.setButton(0, true);
        if (cameraShake.isToggled()) {
            CameraShake.jitter(cameraShakeIntensity.getInput(), cameraShakeChance.getInput(),
                    cameraShakeMode.getInput() >= 1.0D ? CameraShake.Mode.VIBRATION : CameraShake.Mode.JITTER);
        }
    }

    private long nextDelay() {
        return nextDelay(rand);
    }

    private long nextDelay(Random random) {
        int target = Math.max(1, (int) targetCPS.getInput());
        int baseDelay = 1000 / target;

        int finalDelay;

        if (simulateExhaust.isToggled()) {
            int variation = random.nextInt(baseDelay + 1) - (baseDelay / 2);
            finalDelay = baseDelay + variation;

            if (random.nextInt(100) < 15) {
                if (random.nextBoolean()) {
                    finalDelay = 25 + random.nextInt(16);
                } else {
                    finalDelay = baseDelay + 50 + random.nextInt(41);
                }
            }

            if (random.nextInt(100) < 8) {
                int spikeMult = 50 + random.nextInt(151);
                finalDelay = (finalDelay * spikeMult) / 100;
            }

            if (random.nextInt(100) < 10) {
                finalDelay += 10 + random.nextInt(26);
            }
        } else {
            finalDelay = baseDelay + (random.nextInt(21) - 10);
        }

        return Math.max(33, Math.min(180, finalDelay));
    }

    @Override
    public List<DelayStream> sampleDelays(int count) {
        Random random = new Random();
        return Collections.singletonList(DelayStream.sample("Click", "ms", count,
                () -> nextDelay(random)));
    }

    private static void ensureHoveredSlotField() {
        if (hoveredSlotField != null) {
            return;
        }
        try {
            hoveredSlotField = GuiContainer.class.getDeclaredField("theSlot");
            hoveredSlotField.setAccessible(true);
        } catch (NoSuchFieldException e) {
            try {
                hoveredSlotField = GuiContainer.class.getDeclaredField("field_147006_u");
                hoveredSlotField.setAccessible(true);
            } catch (NoSuchFieldException ignored) {
                hoveredSlotField = null;
            }
        }
    }

    private static Slot getHoveredSlot(GuiContainer gui) {
        if (hoveredSlotField == null || gui == null) {
            return null;
        }
        try {
            Object value = hoveredSlotField.get(gui);
            if (value instanceof Slot) {
                return (Slot) value;
            }
        } catch (IllegalAccessException ignored) {
        }
        return null;
    }
}
