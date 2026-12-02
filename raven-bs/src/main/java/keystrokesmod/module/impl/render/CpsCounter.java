package keystrokesmod.module.impl.render;

import keystrokesmod.event.ClientClickEvent;
import keystrokesmod.module.Module;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.CpsTracker;
import keystrokesmod.utility.ReflectionUtils;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.Utils;
import keystrokesmod.utility.font.FontManager;
import keystrokesmod.utility.font.RavenFontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.awt.Color;
import java.io.IOException;

/**
 * Exact left/right clicks-per-second overlay.
 *
 * <p>Physical presses are timestamped when Forge delivers the {@link MouseEvent}.
 * Presses injected by client modules arrive through {@link ClientClickEvent},
 * which {@link ReflectionUtils#setButton(int, boolean)} posts on the in-process
 * Forge event bus; AutoClicker, KillAura and AntiFireball all inject through
 * that method, and Right Clicker posts the event directly for its scheduled
 * clicks. The bus stays inside the game process and the client thread: no
 * packet or other network traffic is produced, so a server cannot observe that
 * the modules talked to each other. The number on screen is the count of
 * timestamps inside the trailing second, so no tick-based extrapolation is
 * involved. Client clicks are included by default; the setting can exclude them.</p>
 *
 * <p>BridgeAssist placements never post a mouse event and are not counted.
 * Physical input from hardware or external software still arrives as a normal
 * mouse event and is counted.</p>
 */
public class CpsCounter extends Module {
    private static final String[] MODE_OPTIONS = new String[]{"Left + Right", "Left", "Right"};
    private static final String[] FONT_OPTIONS = FontManager.getHudFontOptions();

    private static final long WINDOW_NANOS = 1_000_000_000L;
    private static final int TRACKER_CAPACITY = 1024;

    private static final float DEFAULT_RELATIVE_X = 0.5f;
    private static final float DEFAULT_RELATIVE_Y = 0.12f;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int BACKGROUND_COLOR = new Color(0, 0, 0, 110).getRGB();
    private static final int EDIT_OUTLINE_COLOR = 0xFFFFFFFF;

    private final SliderSetting mode;
    private final ButtonSetting countClientClicks;
    private final SliderSetting font;
    private final SliderSetting scale;
    private final ButtonSetting drawBackground;
    private final ButtonSetting textShadow;

    private final CpsTracker leftClicks = new CpsTracker(TRACKER_CAPACITY, WINDOW_NANOS);
    private final CpsTracker rightClicks = new CpsTracker(TRACKER_CAPACITY, WINDOW_NANOS);
    private final CpsTracker clientLeftClicks = new CpsTracker(TRACKER_CAPACITY, WINDOW_NANOS);
    private final CpsTracker clientRightClicks = new CpsTracker(TRACKER_CAPACITY, WINDOW_NANOS);

    private float posX = Float.NaN;
    private float posY = Float.NaN;
    private float relativePosX = Float.NaN;
    private float relativePosY = Float.NaN;

    private String cachedText;
    private int cachedLeft = -1;
    private int cachedRight = -1;
    private int cachedMode = -1;

    public CpsCounter() {
        super("CPS Counter", category.render);
        this.registerSetting(new DescriptionSetting("Precise clicks per second."));
        this.registerSetting(mode = new SliderSetting("Mode", 0, MODE_OPTIONS));
        this.registerSetting(countClientClicks = new ButtonSetting("Count client clicks", true));
        this.registerSetting(font = new SliderSetting("Font", 0, FONT_OPTIONS));
        this.registerSetting(scale = new SliderSetting("Scale", 1.0, 0.5, 2.0, 0.1));
        this.registerSetting(new ButtonSetting("Edit position", () -> mc.displayGuiScreen(new EditScreen())));
        this.registerSetting(drawBackground = new ButtonSetting("Draw background", false));
        this.registerSetting(textShadow = new ButtonSetting("Text shadow", true));

        mode.setTooltip("Which click counters are drawn.");
        countClientClicks.setTooltip("Count clicks injected by AutoClicker, KillAura, AntiFireball and Right Clicker. Client-side only.");
        font.setTooltip("Overlay font.");
        scale.setTooltip("Overlay text size.");
    }

    @Override
    public void onEnable() {
        resetCounts();
    }

    @Override
    public void onDisable() {
        resetCounts();
    }

    private void resetCounts() {
        leftClicks.clear();
        rightClicks.clear();
        clientLeftClicks.clear();
        clientRightClicks.clear();
        cachedText = null;
        cachedLeft = -1;
        cachedRight = -1;
        cachedMode = -1;
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (!event.buttonstate || event.button < 0 || event.button > 1) {
            return;
        }
        // Presses injected by client modules are announced through
        // ClientClickEvent instead; skipping the synthetic MouseEvent here keeps
        // them from being counted twice.
        if (ReflectionUtils.isPostingSyntheticMouseEvent()) {
            return;
        }
        if (!shouldCount()) {
            return;
        }

        long now = System.nanoTime();
        if (event.button == 0) {
            leftClicks.add(now);
        }
        else {
            rightClicks.add(now);
        }
    }

    /**
     * Receives the client-only announcement posted by
     * {@link ReflectionUtils#setButton(int, boolean)}. Nothing here touches the
     * network, so server-side anticheats gain no signal from it.
     */
    @SubscribeEvent
    public void onClientClick(ClientClickEvent event) {
        if (!countClientClicks.isToggled()) {
            return;
        }
        if (!shouldCount()) {
            return;
        }

        long now = System.nanoTime();
        if (event.getButton() == 0) {
            clientLeftClicks.add(now);
        }
        else if (event.getButton() == 1) {
            clientRightClicks.add(now);
        }
    }

    private boolean shouldCount() {
        // GUI clicks and F3-debug clicks are not gameplay input, and the overlay
        // is hidden in both cases.
        return Utils.nullCheck() && mc.currentScreen == null && !mc.gameSettings.showDebugInfo;
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!shouldCount()) {
            return;
        }
        draw(false);
    }

    private Bounds draw(boolean editing) {
        ScaledResolution resolution = new ScaledResolution(mc);
        syncPositionToResolution(resolution);

        long now = System.nanoTime();
        int left = leftClicks.count(now);
        int right = rightClicks.count(now);
        int clientLeft = clientLeftClicks.count(now);
        int clientRight = clientRightClicks.count(now);
        // The setting is applied here as well as when clicks are recorded, so
        // turning it off drops the client share immediately instead of leaving
        // it in the total until those timestamps age out of the window.
        if (countClientClicks.isToggled()) {
            left += clientLeft;
            right += clientRight;
        }
        String text = buildText(left, right);
        RavenFontRenderer renderer = getFontRenderer();

        int textWidth = renderer.getStringWidth(text);
        int textHeight = renderer.getFontHeight();
        int padding = Math.max(1, Math.round(2.0f * getSelectedScale()));
        int textYOffset = padding - renderer.getTextTopOffset();

        // posX is the horizontal centre of the box and posY is its top edge, so
        // the overlay stays centred while the click counts change width.
        float contentWidth = textWidth + padding * 2.0f;
        float leftEdge = posX - contentWidth / 2.0f;
        float top = posY;
        float rightEdge = leftEdge + contentWidth;
        float bottom = top + textHeight + padding * 2.0f;

        if (drawBackground.isToggled()) {
            RenderUtils.drawRect(leftEdge, top, rightEdge, bottom, BACKGROUND_COLOR);
        }
        renderer.drawString(text, leftEdge + padding, top + textYOffset, TEXT_COLOR, textShadow.isToggled());

        if (!editing) {
            return null;
        }

        drawOutline(leftEdge - 1.0f, top - 1.0f, rightEdge + 1.0f, bottom + 1.0f);
        return new Bounds(leftEdge, top, rightEdge, bottom);
    }

    private String buildText(int left, int right) {
        int selected = (int) Math.max(0, Math.min(MODE_OPTIONS.length - 1, mode.getInput()));
        if (cachedText != null && left == cachedLeft && right == cachedRight && selected == cachedMode) {
            return cachedText;
        }

        String text;
        if (selected == 1) {
            text = "LMB " + left + " CPS";
        }
        else if (selected == 2) {
            text = "RMB " + right + " CPS";
        }
        else {
            text = "LMB " + left + " CPS   RMB " + right + " CPS";
        }

        cachedText = text;
        cachedLeft = left;
        cachedRight = right;
        cachedMode = selected;
        return text;
    }

    private RavenFontRenderer getFontRenderer() {
        String[] options = font.getOptions();
        int index = (int) Math.max(0, Math.min(options.length - 1, font.getInput()));
        return FontManager.getHudRenderer(options[index], getSelectedScale());
    }

    private float getSelectedScale() {
        return (float) scale.getInput();
    }

    public float getPosX() {
        syncPositionToResolution();
        return posX;
    }

    public float getPosY() {
        syncPositionToResolution();
        return posY;
    }

    public float getRelativePosX() {
        syncPositionToResolution();
        return relativePosX;
    }

    public float getRelativePosY() {
        syncPositionToResolution();
        return relativePosY;
    }

    public void setRelativePosition(float normalizedX, float normalizedY) {
        relativePosX = normalizedX;
        relativePosY = normalizedY;
        syncPositionToResolution();
    }

    public void setAbsolutePosition(float absoluteX, float absoluteY) {
        setAbsolutePosition(absoluteX, absoluteY, new ScaledResolution(mc));
    }

    public void resetPosition() {
        setRelativePosition(DEFAULT_RELATIVE_X, DEFAULT_RELATIVE_Y);
    }

    private void syncPositionToResolution() {
        syncPositionToResolution(new ScaledResolution(mc));
    }

    private void syncPositionToResolution(ScaledResolution resolution) {
        int scaledWidth = Math.max(1, resolution.getScaledWidth());
        int scaledHeight = Math.max(1, resolution.getScaledHeight());

        if (Float.isNaN(relativePosX) || Float.isNaN(relativePosY)) {
            if (Float.isNaN(posX) || Float.isNaN(posY)) {
                relativePosX = DEFAULT_RELATIVE_X;
                relativePosY = DEFAULT_RELATIVE_Y;
            }
            else {
                relativePosX = posX / scaledWidth;
                relativePosY = posY / scaledHeight;
            }
        }

        posX = relativePosX * scaledWidth;
        posY = relativePosY * scaledHeight;
    }

    private void setAbsolutePosition(float absoluteX, float absoluteY, ScaledResolution resolution) {
        posX = absoluteX;
        posY = absoluteY;
        relativePosX = absoluteX / Math.max(1, resolution.getScaledWidth());
        relativePosY = absoluteY / Math.max(1, resolution.getScaledHeight());
    }

    private void drawOutline(float left, float top, float right, float bottom) {
        RenderUtils.drawRect(left, top, right, top + 1.0f, EDIT_OUTLINE_COLOR);
        RenderUtils.drawRect(left, bottom - 1.0f, right, bottom, EDIT_OUTLINE_COLOR);
        RenderUtils.drawRect(left, top, left + 1.0f, bottom, EDIT_OUTLINE_COLOR);
        RenderUtils.drawRect(right - 1.0f, top, right, bottom, EDIT_OUTLINE_COLOR);
    }

    private static final class Bounds {
        private final float left;
        private final float top;
        private final float right;
        private final float bottom;

        private Bounds(float left, float top, float right, float bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }
    }

    private class EditScreen extends GuiScreen {
        private GuiButtonExt resetPosition;
        private boolean dragging;
        private float minX;
        private float minY;
        private float maxX;
        private float maxY;
        private float actualX;
        private float actualY;
        private float lastActualX;
        private float lastActualY;
        private int lastMouseX;
        private int lastMouseY;

        @Override
        public void initGui() {
            super.initGui();
            this.buttonList.add(this.resetPosition = new GuiButtonExt(1, this.width - 90, this.height - 25, 85, 20, "Reset position"));
            syncPositionToResolution(new ScaledResolution(this.mc));
            this.actualX = posX;
            this.actualY = posY;
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            ScaledResolution resolution = new ScaledResolution(this.mc);
            if (!this.dragging) {
                syncPositionToResolution(resolution);
                this.actualX = posX;
                this.actualY = posY;
            }

            drawRect(0, 0, this.width, this.height, -1308622848);
            setAbsolutePosition(this.actualX, this.actualY, resolution);

            Bounds bounds = draw(true);
            this.minX = bounds.left;
            this.minY = bounds.top;
            this.maxX = bounds.right;
            this.maxY = bounds.bottom;
            this.actualX = posX;
            this.actualY = posY;

            String message = "Drag the CPS counter to move it.";
            int textX = resolution.getScaledWidth() / 2 - this.fontRendererObj.getStringWidth(message) / 2;
            int textY = resolution.getScaledHeight() / 2 - 20;
            RenderUtils.drawColoredString(message, '-', textX, textY, 2L, 0L, true, this.mc.fontRendererObj);

            super.drawScreen(mouseX, mouseY, partialTicks);
        }

        @Override
        protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
            super.mouseClickMove(mouseX, mouseY, button, timeSinceLastClick);
            if (button != 0) {
                return;
            }

            if (this.dragging) {
                this.actualX = this.lastActualX + (mouseX - this.lastMouseX);
                this.actualY = this.lastActualY + (mouseY - this.lastMouseY);
            }
            else if (mouseX >= this.minX && mouseX <= this.maxX && mouseY >= this.minY && mouseY <= this.maxY) {
                this.dragging = true;
                this.lastMouseX = mouseX;
                this.lastMouseY = mouseY;
                this.lastActualX = this.actualX;
                this.lastActualY = this.actualY;
            }
        }

        @Override
        protected void mouseReleased(int mouseX, int mouseY, int state) {
            super.mouseReleased(mouseX, mouseY, state);
            if (state == 0) {
                this.dragging = false;
            }
        }

        @Override
        public void actionPerformed(GuiButton button) throws IOException {
            if (button == this.resetPosition) {
                resetPosition();
                this.actualX = posX;
                this.actualY = posY;
            }
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }
}
