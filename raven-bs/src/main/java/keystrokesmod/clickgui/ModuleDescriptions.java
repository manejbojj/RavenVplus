package keystrokesmod.clickgui;

import java.util.HashMap;
import java.util.Map;

/**
 * One-line descriptions shown on module cards.
 *
 * Modules already declare longer {@link keystrokesmod.module.setting.impl.DescriptionSetting}
 * rows for in-module notes; those are dynamic and often truncated, so the GUI
 * uses this fixed catalogue to keep every card informative and tidy.
 */
public final class ModuleDescriptions {
    private static final Map<String, String> DESCRIPTIONS = new HashMap<String, String>();

    static {
        // Client
        put("Chat Commands", "Runs client commands from chat with a prefix.");
        put("Command line", "Opens an in-game command console.");
        put("Command Line", "Opens an in-game command console.");
        put("Gui", "Opens this click GUI and customises its look.");
        put("Click GUI", "Opens this click GUI and customises its look.");
        put("Relationships", "Manages friends and enemies for targeting and ESP.");
        put("Settings", "Client-wide appearance and behaviour options.");

        // Combat
        put("Aim Assist", "Smooth aim with a 0-100% strength and smoothing.");
        put("AntiKnockback", "Reduces or removes the knockback you receive.");
        put("Auto Block", "Automatically blocks with your sword.");
        put("Auto Clicker", "Clicks for you at a configurable CPS and pauses while you use an item.");
        put("ClickAssist", "Adds extra clicks for a higher CPS.");
        put("Displace", "Moves targets using hit displacement.");
        put("Hit Select", "Filters clicks for better hit registration.");
        put("Hitboxes", "Expands entity hitboxes for easier hits.");
        put("Jump Reset", "Times jumps on hit for reduced knockback.");
        put("Kill Aura", "Attacks nearby entities automatically.");
        put("Knockback Delay", "Delays knockback for combo timing.");
        put("Lag Range", "Attacks through lagged server positions.");
        put("Piercing", "Hits through multiple targets at once.");
        put("Raw Input", "Bypasses operating-system mouse acceleration.");
        put("Reach", "Extends your attack range.");
        put("Chance of above lowest reach", "Chance of above your lowest possible reach; keeps reach at the minimum and rolls higher at a set chance.");
        put("Reduce", "Reduces the knockback you deal.");
        put("RodAimbot", "Aims your fishing rod at targets.");
        put("TPAura", "Teleports around targets while attacking.");
        put("Velocity", "Controls the knockback you receive.");
        put("WTap", "Releases sprint on hit for extra knockback.");

        // Fun
        put("Extra Bobbing", "Adds extra camera bobbing while walking.");
        put("Flame Trail", "Leaves a trail of particles behind you.");
        put("SlyPort", "Teleports behind nearby enemies.");
        put("Spin", "Spins your character continuously.");

        // Minigames
        put("Auto Requeue", "Automatically requeues games.");
        put("Auto Who", "Automatically runs /who in games.");
        put("Bed Wars", "Bed Wars alerts and game utilities.");
        put("Bridge Info", "Shows bridging progress and speed.");
        put("Duels Stats", "Shows duel stats for your opponent.");
        put("Murder Mystery", "Murder Mystery role alerts.");
        put("Sky Wars", "SkyWars game utilities.");
        put("Speed Builders", "Speed Builders build assistant.");
        put("Sumo Fences", "Fences for Hypixel sumo.");
        put("WoolWars", "WoolWars control-point utilities.");

        // Movement
        put("BHop", "Bunny-hops for you while moving.");
        put("Boost", "Boosts your movement speed.");
        put("Dolphin", "Swims upwards automatically.");
        put("Fly", "Allows flying in survival.");
        put("Instant Stop", "Stops your movement instantly.");
        put("InvMove", "Lets you move while inventories are open.");
        put("Keep Sprint", "Keeps sprinting after a hit.");
        put("Long Jump", "Jumps further than normal.");
        put("Movement Fix", "Aligns movement with your rotations.");
        put("NoSlow", "Removes slowdown from items and blocks.");
        put("Null Move", "Removes unwanted movement input.");
        put("Speed", "Increases your movement speed.");
        put("Sprint", "Automatically sprints.");
        put("Stasis", "Freezes your position in place.");
        put("Stop Motion", "Cancels your motion when toggled.");
        put("Teleport", "Teleports a set distance.");
        put("Timer", "Changes your client-side game speed.");
        put("VClip", "Clips vertically through blocks.");

        // Other
        put("Anticheat", "Tries to detect cheaters in your game.");
        put("Chat Bypass", "Bypasses common chat filters.");
        put("Click Pattern Simulator", "Preview-only CPS simulation (never clicks); peak targets scale with variation.");
        put("Delay Tester", "Samples randomized module delays and prints min, max and average to chat.");
        put("Fake Chat", "Sends fake chat messages locally.");
        put("Latency Alerts", "Detects packet loss and lag spikes.");
        put("Name Hider", "Hides your name in chat and tab.");
        put("View Packets", "Logs incoming and outgoing packets.");

        // Player
        put("Anti Fireball", "Deflects incoming fireballs.");
        put("AntiAFK", "Keeps you from being kicked for being AFK.");
        put("Auto Jump", "Jumps automatically for you.");
        put("Auto Swap", "Swaps items automatically.");
        put("Auto Tool", "Picks the best tool for each block.");
        put("Bed Aura", "Automatically breaks nearby beds.");
        put("Blink", "Holds your position and packets.");
        put("Block In", "Places blocks around you.");
        put("Bridge Assist", "Sneak timing plus optional speed bridging.");
        put("Clutch", "Saves you from otherwise fatal falls.");
        put("Delay Remover", "Removes vanilla click and place delays.");
        put("Fake Lag", "Fakes network lag on purpose.");
        put("Fast Mine", "Mines blocks faster.");
        put("Fast Place", "Places blocks faster with delay variance and camera shake.");
        put("Freecam", "Detaches your camera from your body.");
        put("Ghost Hand", "Interacts through blocks.");
        put("Hide Window", "Hides the Minecraft game window.");
        put("InvManager", "Sorts and manages your inventory.");
        put("NoFall", "Prevents fall damage.");
        put("NoRotate", "Prevents server-side rotations.");
        put("Right Clicker", "Automatically right-clicks with blocks and other placeable items.");
        put("SafeWalk", "Prevents you from walking off edges.");
        put("Water Bucket", "Places water to save you from falls.");

        // Render
        put("Anti Debuff", "Hides negative potion effects.");
        put("Anti Shuffle", "Removes inventory obfuscation.");
        put("Arrows", "Draws arrows pointing towards players.");
        put("BedESP", "Highlights nearby beds.");
        put("Block Overlay", "Customises the block selection outline.");
        put("BlockESP", "Highlights selected blocks through walls.");
        put("BreakProgress", "Shows block break progress.");
        put("Chams", "Renders entities through walls.");
        put("ChestESP", "Highlights nearby chests.");
        put("CPS Counter", "Shows your clicks per second.");
        put("Damage Tags", "Shows damage dealt above entities.");
        put("Damage Tint", "Tints entities by their health.");
        put("ExtendCamera", "Extends the third-person camera.");
        put("Fall View", "Shows fall damage on your HUD.");
        put("Free Look", "Freelooks around without moving.");
        put("Fullbright", "Brightens the world locally.");
        put("Hit Particles", "Adds extra particles on hit.");
        put("Hold Look", "Holds your previous rotation.");
        put("HUD", "Displays enabled modules on your screen.");
        put("Indicators", "Shows target and health indicators.");
        put("Item Physics", "Renders dropped items with physics.");
        put("ItemESP", "Highlights dropped items.");
        put("MobESP", "Highlights mobs.");
        put("Nametags", "Renders enhanced player nametags.");
        put("NoCameraClip", "Disables third-person camera clipping.");
        put("NoHurtCam", "Removes the hurt camera shake.");
        put("PlayerESP", "Highlights players.");
        put("Potion HUD", "Shows your active potion effects.");
        put("Radar", "Shows nearby entities on a radar.");
        put("Saturation", "Shows saturation over the hunger bar.");
        put("TargetHUD", "Shows information about your target.");
        put("TNT Timer", "Shows TNT fuse timers.");
        put("Tracers", "Draws lines to nearby entities.");
        put("Trajectories", "Predicts projectile trajectories.");
        put("Xray", "Shows only selected ores and blocks.");
        put("Zoom", "Zooms the camera in while held.");

        // World
        put("Anti Bot", "Filters out bots from targeting.");
        put("Weather", "Changes the client-side weather.");
    }

    private ModuleDescriptions() {
    }

    private static void put(String module, String description) {
        DESCRIPTIONS.put(module, description);
    }

    public static String get(String moduleName) {
        return DESCRIPTIONS.get(moduleName);
    }

    /** Adds a description for modules created at runtime (scripts). */
    public static void register(String moduleName, String description) {
        if (moduleName != null && description != null && !description.isEmpty()
                && !DESCRIPTIONS.containsKey(moduleName)) {
            DESCRIPTIONS.put(moduleName, description);
        }
    }
}
