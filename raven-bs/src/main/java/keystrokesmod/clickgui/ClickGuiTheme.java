package keystrokesmod.clickgui;

import keystrokesmod.module.impl.client.Gui;
import keystrokesmod.utility.ClientTheme;
import keystrokesmod.utility.font.FontManager;
import keystrokesmod.utility.font.RavenFontRenderer;

/**
 * Visual language for the RavenV+ click GUI.
 *
 * The interface is a row of near-black category columns with maroon headers.
 * Enabled modules are red, disabled modules are off-white, and all secondary
 * controls use the same restrained red accent.
 */
public final class ClickGuiTheme {
    /** Red used for enabled module names, values and controls. */
    public static final int ACCENT = ClientTheme.ACCENT.getRGB();
    /** Deeper red used for selected pills. */
    public static final int ACCENT_PILL = 0xFF9A2B2B;
    /** Low-alpha accent for hovers and fills. */
    public static final int ACCENT_SOFT = withAlpha(ACCENT, 0x33);
    public static final int ACCENT_DIM = withAlpha(ACCENT, 0x1F);

    public static final int TEXT = 0xFFF1F1F1;
    public static final int TEXT_MUTED = 0xFFB8B8B8;
    public static final int TEXT_DIM = 0xFF7C7C7C;
    public static final int TEXT_VALUE = 0xFFE6E6E6;

    public static final int WINDOW = 0xFF101010;
    public static final int WINDOW_BORDER = 0xFF000000;
    public static final int DIVIDER = 0x1FFFFFFF;

    public static final int CARD = 0xFF161616;
    public static final int CARD_HOVER = 0xFF222222;
    public static final int CARD_BORDER = 0xFF242424;
    public static final int CARD_EXPANDED = 0xFF101010;

    public static final int PANEL = 0xFF1A1A1A;
    public static final int PANEL_BORDER = 0xFF050505;
    public static final int HEADER = ClientTheme.HEADER.getRGB();
    public static final int HEADER_BORDER = 0xFF7A1E1E;
    public static final int HEADER_TEXT = 0xFFFFFFFF;
    public static final int HEADER_COUNT = 0xFFD8D0D0;

    public static final int TRACK = 0xFF2A2A2A;
    public static final int TRACK_HOVER = 0xFF343434;
    public static final int ROW_HOVER = 0x16FFFFFF;

    public static final int NAV_TEXT = 0xFFB8B8B8;
    public static final int NAV_TEXT_HOVER = 0xFFF1F1F1;
    public static final int NAV_HOVER = 0x16FFFFFF;

    public static final int INPUT = 0xFF0A0A0A;
    public static final int INPUT_FOCUSED = 0xFF111111;
    public static final int INPUT_BORDER = 0xFF2A2A2A;

    public static final int LIST_ROW_A = 0xFF101010;
    public static final int LIST_ROW_B = 0xFF161616;
    public static final int LIST_ROW_HOVER = 0xFF2B2020;
    public static final int LIST_TEXT = 0xFFD8D8D8;
    public static final int LIST_SUBTEXT = 0xFF9A9A9A;
    public static final int SELECTION = withAlpha(ACCENT, 0x50);

    public static final int DANGER = 0xFFFF6B6B;

    private ClickGuiTheme() {
    }

    public static RavenFontRenderer brand() {
        return font(21.0f);
    }

    public static RavenFontRenderer title() {
        return FontManager.getClickGuiRenderer("Sf-Bold", 15.0f);
    }

    public static RavenFontRenderer header() {
        return font(9.0f);
    }

    /** Module/header type shrinks only when the strip has to make room. */
    public static RavenFontRenderer columnFont(float columnWidth) {
        return font(Math.max(7.0f, Math.min(9.0f, columnWidth / 11.0f)));
    }

    public static RavenFontRenderer nav() {
        return font(10.0f);
    }

    public static RavenFontRenderer label() {
        return font(9.0f);
    }

    public static RavenFontRenderer desc() {
        return font(8.5f);
    }

    public static RavenFontRenderer small() {
        return font(8.0f);
    }

    public static RavenFontRenderer font(float pixelHeight) {
        return FontManager.getClickGuiRenderer(Gui.getSelectedFontName(), pixelHeight);
    }

    /** Vertically centres text drawn with a pixel-height renderer inside a row. */
    public static float textY(float top, float height, RavenFontRenderer renderer) {
        float glyphHeight = Math.max(1.0f, renderer.getTextBottomOffset() - renderer.getTextTopOffset());
        return top + (height - glyphHeight) / 2.0f - renderer.getTextTopOffset();
    }

    /** Draws text clipped with an ellipsis when it does not fit the given width. */
    public static void drawTrimmed(RavenFontRenderer renderer, String text, float x, float y,
                                   int color, float maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 1.0f) {
            return;
        }
        if (renderer.getStringWidth(text) <= maxWidth) {
            renderer.drawString(text, x, y, color, false);
            return;
        }
        String ellipsis = "...";
        if (renderer.getStringWidth(ellipsis) > maxWidth) {
            return;
        }
        String trimmed = text;
        while (trimmed.length() > 1 && renderer.getStringWidth(trimmed + ellipsis) > maxWidth) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        String result = trimmed.trim() + ellipsis;
        if (renderer.getStringWidth(result) <= maxWidth) {
            renderer.drawString(result, x, y, color, false);
        }
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    public static int mix(int colorA, int colorB, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int a = (int) (((colorA >> 24) & 0xFF) + ((((colorB >> 24) & 0xFF) - ((colorA >> 24) & 0xFF)) * t));
        int r = (int) (((colorA >> 16) & 0xFF) + ((((colorB >> 16) & 0xFF) - ((colorA >> 16) & 0xFF)) * t));
        int g = (int) (((colorA >> 8) & 0xFF) + ((((colorB >> 8) & 0xFF) - ((colorA >> 8) & 0xFF)) * t));
        int b = (int) ((colorA & 0xFF) + (((colorB & 0xFF) - (colorA & 0xFF)) * t));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Convenience for the rounded-rect helper, which takes corners not size. */
    public static void roundedRect(float x, float y, float width, float height, float radius, int color) {
        if (width <= 0.0f || height <= 0.0f) {
            return;
        }
        keystrokesmod.utility.RenderUtils.drawRoundedRectangle(x, y, x + width, y + height, radius, color);
    }

    public static void roundedOutlineBox(float x, float y, float width, float height, float radius,
                                         int fillColor, int borderColor) {
        roundedRect(x, y, width, height, radius + 0.5f, borderColor);
        roundedRect(x + 1.0f, y + 1.0f, width - 2.0f, height - 2.0f, Math.max(1.0f, radius - 0.5f), fillColor);
    }
}
