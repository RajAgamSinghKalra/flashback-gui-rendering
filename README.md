# THIS PROJECT IS VIBECODED

This is an **experimental, AI-assisted, unofficial modification** of [Flashback by Moulberry](https://github.com/Moulberry/Flashback). It needs substantially more testing. Despite the project name, **not every GUI or mod is guaranteed to render correctly**.

# Flashback with All GUI Rendering

**Minecraft 26.3 · Fabric · experimental build 0.43.6+gui.16**

Record gameplay, replay it, and export video with recorded interfaces such as inventories and containers. You can change shaders and resource packs before exporting. This build adds features to Flashback; it is not an official Flashback release and is not endorsed by its creator.

[Download the Minecraft 26.3 prerelease](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/releases/tag/v0.43.6-gui.16-mc26.3)

The latest build adds compatibility for camera and interface mods, maps and distant players, and environmental effects. New recordings can capture local particle spawns, waterfall spray, cascade foam, and water splashes. Physics Mod Pro regenerates boat wakes from replayed movement.

## Important distribution notice

Flashback is copyright Moulberry. Its [license](LICENSE.md) says **“Do not redistribute.”** This unofficial fork retains that license; anyone wishing to redistribute it should verify the rights holder's permissions. Localization files have a separate CC BY 4.0 license, as described in the license. The original README is preserved in [UPSTREAM-README.md](UPSTREAM-README.md).

## Installation

1. Use Minecraft **26.3** on Fabric with a compatible Fabric API and Java runtime. This release was tested with Fabric Loader **0.20.1**, Fabric API **0.163.0+26.3**, and **Java 25**.
2. Back up your profile and replays. Close Minecraft.
3. Download the JAR from [Releases](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/releases) and put it in the profile's `mods` folder. Remove or disable any other Flashback JAR first: both use the same `flashback` mod ID and cannot be loaded together.
4. Launch the game and enable **Record UI Overlay** in Flashback's recording settings if it is not already enabled. New recordings must contain overlay data for interfaces to appear later.

The release file is an **unofficial build**, not a download from the upstream creator. It does not include resource packs, shader packs or other mods.

## What this build adds

- **Recorded interfaces:** captures GUI layers and cursor states during recording, saves them in the replay, and composites them during preview and export. Inventory, container and pause screens were exercised in local tests. The overlay stores captured pixels, so it is not a fully re-rendered high-resolution interface; dropped or sparse samples can still cause visual differences.
- **Resource packs:** records the selected pack IDs and their order and warns if playback uses a different selection. **File → Select Resource Packs** in the replay editor lets you reload another selection before export. New recordings also store the starting animation phase of the item and block texture atlases. Packs are not embedded or hashed, and changes made during the original recording are not tracked completely.
- **Camera and motion:** records camera and supported camera-mod state, with interpolation for playback. The recorder keeps a camera sample while a paused GUI advances replay time. Export waits briefly for late camera packets and reports missing-sample diagnostics; missing data in older recordings cannot be reconstructed.
- **Export reliability:** improves progress labels, UI capture ordering and memory management. No GUI export skips the GUI draw without skipping Minecraft's per-frame resource cleanup. Export-owned readback resources are closed and counted in the log.
- **Entity animation:** EMF's frame-time value is held near zero during synthetic export warm-up frames to avoid advancing certain stateful animations repeatedly. This is a targeted adjustment, not a general solution for all animation or seeking problems.
- **Shader safety:** an Iris compatibility path uses conservative CPU compositing for recorded UI and restricts some rendering and camera overrides while shaders are active. This trades some features and export speed for stability; see limitations below.

## Compatibility work

The table describes what each integration does and what was tested. Install the corresponding mods and packs separately.

| Mod or pack | What is implemented or exercised | Status |
| --- | --- | --- |
| Iris, Sodium, iterationRP | Shader-aware conservative rendering and UI compositing; shader-on 1080p/60 FPS exports completed in the isolated profile. | More shader, driver and long-session testing needed. Some camera/visual overrides are deliberately suppressed with Iris active. |
| Do a Barrel Roll | Replays the final camera quaternion and applies recorded roll to the avatar, including when a camera keyframe controls the view. | Elytra flight over a local multiplayer connection, repeated backward seeks, and export were verified. |
| Shoulder Surfing Reloaded | Replays the resolved shoulder camera, view bobbing, crosshair offset, visibility, obstruction indicators, and camera-player opacity. | Dynamic crosshair and player fade verified through seeks and export. |
| Ok Zoomer | Records world and hand FOV, view bobbing, vignette, spyglass mask, HUD scaling, and crosshair fade. | Vignette and spyglass recordings verified through seeks and export. |
| ImmersiveUI, Just Enough Items, Immersive Interfaces | Captures rendered inventory, container, recipe, item, tooltip, and interface-pack visuals in the existing UI track. | The selected interface pack and rendered UI are captured in new recordings. |
| Spatial GUI | Captures the projected screen and its animation at the recorded camera angle. | Projected inventory, chest and JEI panels verified through seeks and export. The projected UI is stored as screen pixels, so a new editor camera does not reposition the panels in 3D. |
| Jade, AppleSkin, Chat Animation, Chat Heads | Captures the gameplay HUD, including block tooltips, food indicators, and rendered chat. Also captures the completed cached HUD when Gnetum is installed. | Recorded HUD visibility and cleanup verified through seeks and export. |
| Diorama | Captures the minimap and map screen in the HUD and UI tracks. Opening Diorama in the editor builds tiles in a separate cache for that replay. | Fullscreen map capture verified in 1080p/60 FPS exports with shaders off and with iterationRP. |
| 3D Maps | Stores the received map geometry and framed-map settings at replay checkpoints. Export builds the recorded mesh before drawing it. | Mesh, flat mode and cut height verified after forward and backward seeks, with exports both with and without iterationRP. |
| Living Horizon 0.16.0 | Records server-shared distant player reports, player profiles and appearance. Seeks restore that state and paused previews use replay time for report expiry. The recorded camera uses Minecraft's direction vectors for distant-player visibility. | The same player and equipment were verified after forward and backward seeks and in 1080p/60 FPS exports, both with shaders off and with iterationRP. Tested over a local multiplayer connection. |
| AsyncParticles, Particle Core | Flashback's export and seek ticks run the optional AsyncParticles lifecycle and wait for particle simulation before drawing. Paused previews hold the current particle ages. Particle Core continues to run through its own hooks in the native engine. | Tested with both mods installed and with Particle Core running on its own, using the profile's particle settings. |
| Particle Interactions, Particular Reforged, and other registered particles | Records local block-crack events and registered particle spawns, including client-only spawns. Replays waterfall spray, cascades, and splashes through their original factories. Preserves size and motion adjustments Particular applies to cascade foam after creation. | Tested spray, 3D splashes, and foam with shaders off and with Iris/iterationRP. The cascade foam matched its recorded size. Random variation inside a factory can still differ. |
| Animated block textures | New recordings store the starting phase of the block texture atlas. Flowing water, lava, and animated block textures follow the replay timeline during seeking and export. | Older recordings use the usual texture animation clock. The active resource packs and shader supply the textures and any separately simulated water. |
| Physics Mod Pro 189b | Physics Mod uses Flashback's replay clock and recorded boat movement to regenerate its own wake. Its registered ocean splash particles use the replay particle track. | Wake generation and ocean splash particles were verified with shaders off and with Iris/iterationRP. The physics simulation can generate a different wave shape. |
| Particle Rain, Falling Leaves | Stores the Particle Rain wet-weather timer, the Falling Leaves wind vector, and native local leaf emissions with their block state and position. Seeking discards stale particle, rain-height and wind caches before recently recorded events are applied. | Use the original particle-mod configurations for matching effects. |
| CoolRain | Records local weather sounds with their sound-event ID, position, volume, pitch and random seed. Export uses those events with the original sound assets. | Enable **Record Audio** for the soundtrack. |
| AmbientEnvironment | Playback uses the installed mod's position-dependent grass and water color resolvers. | Runtime uses the active biome data and packs. |
| Weather Glass 0.6.0 | Stores window frost coverage, condensation and wipe masks, cleared dust surfaces, and arm sway independently of the video. | Keep the original Weather Glass settings for matching materials and texture sizes. |
| Ji AFK Cinematic | Records camera paths, cuts, HUD and hand visibility, letterbox, passive-chat visibility, focus parameters when available, and the resolved soundtrack and its timing. | Shots and stereo soundtrack verified through export, including a shot reframed with editor keyframes and a rewind before the soundtrack. Ji's installed Fabric 26.3 release ships with live optical focus compiled off. A controlled replay sample exercised native focus preview and export with iterationRP. |
| First-person Model, Real Camera | Optional detection and camera compatibility adapters. | Not validated end to end in the recent tests. |
| Entity Model Features (EMF), Entity Texture Features (ETF), EMF Compat Core | EMF warm-up timing adjustment; entity models and textures use the active client resource system. | Tested together in a limited isolated scene; animation, seeking, variants and armor need broader tests. |
| 3D Skin Layers, Capes, WaveyCapes, Elytra Physics | Replay retries failed 3D skin mesh lookups; local file skin overrides preserve cape and elytra textures; WaveyCapes wind uses replay time and an initial phase in new recordings; backward seeks reset stale Elytra Physics cloak inertia. | Experimental; appearance, physics, seeking, shader exports and multiplayer need further testing. Existing recordings have no recorded wind phase. Cape and elytra simulation state and third-party cape textures are not recorded, so exact 1:1 playback is not guaranteed. |
| Punchy 3.2 | Submits first-person hands for the recorded avatar, including the Iris hand pass. New replays sample the arm and held-item rig transforms. | First-person rendering and held-item motion exercised in isolated exports. |
| Punchy Moves 1.0.8, Touch’n Motion 1.0.5, Fluid & Foolish 1.0.1 | Records the visible player model and body rotation, resets transient animation state on seeks, and adapts the cape API used to combine the two mods. Fluid & Foolish supplies animations through Punchy Moves. | Loaded together in the movement, eating and seek tests. |
| Smooth Swapping | Records the inventory and container animation through the existing GUI overlay. Keep UI overlay capture enabled and include GUI in the export to see it. | Chest GUI and slot swaps verified in export. |
| Animated Items, Fresh Food, Theone’s Eating Animation Pack | The item atlas uses replay time, and eating models select frames from recorded item-use timing. The higher priority food pack supplies an item when both define its model. | Separate food-pack exports and an export starting mid-bite were exercised. |
| Fresh Animations, FA+Details, Detailed Animations, Traben's 3D Armor | Loaded in the entity-compatibility test profile using EMF/ETF. | Not guaranteed 1:1; test each pack, animation and armor combination. |
| Continuity, OptiGUI | Replay resource-pack selection/reload and recorded UI overlay can work alongside them. | GUI textures are captured pixels; connected textures and OptiGUI interactions need further tests. |
| Connected World, 1.15 PwS, Crops 3D, Door Tweaks, Better Lanterns, AL's 3D Potions, Os' Colorful Grasses, Undopia 3D Lily Pad, RAY's 3D Rails, Fresh Flower Pots, Even Better Enchants | Loaded as part of the resource-pack test setup through Minecraft's resource system. | Coverage is incomplete; pack order, versions and content matter. |

The upstream code also includes integrations for mods such as Simple Voice Chat, Bobby and Distant Horizons. Their presence in the code is **not evidence that they were tested in this 26.3 build**. Other mods and packs are not automatically supported just because they are installed.

Group 4 pose and item-use samples require a new recording. The active mods still supply the geometry and textures for those poses. Older recordings and gaps in the sampled poses use the replay's existing entity and item state. A new recording can sample the third-person body while it is being rendered and Punchy hands while they are being rendered.

Group 5 records the final rendered camera pose and camera presentation. Make a new recording to capture the additional state. Existing replays retain their available camera data. Use this build to open recordings made with the updated camera tracks. Keep the original music resource available when exporting a cinematic soundtrack. Flashback stores its resource ID and timing in the replay.

For Group 6, enable **Record UI Overlay** and **Record Gameplay HUD** before recording. Gameplay HUD capture is enabled by default and can increase recording size. The captured UI uses the resource pack and mod settings from the recording. Select **No GUI** in export to omit the recorded overlay.

For Group 7, make a new recording to capture map geometry and distant-player reports that already arrived before recording started. Keep the corresponding mods installed during playback. Diorama's recorded HUD and fullscreen map use the same capture settings as Group 6. The original server must provide Living Horizon's distant-player reports.

Make a new recording for local particle spawns, glass changes, crack effects, Falling Leaves emissions and wind, CoolRain sounds, and the block texture animation phase. Keep the relevant mods installed when exporting. You can switch shaders after recording and export the replay with the new shader. Effects generated entirely by a shader or mod renderer depend on that shader or mod's simulation.

## How to use

1. Record a **new** replay while opening the interfaces you want to show.
2. Open the replay. Choose shaders in Iris and resource packs under **File → Select Resource Packs**, applying the reload before export.
3. Select **File → Export Video**. Use **Perspective**, set the resolution and frame rate you want, and leave **No GUI unchecked** to include the recorded interfaces. Check it to omit the GUI.
4. Review the resulting video, particularly interface transitions, camera movement and modded animations. Export happens offline: a 60 FPS file does not imply the game rendered at 60 FPS during recording.

## Tested and known limitations

- In an isolated Fabric 26.3 profile, a new test replay had zero dropped UI encode jobs and no camera-sample gaps over two ticks. A recorded pause menu appeared and disappeared in the exported video.
- The water-effects recording exported at 1920 × 1080, 60 FPS with shaders off and with Iris/iterationRP. Both videos decoded successfully. Repeated seeks returned the same water texture frame at the same replay tick.
- Earlier short Iris export tests measured roughly 1.7–1.8 GiB of dedicated GPU memory. Some camera samples were unavailable near the start of those tests. Long exports and exact camera reconstruction with Iris need more verification.
- Distant terrain flicker remains unresolved. The progress display showed Rendering during sampled checks, but it was not continuously recorded to rule out every brief flicker.
- Individual effects across every environmental mod, long multiplayer recordings, other shader packs and driver combinations still need verification. Back up valuable replays.

## Reporting problems

If you encounter a problem, please report it on the fork's issue tracker. Include your Minecraft, Fabric and mod versions, how to reproduce the issue, and the shader you used. A short replay or relevant log can help. Please check it for private information before sharing. Thank you for helping test the build. [Report an issue](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/issues)

## Credits and license

Original Flashback: Moulberry and upstream contributors. This experimental build contains AI-assisted changes on top of their work. See [LICENSE.md](LICENSE.md) for the original license and localization credits. Any third-party components retain their own licenses.
