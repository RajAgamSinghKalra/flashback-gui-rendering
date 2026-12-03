package com.moulberry.flashback.editor.ui.windows;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.compat.IrisApiWrapper;
import com.moulberry.flashback.configuration.FlashbackConfigV1;
import com.moulberry.flashback.exporting.ExportJobQueue;
import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import imgui.moulberry90.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;

public class MainMenuBar {

    public static void render() {
        if (ImGui.beginMainMenuBar()) {
            renderInner();
            ImGui.endMainMenuBar();
        }
    }

    public static void renderInner() {
        FlashbackConfigV1 config = Flashback.getConfig();

        if (ImGui.beginMenu(I18n.get("flashback.menu.file") + "##File")) {
            if (ImGui.menuItem(I18n.get("flashback.menu.file.export_video") + "##ExportVideo")) {
                StartExportWindow.open();
            }
            if (!ExportJobQueue.queuedJobs.isEmpty()) {
                String name = I18n.get("flashback.menu.file.export_queue", ExportJobQueue.count());
                if (ImGui.menuItem(name + "###QueuedJobs")) {
                    ExportQueueWindow.open();
                }
            }
            if (ImGui.menuItem(I18n.get("flashback.export_screenshot") + "##ExportScreenshot")) {
                ExportScreenshotWindow.open();
            }
            if (ImGui.menuItem(I18n.get("resourcePack.title") + "##ResourcePacks")) {
                Minecraft minecraft = Minecraft.getInstance();
                minecraft.gui.setScreen(new PackSelectionScreen(minecraft.getResourcePackRepository(), repository -> {
                    minecraft.options.updateResourcePacks(repository);
                    minecraft.gui.setScreen(null);
                }, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
            }
            if (Flashback.isIrisLoaded()) {
                if (ImGui.menuItem(I18n.get(IrisApiWrapper.getShaderPackScreenLanguageKey()) + "##ShaderPacks")) {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.gui.setScreen(IrisApiWrapper.openShaderPackScreen(minecraft.gui.screen()));
                }
                var replay = Flashback.getReplayServer();
                if (replay != null && replay.getMetadata().irisShaderPack != null) {
                    String shader = replay.getMetadata().irisShaderPack;
                    ImGui.textDisabled(I18n.get("flashback.menu.file.recorded_shader",
                        shader.isEmpty() ? I18n.get("options.off") : shader));
                }
            }
            ImGui.separator();
            if (ImGui.menuItem(I18n.get("flashback.select_replay.open") + "##Open")) {
                Flashback.openReplayFromFileBrowser();
            }
            if (!config.internal.recentReplays.isEmpty()) {
                if (ImGui.beginMenu(I18n.get("flashback.open_recent_replay") + "##OpenRecentReplay")) {
                    Path replayFolder = Flashback.getReplayFolder();
                    for (String recentReplay : config.internal.recentReplays) {
                        Path path = Path.of(recentReplay);

                        if (Files.exists(path)) {
                            String display = path.toString();

                            try {
                                Path relative = replayFolder.relativize(path);
                                String relativeStr = relative.toString();
                                if (!relativeStr.contains("..")) {
                                    display = relativeStr;
                                }
                            } catch (Exception ignored) {}

                            if (ImGui.menuItem(display)) {
                                Flashback.openReplayWorld(path);
                                break;
                            }
                        }
                    }
                    ImGui.endMenu();
                }
            }
            if (ImGui.menuItem(I18n.get("flashback.exit_replay") + "##ExitReplay")) {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.level != null) {
                    minecraft.level.disconnect(Component.empty());
                }
                minecraft.disconnectWithProgressScreen();
                minecraft.gui.setScreen(new SelectReplayScreen(new TitleScreen()));
            }
            ImGui.endMenu();
        }
        if (ImGui.menuItem(I18n.get("flashback.preferences") + "##Preferences")) {
            PreferencesWindow.open();
        }

        ImGui.separator();

        if (ImGui.menuItem(I18n.get("flashback.player_list") + "##PlayerList")) {
            WindowType.PLAYER_LIST.toggle();
        }
        if (ImGui.menuItem(I18n.get("flashback.movement") + "##Movement")) {
            WindowType.MOVEMENT.toggle();
        }
        if (ImGui.menuItem(I18n.get("flashback.render_filter") + "##RenderFilter")) {
            WindowType.RENDER_FILTER.toggle();
        }
        if (ImGui.menuItem(I18n.get("flashback.keybinds") + "##Keybinds")) {
            WindowType.KEYBINDS.toggle();
        }

        ImGui.separator();

        if (ImGui.menuItem(I18n.get("flashback.hide_replay_ui") + "##HideReplayUI")) {
            Minecraft.getInstance().gui.hud.toggle();
        }
    }

}
