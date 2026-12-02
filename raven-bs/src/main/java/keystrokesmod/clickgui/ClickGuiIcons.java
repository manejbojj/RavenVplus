package keystrokesmod.clickgui;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * Small resolution-independent vector icons for the sidebar.
 *
 * Everything is drawn with immediate-mode primitives inside a 1x1 box, so the
 * icons stay crisp at any GUI scale and need no texture assets.
 */
public final class ClickGuiIcons {
    public static final int SEARCH = 0;
    public static final int COMBAT = 1;
    public static final int MOVEMENT = 2;
    public static final int PLAYER = 3;
    public static final int WORLD = 4;
    public static final int RENDER = 5;
    public static final int MINIGAMES = 6;
    public static final int FUN = 7;
    public static final int OTHER = 8;
    public static final int CLIENT = 9;
    public static final int PROFILES = 10;
    public static final int SCRIPTS = 11;

    private ClickGuiIcons() {
    }

    public static void draw(int icon, float x, float y, float size, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.15f);
        setColor(color);

        switch (icon) {
            case SEARCH:
                strokeCircle(x, y, size, 0.42f, 0.42f, 0.26f, 22);
                line(x, y, size, 0.61f, 0.61f, 0.86f, 0.86f);
                break;
            case COMBAT:
                line(x, y, size, 0.20f, 0.84f, 0.80f, 0.18f);
                line(x, y, size, 0.80f, 0.84f, 0.20f, 0.18f);
                line(x, y, size, 0.22f, 0.66f, 0.38f, 0.82f);
                line(x, y, size, 0.78f, 0.66f, 0.62f, 0.82f);
                break;
            case MOVEMENT:
                polyline(x, y, size, new float[]{0.24f, 0.20f, 0.50f, 0.48f, 0.24f, 0.76f});
                polyline(x, y, size, new float[]{0.48f, 0.20f, 0.74f, 0.48f, 0.48f, 0.76f});
                break;
            case PLAYER:
                strokeCircle(x, y, size, 0.50f, 0.30f, 0.17f, 18);
                arc(x, y, size, 0.50f, 0.92f, 0.34f, 180, 360, 18);
                break;
            case WORLD:
                strokeCircle(x, y, size, 0.50f, 0.50f, 0.36f, 28);
                line(x, y, size, 0.14f, 0.50f, 0.86f, 0.50f);
                line(x, y, size, 0.50f, 0.14f, 0.50f, 0.86f);
                line(x, y, size, 0.23f, 0.31f, 0.77f, 0.31f);
                line(x, y, size, 0.23f, 0.69f, 0.77f, 0.69f);
                break;
            case RENDER:
                polyline(x, y, size, new float[]{0.06f, 0.50f, 0.30f, 0.32f, 0.50f, 0.25f, 0.70f, 0.32f, 0.94f, 0.50f});
                polyline(x, y, size, new float[]{0.06f, 0.50f, 0.30f, 0.68f, 0.50f, 0.75f, 0.70f, 0.68f, 0.94f, 0.50f});
                fillCircle(x, y, size, 0.50f, 0.50f, 0.12f, 20);
                break;
            case MINIGAMES:
                polyline(x, y, size, new float[]{0.30f, 0.18f, 0.70f, 0.18f, 0.67f, 0.52f, 0.50f, 0.63f, 0.33f, 0.52f, 0.30f, 0.18f});
                arc(x, y, size, 0.30f, 0.30f, 0.14f, 90, 270, 10);
                arc(x, y, size, 0.70f, 0.30f, 0.14f, 270, 90, 10);
                line(x, y, size, 0.50f, 0.63f, 0.50f, 0.78f);
                line(x, y, size, 0.34f, 0.84f, 0.66f, 0.84f);
                break;
            case FUN:
                strokeCircle(x, y, size, 0.50f, 0.50f, 0.36f, 28);
                fillCircle(x, y, size, 0.37f, 0.38f, 0.05f, 10);
                fillCircle(x, y, size, 0.63f, 0.38f, 0.05f, 10);
                arc(x, y, size, 0.50f, 0.48f, 0.22f, 20, 160, 14);
                break;
            case OTHER:
                line(x, y, size, 0.16f, 0.30f, 0.84f, 0.30f);
                line(x, y, size, 0.16f, 0.50f, 0.84f, 0.50f);
                line(x, y, size, 0.16f, 0.70f, 0.84f, 0.70f);
                fillCircle(x, y, size, 0.34f, 0.30f, 0.075f, 12);
                fillCircle(x, y, size, 0.66f, 0.50f, 0.075f, 12);
                fillCircle(x, y, size, 0.44f, 0.70f, 0.075f, 12);
                break;
            case CLIENT:
                strokeCircle(x, y, size, 0.50f, 0.50f, 0.20f, 20);
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * 2.0 * i / 8.0;
                    float x1 = (float) (0.50 + Math.cos(angle) * 0.27);
                    float y1 = (float) (0.50 + Math.sin(angle) * 0.27);
                    float x2 = (float) (0.50 + Math.cos(angle) * 0.40);
                    float y2 = (float) (0.50 + Math.sin(angle) * 0.40);
                    line(x, y, size, x1, y1, x2, y2);
                }
                break;
            case PROFILES:
                polyline(x, y, size, new float[]{0.30f, 0.14f, 0.70f, 0.14f, 0.70f, 0.86f, 0.50f, 0.69f, 0.30f, 0.86f, 0.30f, 0.14f});
                break;
            case SCRIPTS:
                polyline(x, y, size, new float[]{0.28f, 0.12f, 0.64f, 0.12f, 0.76f, 0.25f, 0.76f, 0.88f, 0.28f, 0.88f, 0.28f, 0.12f});
                line(x, y, size, 0.38f, 0.42f, 0.66f, 0.42f);
                line(x, y, size, 0.38f, 0.56f, 0.66f, 0.56f);
                line(x, y, size, 0.38f, 0.70f, 0.56f, 0.70f);
                break;
            default:
                strokeCircle(x, y, size, 0.5f, 0.5f, 0.34f, 24);
                break;
        }

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.popMatrix();
    }

    private static void setColor(int color) {
        float a = (color >> 24 & 0xFF) / 255.0f;
        float r = (color >> 16 & 0xFF) / 255.0f;
        float g = (color >> 8 & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        GL11.glColor4f(r, g, b, a);
        GlStateManager.color(r, g, b, a);
    }

    private static void line(float ox, float oy, float size, float x1, float y1, float x2, float y2) {
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex2f(ox + x1 * size, oy + y1 * size);
        GL11.glVertex2f(ox + x2 * size, oy + y2 * size);
        GL11.glEnd();
    }

    private static void polyline(float ox, float oy, float size, float[] points) {
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i + 1 < points.length; i += 2) {
            GL11.glVertex2f(ox + points[i] * size, oy + points[i + 1] * size);
        }
        GL11.glEnd();
    }

    private static void strokeCircle(float ox, float oy, float size, float cx, float cy, float radius, int steps) {
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < steps; i++) {
            double angle = Math.PI * 2.0 * i / steps;
            GL11.glVertex2f((float) (ox + (cx + Math.cos(angle) * radius) * size),
                    (float) (oy + (cy + Math.sin(angle) * radius) * size));
        }
        GL11.glEnd();
    }

    private static void fillCircle(float ox, float oy, float size, float cx, float cy, float radius, int steps) {
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(ox + cx * size, oy + cy * size);
        for (int i = 0; i <= steps; i++) {
            double angle = Math.PI * 2.0 * i / steps;
            GL11.glVertex2f((float) (ox + (cx + Math.cos(angle) * radius) * size),
                    (float) (oy + (cy + Math.sin(angle) * radius) * size));
        }
        GL11.glEnd();
    }

    private static void arc(float ox, float oy, float size, float cx, float cy, float radius,
                            float startDegrees, float endDegrees, int steps) {
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i <= steps; i++) {
            double angle = Math.toRadians(startDegrees + (endDegrees - startDegrees) * i / steps);
            GL11.glVertex2f((float) (ox + (cx + Math.cos(angle) * radius) * size),
                    (float) (oy + (cy + Math.sin(angle) * radius) * size));
        }
        GL11.glEnd();
    }

    public static int iconForCategory(String category) {
        if (category == null) {
            return OTHER;
        }
        switch (category.toLowerCase()) {
            case "combat":
                return COMBAT;
            case "movement":
                return MOVEMENT;
            case "player":
                return PLAYER;
            case "world":
                return WORLD;
            case "render":
                return RENDER;
            case "minigames":
                return MINIGAMES;
            case "fun":
                return FUN;
            case "client":
                return CLIENT;
            case "profiles":
                return PROFILES;
            case "scripts":
                return SCRIPTS;
            default:
                return OTHER;
        }
    }
}
