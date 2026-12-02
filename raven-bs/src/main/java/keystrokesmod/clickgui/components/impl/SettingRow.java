package keystrokesmod.clickgui.components.impl;

import keystrokesmod.Raven;
import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.clickgui.components.Component;
import keystrokesmod.utility.font.RavenFontRenderer;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared geometry for every control that lives inside a module card.
 *
 * {@link #o} is an offset from the top of the card list (not the card itself),
 * so rows stay aligned while the category scrolls.
 */
public abstract class SettingRow extends Component {
    protected final ModuleComponent module;
    /** Alias used by the older text/list controls. */
    protected final ModuleComponent moduleComponent;
    public float o;
    private float indent;

    protected SettingRow(ModuleComponent module, float o) {
        this.module = module;
        this.moduleComponent = module;
        this.o = o;
    }

    @Override
    public void updateHeight(float offset) {
        this.o = offset;
    }

    @Override
    public float getOffset() {
        return this.o;
    }

    public void setIndent(float indent) {
        this.indent = indent;
    }

    public float getIndent() {
        return indent;
    }

    protected float left() {
        return module.categoryComponent.getX() + 14.0f + indent;
    }

    protected float right() {
        return module.categoryComponent.getX() + module.categoryComponent.getWidth() - 14.0f;
    }

    protected float top() {
        return module.categoryComponent.getModuleY() + o;
    }

    protected float width() {
        return Math.max(1.0f, right() - left());
    }

    protected boolean interactive() {
        return module.isOpened && module.settingsInteractive();
    }

    protected void markUnsaved() {
        if (Raven.currentProfile != null) {
            Raven.currentProfile.getModule().saved = false;
        }
    }

    public String getGroupName() {
        return "";
    }

    /** Small hover card for settings that declare explanatory text. */
    protected void drawSettingTooltip(int mouseX, int mouseY, String tooltip) {
        if (tooltip == null || tooltip.isEmpty()) {
            return;
        }

        RavenFontRenderer renderer = ClickGuiTheme.small();
        List<String> lines = wrapTooltip(tooltip, renderer, 160.0f);
        float textWidth = 0.0f;
        for (String line : lines) {
            textWidth = Math.max(textWidth, renderer.getStringWidth(line));
        }

        float padding = 4.0f;
        float lineHeight = 10.0f;
        float boxWidth = textWidth + padding * 2.0f;
        float boxHeight = lines.size() * lineHeight + padding * 2.0f - 2.0f;
        float x = mouseX + 9.0f;
        float y = mouseY + 9.0f;

        if (Raven.clickGui != null) {
            float maxX = Raven.clickGui.width - 4.0f;
            float maxY = Raven.clickGui.height - 4.0f;
            if (x + boxWidth > maxX) {
                x = mouseX - boxWidth - 9.0f;
            }
            if (y + boxHeight > maxY) {
                y = mouseY - boxHeight - 9.0f;
            }
            x = Math.max(4.0f, x);
            y = Math.max(4.0f, y);
        }

        ClickGuiTheme.roundedOutlineBox(x, y, boxWidth, boxHeight, 4.0f,
                ClickGuiTheme.CARD, ClickGuiTheme.INPUT_BORDER);
        float textY = y + padding;
        for (String line : lines) {
            renderer.drawString(line, x + padding, textY, ClickGuiTheme.TEXT_VALUE, false);
            textY += lineHeight;
        }
    }

    private static List<String> wrapTooltip(String text, RavenFontRenderer renderer, float maxWidth) {
        List<String> lines = new ArrayList<String>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            String candidate = line.length() == 0 ? word : line.toString() + " " + word;
            if (line.length() > 0 && renderer.getStringWidth(candidate) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }
}
