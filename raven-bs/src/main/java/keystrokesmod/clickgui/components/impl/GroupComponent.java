package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.setting.impl.GroupSetting;
import keystrokesmod.utility.font.RavenFontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * Collapsible group header inside a module card. Its children are indented and
 * collapsed by {@link ModuleComponent}.
 */
public class GroupComponent extends SettingRow {
    public static final float ROW_HEIGHT = 19.0f;

    public GroupSetting setting;
    public boolean opened;
    private boolean hovered;

    public GroupComponent(GroupSetting setting, ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
        this.setting = setting;
        this.opened = setting.isOpened();
    }

    @Override
    public void render() {
        float left = left();
        float top = top();

        if (this.hovered) {
            ClickGuiTheme.roundedRect(left - 6.0f, top, width() + 12.0f, ROW_HEIGHT - 2.0f, 4.0f, ClickGuiTheme.ROW_HOVER);
        }

        RavenFontRenderer renderer = ClickGuiTheme.label();
        renderer.drawString(this.setting.getName(), left, ClickGuiTheme.textY(top, ROW_HEIGHT - 2.0f, renderer),
                this.opened ? ClickGuiTheme.TEXT : ClickGuiTheme.TEXT_VALUE, false);
        drawChevron(right() - 8.0f, top + 8.5f, this.opened, ClickGuiTheme.TEXT_MUTED);
    }

    private void drawChevron(float x, float y, boolean down, int color) {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        float a = (color >> 24 & 0xFF) / 255.0f;
        float r = (color >> 16 & 0xFF) / 255.0f;
        float g = (color >> 8 & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        GL11.glColor4f(r, g, b, a);
        GL11.glLineWidth(1.0f);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        if (down) {
            GL11.glVertex2f(x, y);
            GL11.glVertex2f(x + 3.0f, y + 3.0f);
            GL11.glVertex2f(x + 6.0f, y);
        } else {
            GL11.glVertex2f(x, y + 3.0f);
            GL11.glVertex2f(x + 3.0f, y);
            GL11.glVertex2f(x + 6.0f, y + 3.0f);
        }
        GL11.glEnd();
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.hovered = mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT;
    }

    @Override
    public boolean onClick(int mouseX, int mouseY, int button) {
        if (!interactive() || (button != 0 && button != 1)) {
            return false;
        }
        if (mouseX < left() - 6.0f || mouseX > right() + 6.0f
                || mouseY < top() || mouseY > top() + ROW_HEIGHT) {
            return false;
        }
        this.opened = !this.opened;
        this.setting.setOpened(this.opened);
        moduleComponent.updateSettingPositions();
        return true;
    }

    public float getAnimationProgress() {
        return this.opened ? 1.0f : 0.0f;
    }

    public boolean isOpened() {
        return this.opened;
    }

    @Override
    public void onGuiClosed() {
        this.opened = this.setting.isOpened();
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT;
    }

    @Override
    public boolean isBaseVisible() {
        return this.setting.visible;
    }
}
