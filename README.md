# THIS PROJECT IS VIBECODED

This is an **experimental, AI-assisted, unofficial modification** of [Flashback by Moulberry](https://github.com/Moulberry/Flashback). It needs substantially more testing. Despite the project name, **not every GUI or mod is guaranteed to render correctly**.

# Flashback with All GUI Rendering

**Minecraft 26.3 · Fabric · experimental build 0.43.6+gui.36**

Record gameplay, replay it, and export video with recorded interfaces such as inventories and containers. You can change shaders and resource packs before exporting. This build adds features to Flashback; it is not an official Flashback release and is not endorsed by its creator.

[Read the 0.43.6+gui.36 prerelease notes for Minecraft 26.3](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/releases/tag/v0.43.6-gui.36-mc26.3)

The 0.43.6+gui.36 build adds replay support for Playful Cats, Villager News, Voxy SeedGen and Sprez’s Realistic Terrain Generator. It also fixes an audio queue race when starting a video export. Earlier camera, interface, terrain and AuthBack compatibility is included.

## Important distribution notice

Flashback is copyright Moulberry. Its [license](LICENSE.md) says **“Do not redistribute.”** This unofficial fork retains that license; anyone wishing to redistribute it should verify the rights holder's permissions. Localization files have a separate CC BY 4.0 license, as described in the license. The original README is preserved in [UPSTREAM-README.md](UPSTREAM-README.md).

## Installation

1. Use Minecraft **26.3** on Fabric with a compatible Fabric API and Java runtime. This release was tested with Fabric Loader **0.20.1**, Fabric API **0.169.0+26.3**, and **Java 25**.
2. Back up your profile and replays. Close Minecraft.
3. Check out `v0.43.6-gui.36-mc26.3`. Run `gradlew.bat build` on Windows or `./gradlew build` on Linux or macOS with JDK 25. Copy the built `merged-0.43.6+gui.36.jar` from `build/libs` to the profile's `mods` folder. Remove or disable any other Flashback JAR first because both use the same `flashback` mod ID.
4. Launch the game and enable **Record UI Overlay** in Flashback's recording settings if it is not already enabled. New recordings must contain overlay data for interfaces to appear later.

The prerelease documents the source revision and the tested configuration. The local build is unofficial. Install the add-ons and packs separately.

## What this build adds

- **Recorded interfaces:** captures GUI layers and cursor states during recording, saves them in the replay, and composites them during preview and export. Inventory, container and pause screens were exercised in local tests. The overlay stores captured pixels, so it is not a fully re-rendered high-resolution interface; dropped or sparse samples can still cause visual differences.
- **Resource packs:** records the selected pack IDs and their order and warns if playback uses a different selection. **File → Select Resource Packs** in the replay editor lets you reload another selection before export. New recordings also store the starting animation phase of the item and block texture atlases. Packs are not embedded or hashed, and changes made during the original recording are not tracked completely.

## Resource pack compatibility

- **Packed Packs 2.5.0 and Resource Pack Options 26.3.0.** Open the pack screen from the replay editor’s **File** menu and use its regular controls to select a saved profile or change pack options. Flashback applies the resulting selection through Minecraft’s Options screen callback. This lets pack option changes reload even when the selected pack IDs are identical. Pending exports wait for the loading overlay and any queued resource reload to finish.
- **Pages of Atlas 0.4.1-26.3.** Flashback skips this version’s blanket Iris sampler reservation for programs that have no active atlas-page samplers. The mod still manages its reserved units for programs that sample overflow pages. Verified a three-page item atlas and ordinary terrain with Sodium 0.9.3-beta.1, Iris 1.11.7 and Voxy 0.2.20-beta. The shader fixture ran iterationRP. This fixture used a smaller item-atlas size to exercise paging and did not force terrain or PBR maps onto multiple pages.
- **Blooming Blocks, Nature X 26.0.1, Weskerson’s Nature and Musgo.** The local test included connected glass, a lit furnace, terrain and an item on an overflow page. Musgo’s tested local copy repaired three malformed wall definitions and the outdated mangrove-root axis variants. Original pack files remain user-supplied.
- **Polytone 26.3-6.9.0 and Recrafted Early Access 0.2.1.** The original Recrafted build targets 26.2. Its core shaders and legacy Polytone expressions fail on the 26.3 stack. A local asset-only conversion loaded on 26.3 and switched the torch model when the block textures option was changed. Recrafted’s built-in shaders, post-processing and older procedural modifiers require a separate port. No Recrafted files are bundled.

Recorded overlays continue to use the captured UI pixels. Changing the resource pack before export changes the live-rendered world and items. It preserves the appearance already captured in those UI images.
- **Camera and motion:** records camera and supported camera-mod state, with interpolation for playback. The recorder keeps a camera sample while a paused GUI advances replay time. Export waits briefly for late camera packets and reports missing-sample diagnostics; missing data in older recordings cannot be reconstructed.
- **Export reliability:** improves progress labels, UI capture ordering and memory management. No GUI export skips the GUI draw without skipping Minecraft's per-frame resource cleanup. Export-owned readback resources are closed and counted in the log.
- **Entity animation:** EMF's frame-time value is held near zero during synthetic export warm-up frames to avoid advancing certain stateful animations repeatedly. This is a targeted adjustment, not a general solution for all animation or seeking problems.
- **Shader safety:** an Iris compatibility path uses conservative CPU compositing for recorded UI and restricts some rendering and camera overrides while shaders are active. This trades some features and export speed for stability; see limitations below.

## Group 15 HUD and inventory

Enable **Record UI Overlay** and **Record Gameplay HUD** before recording. Flashback captures the rendered interface with the active GUI scale, layout, resource packs and animations. Use **No GUI** to omit it from an export. The replay shows captured results without sending inventory, search or tab-selection actions.

| Tested add-on | Recorded UI |
| --- | --- |
| Immersive Hotbar 1.4.0.alpha.1-26.3, Raised 6.0.3, Shadow Drop 3.0.4+26.3 | Hotbar selection, offsets and item shadows use the captured HUD and inventory pixels. |
| Inventory Tabs Next 1.0.1 | Captures the tab strip and the change from one container to another. |
| Keybind Atlas 3.0.0 | Captures the keyboard search view and the controller page transition. |
| Mouse Tweaks 2.31 | Captures the visible item distribution from a right-button drag in a flat chest. |
| Sorted 0.2.0+26.3 | Captures the rearranged inventory and filtered container search results. |

Tested the seven add-ons alongside earlier HUD mods at GUI scales 2 and 3, including backward seeks and 1080p60 exports with the recorded GUI on and off. The shader-free run used flat chest panels for the drag test. Mouse Tweaks input through a projected panel still needs verification. Export frame rate controls video output, while UI motion depends on the samples captured during gameplay.

The gui.27 retest kept Physics Mod Pro v189e, Iris 1.11.7, Spatial GUI 1.11.1 and custom iterationRP enabled. Ten chest opens completed while recording. Existing recordings benefit from the avatar visibility correction on replay and export. The Iris fix targets the linked program that owns the phase uniform when the driver supports direct program-uniform updates.

## Group 16 camera and first-person body

| Tested add-on | Recorded state |
| --- | --- |
| Camera Unbound 0.5.0-beta.32 for 26.3, bundled Crosshair Studio 0.1.0-beta.10 | Reuses the final position, orientation, FOV, and perspective. Captures hand visibility and shoulder avatar opacity. The recorded HUD preserves the reticle and cinematic overlays. |
| FirstPerson 2.7.3 | Records whether the camera owner submitted a first-person body, the body offset, and arm and hand visibility. FirstPerson supplies the original model and held-item rendering. |
| Shoulder Surfing Reloaded 5.3.1 | Route the overlapping crosshair hooks through a shared draw path. An active Shoulder Surfing view takes precedence during live capture. Recorded camera and editor camera modes use their own poses. |

Enable **Record UI Overlay** and **Record Gameplay HUD** for custom reticles and HUD effects. Make a new recording for the added avatar and camera presentation data. Older recordings still replay with their saved camera tracks. Loading both camera mods requires that their supported versions be installed separately. The integration exercises a shoulder swap, zoom, bow aim, riding, a wall near the camera, and a dimension transition. Other Camera Unbound presets, boss scenes, and multiplayer need additional coverage.

Verified on Minecraft 26.3 with Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, Java 25, Iris 1.11.7 and Sodium 0.9.2. Regression runs used Do a Barrel Roll 3.8.5+26.3, Shoulder Surfing Reloaded 5.3.1, Ok Zoomer 19.0.0-beta.3 and Ji AFK Cinematic 2.4.0. The camera suite included paused and backward seeks, the editor free camera and keyframes, and 1080p60 video exports with shaders off and with the local iterationRP edit.

## Group 17 animation, combat and expressions

| Add-on | Replay state |
| --- | --- |
| Better Combat 3.2.2 | Restores recorded attack clips, hand selection, combo timing, interruptions, and the camera owner's first-person animation transition. With Punchy, playback uses the recorded renderer and held-item pose. |
| Better Animations Collection 26.3.0 | Restores ambient sound animation timing, slime walk and squish input, and squid motion. The mod evaluates the rest of its model animation from replayed entity state. |
| Cat Fighting 1.2.2 | Stores each cat's arch, fight and squash pose amounts together with their animation clock. |
| Reactions 0.9.3 | Stores eyelid and gaze choices, eyebrow and emissive eye states, and action and advancement reaction state. Keep your Reactions skin and face configuration available during playback. |
| Fox Refreshed FA V1 and Fresh Animations 1.11.2 | Restores the captured fox model-part pose for the same fox model. Put Fox Refreshed above Fresh Animations and accept Minecraft's older-pack prompt if it appears. |

Make a new recording to collect these animation tracks. Use Player Animation Library 1.2.7 and Cloth Config 26.3.161 for the tested Better Combat stack. Better Animations Collection was paired with Puzzles Lib 26.3.19 and Forge Config API Port 26.3.1. All add-ons and packs are installed separately.

The five integrations were tested individually and together. A combined recording passed repeated paused and backward seeks, including combat interruption, and exported at 1080p60 with shaders off and with iterationRP on Iris 1.11.7. Frame review confirmed the held sword follows the recorded first-person swing with Punchy in both exports.

Coverage uses local singleplayer with the tested versions and configurations. Other combat animation packs, multiplayer timing, and custom remote-player face settings need further testing.

## Group 18 wind and foliage

| Add-on | Recorded state |
| --- | --- |
| Living Wind 1.4.2 | Resolved gust, direction, strength, turbulence and local exposure inputs. The native wind API and renderers read the restored state. |
| KJ Foliage 2.0.0 | Native wind phase and direction, grass wetness, and the texture used for trampled grass and recovery. |
| MC2 – Interactive Foliage 2.2.1 with Sway 2.4.5 | Native contact forces in world coordinates and the light baked into nearby foliage meshes. A rebuilt mesh receives the saved light when its geometry and texture coordinates match. |
| Rustling Leaves 2.9.0 | Up to 512 moving leaves per sample and a 3 × 3 chunk neighborhood of settled litter around the recorded camera. Farther litter still uses the native renderer and simulation. |
| Windy 1.1.1+26.1 | Recorded native particle spawns with reproducible factory randomness. This bundled build uses standalone wind behavior. Living Wind's coupled motion is a feature of [Windy: Configurable 1.2.1+](https://www.curseforge.com/minecraft/mc-mods/windy-configurable/files/9835171). |

Make a new recording for Group 18 state. Use one grass replacement renderer per profile. The KJ and MC2 stacks use different rendering paths, and simultaneous replacement of the same grass models is outside the verified combinations. Keep the same foliage settings and assets for matching results. Local singleplayer tests included paused and backward seeks and paired 1080p60 exports with shaders off and with iterationRP on Iris 1.11.7, Sodium 0.9.2 and Voxy 0.2.20-beta. The separate Windy: Configurable 1.2.1.1 build also passed the live and replayed Living Wind API check.

## Group 19 ambient particles and sound

| Add-on | Replay handling |
| --- | --- |
| Dynamic Surroundings 5.3.0 | Records resolved mist, foam and other supported particle layers plus biome, weather and positional sounds. The mod selects the appropriate soft-particle pipeline for the active renderer. Tested with Architectury 22.0.6. |
| ImmersiveVFX 2.4.0 | Records the resolved Bedrock particle quads and submits them through the mod’s material and texture renderer. |
| Particle Rain 4.0.4 | Records rendered rain and impact particles and keeps the original weather simulation available for older recordings. |
| Ripple 1.2.5 | Captures the positions after Ripple’s displacement, including supported splashes, drips, bubbles and fireflies. |
| Subtle Effects 1.15.3 | Captures supported particle layers, including waterfall effects, and routes recognized sounds through the recorded soundscape. Tested with Fzzy Config 0.7.7+fix3. |
| World Alive 1.3.0 | Captures wildlife particles, including their resolved geometry and textures, and records recognized calls and moving sounds. Tested with the shipped 1.3.0 Fabric JAR. |

Make a new recording with the add-ons you want to replay installed. Particle frames cover the recorded camera’s extracted scene. Changing shaders uses the active render pipelines and installed assets. Missing or oversized particle frames use native playback. Mod-specific sky and weather passes remain under the installed mod’s control. Continuous sounds restore their position, gain and pitch after a seek and can restart their audio file from the beginning.

Isolated singleplayer fixtures for all six add-ons completed 1080p60 exports with shaders off and with iterationRP on Iris 1.11.7 and Sodium 0.9.2. The tests covered backward seeks, a mid-event export, a shader switch on the same Particle Rain replay and Dynamic Surroundings audio volume. Weather replacement mods were tested in separate profiles.

## Group 20 sky, lanterns and glass weather

| Add-on | Replay handling |
| --- | --- |
| Living Horizons 1.14.3 | Restores the atmosphere mod’s climate, biome fog, ground fog and night-sky state. The existing Living Horizon 0.16.0 integration handles distant players. |
| Smooth Skies 2.12.2 | Applies the recorded sky options and fog cap during rendering and restores the viewer’s options afterward. |
| Traveler’s Lantern 0.4.22 | Restores the visible and worn items, flame state, swing, moving light position and sampled brightness and radius. Client-only and server-managed belts use the same replay data. |
| Waylight 1.1.0 with LambDynamicLights 4.13.0 | Restores the lantern on the recorded avatar and supplies its pose, light level and position to the native renderer and LambDynamicLights. |
| Weather Glass 0.6.2 | Restores rain and snow films using the mod’s active block atlas. The earlier condensation, dust, and wipe paths still carry their own recorded state. |

Verified in isolated Minecraft 26.3 Fabric fixtures with backward seeks, shader switches and 1080p60 exports with shaders off and with iterationRP Alpha 0.8.31 Huj and Aurora on Iris 1.11.7. Traveler’s Lantern passed with an integrated modded server and as a client-only mod on a local vanilla dedicated server. Waylight was verified separately on LambDynamicLights. The earlier distant-player, lighting, glass and particle replay fixtures also passed.

New recordings are required for the added state. Each mod controls its own shader integration. Atmosphere or lantern effects that a mod yields to Iris will follow the installed shader pack during playback. Glass precipitation capture covers films around the recorded player and falls back to native updates when a frame exceeds the replay limit.

Replay markers, the paused camera-path preview, and export text now prepare their GPU buffers before opening a render pass.

## Group 21 terrain and block changes

| Add-on | Replay handling |
| --- | --- |
| Geophilic 3.7 | Replays the chunk blocks, heightmaps and biomes sent by the recording's server. |
| Offgrid 1.0.7 | Stores multipart offsets, component blocks and overlay block-entity data in checkpoints. Restores later placement and removal, including when replay chunks are sent again. |
| RoadWeaver 2.3.4 | Restores roads from recorded terrain. The replay server skips RoadWeaver's road planning and startup cabin hooks. |
| Timber Tales 1.1.3 | Replays synchronized block and entity changes and samples falling display transforms for seeks and export. |
| The Roads More Travelled 0.6 | Replays server-recorded erosion stages. The replay server skips native terrain erosion initialization and chunk refresh. |
| Profet’s Veinminer 2.3.13 | Replays individual blocks, world effects and animated mining displays on the recorded timeline. |

The test stack used Minecraft 26.3 with Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, Voxy 0.2.20-beta, Sodium 0.9.2 and Iris 1.11.7. New recordings include the added Offgrid checkpoint and display data.

Verified on a disposable loopback server with backward seeks, save and reopen, and 1080p60 exports with shaders off and with iterationRP Alpha 0.8.31 Huj and Aurora. The older Group 3 replay and the Group 20 Smooth Skies fixture also passed seek and export checks.

Replay terrain comes from chunks the recording client received. Voxy still requires compatible cached data or ingested chunks for distant rendering. Its existing LOD cache does not contain a separate terrain snapshot for every tick. Debug erosion counters and other shader packs are outside this verification.

## Group 22 session lifecycle

Tested with AuthBack 1.9.2 on both sides of a local online-mode server, Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, and Java 25. A signed-in Modrinth client recorded, disconnected, reconnected, and kept recording through an in-session configuration change. Both a dropped connection and clean client shutdown finalized their recordings. A refused reconnect left the recorder idle. The restarted client reopened the interrupted recording, sought backward and forward, and exported at 1080p60 with audio.

During the configuration test, the previous build stored AuthBack's server challenge in the replay. Flashback now excludes AuthBack's session-only payloads when recording and ignores them during playback. Minecraft and AuthBack still handle the live session. The affected older recording still opened and sought correctly. Existing archives are left as recorded. The test did not exercise cached login during a Mojang session-service outage.

The new fixture archives had no AuthBack authentication packets or detected credential strings. Replay metadata did not contain the authenticated player's account name or UUID. Gameplay packets can still identify recorded players, and ordinary local Minecraft server logs can contain player names and UUIDs.

## Playful Cats, Villager News, Voxy SeedGen and Sprez terrain

| Mod tested | Replay support |
| --- | --- |
| Playful Cats 1.1.2+26.3-compat-test | Records cat and kitten animation triggers and pose samples, and restores them using replay time after seeking. |
| Villager News 1.3.5+local.26.3 | Restores dialogue gestures and subtitles. Positional dialogue audio resumes at the recorded point when playback or export starts mid-line. |
| Voxy SeedGen 0.3.1 | Suspends seed generation in replays and keeps seed-sharing packets out of new recordings. Voxy can still use recorded chunks and matching saved LODs. |
| Sprez’s Realistic Terrain Generator 1.0.2+26.3.immersed.1 | Preserves dimension height and blocky or smooth terrain mode after reopening a replay or seeking. The Sprez overworld uses Voxy’s actual chunk data and matching saved LODs. |

The local test checked adult and kitten poses, subtitles, mid-line audio, and block data at Y=384 in a 1,088-block Sprez dimension after a cold reopen and forward and backward seeks. Two 1080p60 exports with audio passed. The shaders-off export hid the GUI. The iterationRP export kept the GUI visible and included the dialogue subtitle. The test used Voxy 0.2.20-beta, Sodium 0.9.3-beta.1 and Iris 1.11.7.

Make a new recording to capture the added tracks. The verified scope is the tested singleplayer scene with the listed mods. Fast seed sampling remains available in supported noise-based worlds. Voxy’s saved LOD cache reflects its stored terrain at each location. Install the companion mods and packs separately.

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
| Physics Mod Pro 189b | Flashback records local block destruction and dropped-item rotation, and advances the native ocean, cloth and debris simulations during replay and export. Registered splashes use the replay particle track and recorded boat movement regenerates wakes. | Procedural simulations can produce different wave shapes and debris trajectories. |
| Particle Rain, Falling Leaves | Stores the Particle Rain wet-weather timer, the Falling Leaves wind vector, and native local leaf emissions with their block state and position. Seeking discards stale particle, rain-height and wind caches before recently recorded events are applied. | Use the original particle-mod configurations for matching effects. |
| CoolRain | Records local weather sounds with their sound-event ID, position, volume, pitch and random seed. Export uses those events with the original sound assets. | Enable **Record Audio** for the soundtrack. |
| AmbientEnvironment | Playback uses the installed mod's position-dependent grass and water color resolvers. | Runtime uses the active biome data and packs. |
| Weather Glass 0.6.0 | Stores window frost coverage, condensation and wipe masks, cleared dust surfaces, and arm sway independently of the video. | Keep the original Weather Glass settings for matching materials and texture sizes. |
| Ji AFK Cinematic | Records camera paths, cuts, HUD and hand visibility, letterbox, passive-chat visibility, focus parameters when available, and the resolved soundtrack and its timing. | Shots and stereo soundtrack verified through export, including a shot reframed with editor keyframes and a rewind before the soundtrack. Ji's installed Fabric 26.3 release ships with live optical focus compiled off. A controlled replay sample exercised native focus preview and export with iterationRP. |
| FirstPerson, Real Camera | FirstPerson uses the recorded body and hand presentation described above. Real Camera retains its existing optional adapter. | FirstPerson replay and export were exercised. Real Camera still needs current end-to-end tests. |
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

### Sound and voice in the 0.43.6+gui.17 development build

| Mod | Replay behavior |
| --- | --- |
| AmbientSounds | Records the active ambience, chosen audio files, and gain and pitch changes. Seeking restores the active ambience. A resumed track can restart its audio file. |
| Drip Sounds, Presence Footsteps, Sounds | Records client-side effects when they reach the sound engine, including delayed footsteps and configured Sounds effects. Playback uses the recorded sample and position. |
| Extreme Sound Muffler | The active muffle rules apply once. Minecraft's separate category gain remains adjustable when playing or exporting a replay. |
| Sound Physics Remastered | Uses native filters for gameplay sounds and keeps the game, voice chat, and export OpenAL contexts separate. |
| Simple Voice Chat | Records voice when enabled. Preview uses Simple Voice Chat. Export mixes recorded voice on the export timeline and honors the editor's voice mutes. Positional and entity sources use the export camera for spatialization. The voice export mix is dry. |

Make a new recording for the client-side sound track. Turn on **Record Voice Chat** during recording to capture voice, then select **Record Audio** when exporting to include sound.

The isolated sound scene exported at 1080p60 with 48 kHz stereo audio, with shaders off and with Iris/iterationRP. The tests checked the four recorded sound sources, the applied muffler gain, the export device's Sound Physics filters, a synthetic voice signal in the encoded audio, and voice-channel cleanup after seeking. Multiplayer proximity and group voice sessions still need verification.

### Shutdown fix in the 0.43.6+gui.18 development build

Inventory Sorter's background compatibility download has separate five-second connect and read timeouts. Its worker can finish while Minecraft is open, and Minecraft can shut down while a request is pending. The fix targets the installed Inventory Sorter 3.0.1 build for Fabric 26.3.

### Shaders, lighting and sky in the 0.43.6+gui.19 development build

- Open **File → Shader Packs** in the replay editor to select or configure an Iris shader. New replays list the shader active at the start of recording. Export uses the shader currently selected in Iris. For AVPBR Retextured with Euphoria, set **RP Support → labPBR** in the generated shader.
- ScalableLux restores recorded block light and skylight for full chunks and incremental light packets. The fix also applies when opening older replays that contain those packets.
- Skyboxify updates biome and height fades from the replay camera during preview and export. A seek recomputes the fade at the new camera location. Shader-side animation, exposure, and temporal history still follow Iris and the chosen shader.
- The custom sky pass releases Iris's old uniform listeners before the sun and moon passes. First-person replay hands use their avatar renderer directly when EntityCulling supplies a world culling placeholder during a seek.

### World rendering and distant terrain in the 0.43.6+gui.20 development build

- Sodium and Voxy use their native flawless-frame export integration. New recordings save Voxy's world ID so a moved local save can reuse its matching cache. Keep the Voxy cache with the world if moving it between profiles.
- The recorded avatar uses its current render state when EntityCulling returns a placeholder after a jump. Terrain still occludes the player normally.
- Fancy World Animations uses the replay clock in preview and export. Checkpoints remove old animation meshes, and recorded block updates retain their original tick. The Sodium terrain hook uses FWA's own invisible model when FWA draws an animated block separately.
- Sodium Extra, More Culling, Optimized Block Entities, ImmediatelyFast, and Grassrise keep using their native render hooks.

### Grassrise in the 0.43.6+gui.21 development build

Flashback supplies the Grassrise blade sprite bounds to compatible shaderpacks through Iris. The local Solas and iterationRP edits use those bounds to exclude only blade geometry from the shadow and voxel passes. Grassrise's native lighting and shadow hooks for Complementary use a separate local Grassrise 2.0.0 build verified with Iris 1.11.7 and Sodium 0.9.2 on Minecraft 26.3. The local Grassrise and shaderpack edits are supplied separately from the Flashback JAR.

### Physics Mod Pro in the 0.43.6+gui.22 development build

Physics Mod uses replay time during playback and the export's client simulation time for frame-by-frame updates. Seeking clears transient physics state. An export warms the native simulator for up to two seconds of recorded gameplay before drawing its first frame.

New recordings retain the original block state for local break effects and sample dropped-item rotation so repeated preview draws and different export frame rates do not accumulate extra rotation. The replay can still use the existing particle track without Physics Mod installed. Native effects use the Physics Mod settings active during playback.

### Menus and background behavior in the 0.43.6+gui.23 development build

- Flashback records the blur radius and the GUI layers on either side of the blur pass. Blur+ transitions are composited over the newly rendered scene during export. Shader-free preview also uses the recorded radius.
- Dynamic FPS uses its focused profile during export and reevaluates the real window state when the job ends, including when an export fails. This protects export graphics and audio from background settings.
- FancyMenu keeps its normal menus. Replay frames are excluded from its Seamless World Loading screenshot cache.
- Perception and ShatterLib effects follow replay tick and seek boundaries. Native projectile trails rebuild from replayed entity motion, and the recorded camera track preserves the original shake in the recorded view.

## How to use

1. Record a **new** replay while opening the interfaces you want to show.
2. Open the replay. Choose shaders and resource packs from the **File** menu and apply the changes before export.
3. Select **File → Export Video**. Use **Perspective**, set the resolution and frame rate you want, and leave **No GUI unchecked** to include the recorded interfaces. Check it to omit the GUI.
4. Review the resulting video, particularly interface transitions, camera movement and modded animations. Export happens offline: a 60 FPS file does not imply the game rendered at 60 FPS during recording.

## Tested and known limitations

- The released **0.43.6+gui.23** JAR passed isolated 1080p60 exports with shaders off and with Iris and custom iterationRP. Tests covered blur fades, paused Perception effects, projectile trails, rewind cleanup, FancyMenu screenshot isolation, and Dynamic FPS switching into and out of its focused state. Recorded blur previews in the shader-free editor and appears in exports with either shader setting.
- The Physics Mod Pro v189b regression also passed on the released JAR with Iris and custom iterationRP. The exports reproduced boat wakes, water particles, debris, cloth and vines. A clip starting mid-action contained warmed-up debris and the recorded item rotation on its first frame. The earlier **0.43.6+gui.22** build passed its shader-free physics and sound and voice fixtures.
- Capes, leashes and fishing lines still need individual visual checks. The simulator regenerates wave shapes and debris trajectories from replayed events.
- Group 11's terrain fixture passed five seeks and 1080p60 exports with shaders off and custom iterationRP. It checked FWA opening and closing ticks, rewind cleanup, Sodium's animated mesh replacement, native Sodium and Voxy flawless frames, and a Voxy cache copied to a new save location.
- Group 10 passed five seeks and a 567-frame 1080p60 export with each of the installed iterationRP and Euphoria (labPBR) packs. The fixture checked block light, Skyboxify fades, Iris's replay shader screen and AVPBR stone material sprites. A separate test passed with shaders off and ScalableLux absent, and the Group 9 audio fixture also passed with iterationRP on the Group 10 build.
- In an isolated Fabric 26.3 profile, a new test replay had zero dropped UI encode jobs and no camera-sample gaps over two ticks. A recorded pause menu appeared and disappeared in the exported video.
- The water-effects recording exported at 1920 × 1080, 60 FPS with shaders off and with Iris/iterationRP. Both videos decoded successfully. Repeated seeks returned the same water texture frame at the same replay tick.
- Earlier short Iris export tests measured roughly 1.7–1.8 GiB of dedicated GPU memory. Some camera samples were unavailable near the start of those tests. Long exports and exact camera reconstruction with Iris need more verification.
- Distant terrain flicker remains unresolved. The progress display showed Rendering during sampled checks, but it was not continuously recorded to rule out every brief flicker.
- Individual effects across every environmental mod, long multiplayer recordings, other shader packs and driver combinations still need verification. Back up valuable replays.

## Reporting problems

If you encounter a problem, please report it on the fork's issue tracker. Include your Minecraft, Fabric and mod versions, how to reproduce the issue, and the shader you used. A short replay or relevant log can help. Please check it for private information before sharing. Thank you for helping test the build. [Report an issue](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/issues)

## Credits and license

Original Flashback: Moulberry and upstream contributors. This experimental build contains AI-assisted changes on top of their work. See [LICENSE.md](LICENSE.md) for the original license and localization credits. Any third-party components retain their own licenses.
