package keystrokesmod.event;

import net.minecraftforge.fml.common.eventhandler.Event;

public class PostMouseSelectionEvent extends Event {
    private final boolean runTick;

    public PostMouseSelectionEvent(boolean runTick) {
        this.runTick = runTick;
    }

    /** True when posted from the gameplay runTick pass, false from renderWorld. */
    public boolean isRunTick() {
        return runTick;
    }
}
