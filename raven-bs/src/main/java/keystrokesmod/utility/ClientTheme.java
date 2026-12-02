package keystrokesmod.utility;

import java.awt.Color;

/**
 * Default accent colours shared by the click GUI, the HUD and module settings.
 *
 * <p>The values are the click GUI's own reds: the light red used for enabled
 * module names and controls, and the deeper red used for the category headers.
 * Keeping them here means the HUD and the module defaults follow the interface
 * instead of drifting away from it.</p>
 */
public final class ClientTheme {
    /** Light red used by the click GUI for enabled modules and sliders. */
    public static final Color ACCENT = new Color(0xF0, 0x4B, 0x4B);

    /** Deeper red used by the click GUI category headers. */
    public static final Color HEADER = new Color(0xA5, 0x2A, 0x2A);

    private ClientTheme() {
    }
}
