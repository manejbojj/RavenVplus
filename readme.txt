Realistic Raven 16.1 - Feature Notes
====================================

DISCLAIMER!


SOURCE CODE IS OUTDATED LOL WORKING ON A PATCH XDDDD



I am not responsible for how you choose to use, fork or distribute this client. This is a personal passion project I built for fun, please stick to servers where it is allowed (like rewound.cc) or be honest about using this client. I do not condone ruining players games on public servers, so be respectful with this client. Once you download this client, this client is out of my hands. Peace!
Module
------
Name:      CPS Counter
Category:  Render (the client's visual category)
Location:  raven-bs/src/main/java/keystrokesmod/module/impl/render/CpsCounter.java

What it does
------------
Shows left and/or right clicks per second on the HUD.

The counter is exact rather than tick-estimated: every click is timestamped
with System.nanoTime(), and the value on screen is the number of clicks inside
the trailing 1000 ms.

Autoclicker clicks are detected through client-side communication between the
modules, not by guessing from reflected mouse state. ReflectionUtils.setButton
posts a ClientClickEvent on Forge's in-process event bus after it injects a
press, and CPS Counter subscribes to that event. AutoClicker, KillAura and
AntiFireball all inject their clicks through setButton, so those clicks are
reported automatically and count towards the number on screen. The Right Clicker
module posts the same event for its scheduled simulated clicks. The bus, the
post and the listener all live inside the game process and run on the client
thread; no packet or other network traffic is produced, so a server-side
anticheat gets no new signal from this feature.

The displayed number combines physical presses with the clicks injected by
those modules, so a running autoclicker shows up in the counter even while the
mouse in your hand is still. The "Count client clicks" setting can exclude
them again.

Physical input is read from the normal Forge MouseEvent. BridgeAssist placements
never inject a mouse event and are not counted. ClickAssist presses the mouse
through java.awt.Robot, which arrives as normal OS-level input, so its clicks
are counted as physical rather than client clicks. Hardware or external software
clicks still arrive as real input and are counted. GUI clicks and F3-debug
clicks are excluded. The ring buffers are preallocated, the label is only
rebuilt when a count changes, and no Bounds object is allocated while the HUD is
just being drawn.

Settings
--------
Mode                 Left + Right, Left, or Right.
Count client clicks  Module-injected clicks, including Right Clicker (default on).
Font                 HUD font.
Scale                0.5x to 2.0x.
Edit position        Drag the overlay, with a Reset position button.
Draw background      Black translucent backing.
Text shadow          Shadowed text.

"Count client clicks" replaces the earlier "Include client clicks" option and is
enabled by default, so autoclicker clicks are detected out of the box. Turn it
off to see physical mouse input only.

The position is stored with the normal profile save/load flow.


Auto Clicker - pause while using items
======================================

The Auto Clicker now stops injecting clicks while an item is being used, so
eating a gap (or drinking a potion) with left click held no longer pushes the
CPS up. The old "Not using item" checkbox was replaced by a "Pause while
using" group; existing profiles keep their other Auto Clicker settings, but the
old checkbox value is not migrated.

The pause covers Auto Clicker's own injected clicks only. Modules that click on
their own (KillAura attacks, ClickAssist's Robot presses) are unchanged.

Options (all client-side; the pause itself sends nothing):
  Golden apples      Golden and enchanted golden apples.          default on
  Food               Every other ItemFood (steak, bread, ...).    default on
  Drinkable potions  Potions you drink; splash potions are
                     thrown instantly and never pause.            default on
  Milk bucket        Milk.                                        default on
  Bow                While the bow is being drawn.                default on
  Sword block        The 1.8 sword block animation.               default off
  Other items        Any other item with a use animation, such
                     as modded consumables.                       default on

Sword block is off by default on purpose: block-hitting means holding right
click with a sword, and pausing there would stop the autoclicker for anyone who
uses that style. Turn it on to pause for sword blocking as well.

The check runs on the item actually being used (getItemInUse), not the held
slot, so scrolling the hotbar during a use cannot misclassify it. When a pause
starts, any click the autoclicker was holding for block breaking is released
and its click timer is reset, so no burst of stored clicks fires when the use
ends. Because no clicks are injected during the pause, nothing is posted to the
CPS Counter either, and the server only sees the normal right-click use it
already expects.

Camera shake (Auto Clicker, Fast Place and Right Clicker)
---------------------------------------------------------
All three modules have a "Camera shake" option (default off), a "Camera shake
intensity" slider (0-100%, default 50) and a "Camera shake chance" slider
(0-100%, default 100). Both sliders appear while the option is on. Every click
whose chance roll succeeds calls CameraShake.jitter(intensity, chance), which
picks a random camera yaw offset of up to 1.0 degrees and a pitch offset of up
to 0.8 degrees at 100%, scales both by the intensity and fades out over 90 ms.
The default 50% gives the original 0.5/0.4 degree shake; 100% doubles it, 0%
disables the jitter, and the chance slider controls how often a click shakes at
all (100% = every click). The offsets are added in EntityRenderer.orientCamera
and ActiveRenderInfo.updateRenderInfo, i.e. only while the frame is drawn. The
player's rotation, aim and movement packets are untouched (interaction still
uses the real rotation), so the shake is visual only and the server cannot see
it. It works in first and third person; the first-person hand uses its own
transform and stays steady. No new shake starts while a block is being broken,
and any shake in progress is cleared as soon as breaking starts.

Right Clicker (separate module)
-------------------------------
Right Clicker is its own Player module (it is no longer a Fast Place option).
Profiles saved before the split keep their settings: on load, the old Fast
Place right-clicker values are copied into this module. It simulates right
clicks at the "Right click CPS" slider (1-20, default 10)
with blocks and other placeable items. By default the module clicks by itself
while a placeable item is held; turn on "Require right click" to only click
while the right-click key is held. "Activation time" delays the first click.

With Require right click on, a due tick sets the vanilla delay timer to 0 so
Minecraft's normal rightClickMouse path runs later that tick with the current
hit result, and every other tick keeps the timer at 4 so vanilla cannot add its
own held clicks. With it off, the click is invoked directly after the game has
refreshed its crosshair target for the tick. Either way
placement, chest/lever use and UseItem events behave like real presses, and each
scheduled click is reported to the CPS Counter through ClientClickEvent
(client-only). The initial physical press still fires once; the scheduled ticks
own the sustained rate.

The right clicker only runs with a placeable item in hand:
  blocks (ItemBlock), beds, seeds, reeds/sugar cane, doors, boats, minecarts,
  armor stands, signs, skulls, redstone dust, paintings and item frames.
Swords (blocking), bows, food, potions, milk and buckets are ignored, so those
keep vanilla behaviour. The pitch check, held-item blacklist and hovered-block
blacklist still apply; if one of them (or Activation time, or mining) rejects a
click, the timer is left alone so normal vanilla right-clicking keeps working.

Fast Place - delay variance
---------------------------
Fast Place still shortens vanilla's place delay at "Tick delay" (0-3 ticks) and
keeps its activation time, block-only filter, pitch check and item/block
blacklists. "Delay variance" (0-3 ticks, default 0) randomly varies that tick
delay on each tick, so the placement rhythm is not fixed; 0 keeps the old fixed
delay. Fast Place also keeps its own Camera shake, which now has the intensity
and chance sliders described above. While Right Clicker is enabled it owns the
right-click rate, so Fast Place leaves the delay timer alone; Fast Place's
camera shake still applies to your own right clicks.

Credits
-------
CPS Counter: original implementation written for this project. No third-party
source code was copied, so there are no external credits for this module.

Auto Clicker item pause: original implementation written for this project. No
third-party source code was copied for it.

Camera shake, the Right Clicker module and Fast Place delay variance: original
implementation written for this project. No third-party source code was copied.

If code is later copied from another client or open-source project, add the
original author, repository/link and licence in this section before shipping.







































































ello boyyy

























so you see its basiclly gonna be a tradition where the readme is long and just a shitpost okay?




























































i shat myself

















































i skidded raven and now my life is in danger because the original dev trademarked eveyrthing to do with a raven now im homeless





















































































i forked fortnite and now epic games is not so epic













































































if a turtle was a plant, would you go see a metallica consert?



















































































shit shit shit shit yeah


























































absurdly long shitpost






















































































































hello guys welcome to another minecraf les plaey, scroll down for a suprise!































































































































peekaboo

























































did i scare you?










































































anyway guys look at this :https://youtube.com/Hjsl91KFosflPQR-R
























































































































































































































































ngl bro i just made up a url if it is actually a video woah, not checking (actually i will for safety purposes)















































































































do you guys know how to eat apple juice?
