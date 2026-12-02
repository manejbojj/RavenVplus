package keystrokesmod.module.impl.player;

import keystrokesmod.event.RightClickDelayTickEvent;
import keystrokesmod.event.RightClickMouseEvent;
import keystrokesmod.event.SendPacketEvent;
import keystrokesmod.mixin.impl.accessor.IAccessorMinecraft;
import keystrokesmod.module.DelayStream;
import keystrokesmod.module.DynamicDelay;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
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
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Collections;
import java.util.List;
import java.util.Random;

public class FastPlace extends Module implements DynamicDelay {
    public SliderSetting tickDelay;
    public SliderSetting delayVariance;
    public SliderSetting activationTime;
    public ButtonSetting cameraShake;
    public SliderSetting cameraShakeIntensity;
    public SliderSetting cameraShakeChance;
    public SliderSetting cameraShakeMode;
    public ButtonSetting blocksOnly, pitchCheck;
    public ButtonSetting ignoredHeldItemsToggle;
    public ItemListSetting ignoredHeldItems;
    public ButtonSetting blockBlacklistToggle;
    public BlockListSetting blockBlacklist;
    private long rightClickStartTime;
    private final Random random = new Random();

    public FastPlace() {
        super("Fast Place", Module.category.player, 0);
        this.registerSetting(new DescriptionSetting("Right Clicker owns the rate while it is enabled."));
        this.registerSetting(tickDelay = new SliderSetting("Tick delay", 1.0, 0.0, 3.0, 1.0));
        tickDelay.setTooltip("Place delay in ticks. Right Clicker takes over while it is enabled.");
        this.registerSetting(delayVariance = new SliderSetting("Delay variance", " ticks", 0.0, 0.0, 3.0, 1.0));
        delayVariance.resetWhenProfileKeyMissing();
        delayVariance.setTooltip("Randomly varies the tick delay by up to this many ticks; 0 keeps it fixed. Right Clicker takes over while it is enabled.");
        this.registerSetting(activationTime = new SliderSetting("Activation time", "ms", 0.0, 0.0, 100.0, 5.0));
        this.registerSetting(cameraShake = new ButtonSetting("Camera shake", false));
        cameraShake.setTooltip("Slightly jitters the camera on right clicks Fast Place handles (client-side only).");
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
        this.registerSetting(blocksOnly = new ButtonSetting("Blocks only", true));
        this.registerSetting(pitchCheck = new ButtonSetting("Pitch check", false));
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
        ignoredHeldItems.setVisible(ignoredHeldItemsToggle.isToggled(), this);
        blockBlacklist.setVisible(blockBlacklistToggle.isToggled(), this);
        cameraShakeIntensity.setVisible(cameraShake.isToggled(), this);
        cameraShakeChance.setVisible(cameraShake.isToggled(), this);
        cameraShakeMode.setVisible(cameraShake.isToggled(), this);
    }

    @SubscribeEvent
    public void onRightClickDelayTick(RightClickDelayTickEvent e) {
        if (!Utils.nullCheck() || !mc.inGameHasFocus) {
            resetClickState();
            return;
        }
        if (!isRightClickActive()) {
            resetClickState();
            return;
        }

        long now = System.currentTimeMillis();
        if (rightClickStartTime == 0L) {
            rightClickStartTime = now;
        }

        // The standalone Right Clicker owns the right-click rate while it is
        // enabled, but Fast Place's activation timer still tracks so its own
        // camera shake and packet conditions keep the same delay.
        if (ModuleManager.rightClicker != null && ModuleManager.rightClicker.isEnabled()) {
            return;
        }

        if (!canFastPlace(now, true)) {
            return;
        }

        int delay = nextTickDelay(this.random);

        if (delay == 0) {
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(0);
        }
        else if (((IAccessorMinecraft) mc).getRightClickDelayTimer() > delay) {
            ((IAccessorMinecraft) mc).setRightClickDelayTimer(delay);
        }
    }

    @SubscribeEvent
    public void onRightClickMouse(RightClickMouseEvent e) {
        if (RightClicker.isHandlingScheduledClick()) {
            return;
        }
        if (!cameraShake.isToggled() || !Utils.nullCheck() || e.isCanceled()) {
            return;
        }
        if (!isPlaceableItem(mc.thePlayer.getHeldItem())) {
            return;
        }
        if (!canFastPlace(System.currentTimeMillis(), true)) {
            return;
        }
        CameraShake.jitter(cameraShakeIntensity.getInput(), cameraShakeChance.getInput(),
                cameraShakeMode.getInput() >= 1.0D ? CameraShake.Mode.VIBRATION : CameraShake.Mode.JITTER);
    }

    @SubscribeEvent
    public void onSendPacket(SendPacketEvent e) {
        if (!Utils.nullCheck() || !(e.getPacket() instanceof C08PacketPlayerBlockPlacement)) {
            return;
        }

        C08PacketPlayerBlockPlacement packet = (C08PacketPlayerBlockPlacement) e.getPacket();
        if (packet.getPlacedBlockDirection() != 255) {
            return;
        }

        ItemStack packetStack = packet.getStack();
        if (packetStack == null || !(packetStack.getItem() instanceof ItemBlock)) {
            return;
        }

        if (!canFastPlace(System.currentTimeMillis(), true)) {
            return;
        }

        if (Math.random() < 0.7) {
            e.setCanceled(true);
        }
    }

    private int nextTickDelay(Random random) {
        int delay = (int) tickDelay.getInput();
        int variance = (int) delayVariance.getInput();
        if (variance > 0) {
            int min = Math.max(0, delay - variance);
            int max = Math.min(3, delay + variance);
            delay = min + random.nextInt(max - min + 1);
        }
        return delay;
    }

    @Override
    public List<DelayStream> sampleDelays(int count) {
        Random random = new Random();
        return Collections.singletonList(DelayStream.sample("Place", "ticks", count,
                () -> (long) nextTickDelay(random)));
    }

    private void resetClickState() {
        rightClickStartTime = 0L;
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

    private boolean canFastPlace(long now, boolean requireActivationDelay) {
        if (!isHeldItemAllowed()) {
            return false;
        }
        return passesConditions(now, requireActivationDelay);
    }

    private boolean isHeldItemAllowed() {
        if (!blocksOnly.isToggled()) {
            return true;
        }
        ItemStack item = mc.thePlayer.getHeldItem();
        return item != null && item.getItem() instanceof ItemBlock;
    }

    private boolean passesConditions(long now, boolean requireActivationDelay) {
        if (pitchCheck.isToggled() && mc.thePlayer.rotationPitch < 70.0f) {
            return false;
        }
        if (ignoredHeldItemsToggle.isToggled() && ignoredHeldItems.matches(mc.thePlayer.getHeldItem())) {
            return false;
        }
        if (isBlockedHoverBlock()) {
            return false;
        }
        return !requireActivationDelay || now - rightClickStartTime >= (long) activationTime.getInput();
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
