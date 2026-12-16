# Flashback 0.43.6+gui.36 for Minecraft 26.3

This experimental source prerelease targets Minecraft 26.3 on Fabric. It includes the earlier camera, interface, terrain and AuthBack work.

## Compatibility

- **Playful Cats 1.1.2+26.3-compat-test** records animation triggers and pose samples. Preview and export use replay time to restore adult and kitten poses when seeking.
- **Villager News 1.3.5+local.26.3** restores dialogue gestures, subtitles and positional voice audio. Starting playback or export mid-line resumes the audio at the recorded position.
- **Voxy SeedGen 0.3.1** keeps seed generation and seed-sharing packets out of replay sessions. Voxy can load recorded chunks and matching saved LODs. Fast seed sampling remains available in supported noise-based worlds.
- **Sprez’s Realistic Terrain Generator 1.0.2+26.3.immersed.1** preserves the recorded dimension height and terrain mode on replay reopen and seek. In the Sprez overworld, Voxy uses actual chunks and matching saved LODs.

This build fixes an audio queue race during the switch to the export device. It also queues Voxy HUD messages outside the active world render pass.

## Verification

Tested in a disposable singleplayer copy of the modpack with Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, Java 25, Voxy 0.2.20-beta, Sodium 0.9.3-beta.1 and Iris 1.11.7. The test recorded adult and kitten animations and a Villager News line in a Sprez world. It checked a cold reopen, forward and backward seeks, the same paused pose after rewinding, and mid-line audio.

Both 1920 × 1080, 60 FPS H.264/AAC exports decoded across 189 frames. One ran with shaders off and the GUI hidden. The iterationRP export had the GUI enabled and showed the dialogue subtitle. The Sprez test retained the 1,088-block dimension height and a recorded block at Y=384.

These checks cover the listed builds and the local test scene. Long recordings, multiplayer and other shader stacks still need testing. Make a new recording to capture the added tracks. Install the companion mods, resource packs and shaderpack separately.

## Build and report issues

Build from this tag with JDK 25. Use `gradlew.bat build` on Windows or `./gradlew build` on Linux or macOS. The local build writes `build/libs/merged-0.43.6+gui.36.jar`. See the [README](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/blob/v0.43.6-gui.36-mc26.3/README.md) and [upstream license](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/blob/v0.43.6-gui.36-mc26.3/LICENSE.md).

If you find a problem, please share reproduction steps and the exact mod and shader versions. Thank you for testing. [Report an issue](https://github.com/RajAgamSinghKalra/flashback-gui-rendering/issues)
