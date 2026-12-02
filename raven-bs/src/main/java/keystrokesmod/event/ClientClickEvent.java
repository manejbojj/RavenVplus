package keystrokesmod.event;

import net.minecraftforge.fml.common.eventhandler.Event;

/**
 * Client-side notification that a module injected a mouse-button press.
 *
 * <p>{@code ReflectionUtils.setButton} posts this on Forge's in-process event
 * bus after it synthesises the matching {@code MouseEvent}, and the Right
 * Clicker module posts it for its scheduled simulated clicks. HUD modules can
 * therefore count clicks made by AutoClicker, KillAura, AntiFireball and Right
 * Clicker without inspecting reflected input. Posting and handling both happen
 * inside the game process and on the client thread: no packet or other network
 * traffic is produced, so a server cannot observe this communication.</p>
 */
public class ClientClickEvent extends Event {
    private final int button;

    public ClientClickEvent(int button) {
        this.button = button;
    }

    /**
     * @return 0 for the left button, 1 for the right button.
     */
    public int getButton() {
        return button;
    }
}
