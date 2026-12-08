package polaris.hotel.commands;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.soundboard.SoundboardCatalogCommand;
import polaris.hotel.soundboard.SoundboardCatalogResult;
import polaris.hotel.soundboard.SoundboardFolderSync;
import polaris.hotel.soundboard.SoundboardManager;
import polaris.messages.incoming.soundboard.SoundboardSettingsSender;

/**
 * {@code :update_soundboard} reads the soundboard clip folder: every new clip gets a clean file name, an entry in
 * the asset manifest and a pad in the catalog ({@link SoundboardFolderSync}), then the open rooms get the new
 * catalog. The folder and the manifest are emulator settings, so the emulator must see the asset files.
 */
public class UpdateSoundboardCommand extends Command {
    private static final Logger LOGGER = LoggerFactory.getLogger(UpdateSoundboardCommand.class);

    public UpdateSoundboardCommand() {
        super(
                "cmd_update_soundboard",
                Emulator.getTexts()
                        .getValue("commands.keys.cmd_update_soundboard", "update_soundboard;reload_soundboard")
                        .split(";"));
    }

    @Override
    public boolean handle(GameClient gameClient, String[] params) {
        String folder =
                Emulator.getConfig().getValue("soundboard.sync.sounds.path", "").trim();
        String manifest = Emulator.getConfig()
                .getValue("soundboard.sync.manifest.path", "")
                .trim();
        if (folder.isEmpty() || manifest.isEmpty()) {
            whisper(
                    gameClient,
                    Emulator.getTexts()
                            .getValue(
                                    "commands.error.cmd_update_soundboard.not_configured",
                                    "Set soundboard.sync.sounds.path and soundboard.sync.manifest.path in emulator_settings first."));
            return true;
        }

        var environment = Emulator.getGameEnvironment();
        SoundboardManager manager = environment.getSoundboardManager();
        int staffUserId = gameClient.getUser().getUserInfo().getId();
        int minRank = Math.max(1, Emulator.getConfig().getInt("soundboard.sync.min_rank", 1));
        int cooldown = Math.clamp(
                Emulator.getConfig().getInt("soundboard.sync.cooldown.seconds", 0),
                0,
                SoundboardManager.MAX_PAD_COOLDOWN_SECONDS);
        Set<String> catalog = manager.getCatalog().stream()
                .map(sound -> sound.classname == null ? "" : sound.classname.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        SoundboardFolderSync.Report report;
        try {
            report = SoundboardFolderSync.run(
                    Path.of(folder),
                    Path.of(manifest),
                    Emulator.getConfig().getValue("soundboard.sync.category", ""),
                    catalog::contains,
                    (classname, name) -> {
                        SoundboardCatalogResult result = manager.upsert(
                                staffUserId,
                                new SoundboardCatalogCommand(0, name, classname, "", minRank, true, cooldown));
                        return result.successful();
                    });
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Soundboard folder sync failed", exception);
            whisper(
                    gameClient,
                    Emulator.getTexts()
                            .getValue(
                                    "commands.error.cmd_update_soundboard.failed",
                                    "The soundboard folder could not be read: %error%")
                            .replace("%error%", String.valueOf(exception.getMessage())));
            return true;
        }

        manager.reload();
        SoundboardSettingsSender.sendToActiveRooms(manager, environment.getRoomManager());

        whisper(
                gameClient,
                Emulator.getTexts()
                        .getValue(
                                "commands.success.cmd_update_soundboard",
                                "Soundboard updated: %added% new pads, %renamed% files renamed, %manifest% manifest entries added, %unchanged% unchanged.")
                        .replace(
                                "%added%",
                                Integer.toString(report.addedToCatalog().size()))
                        .replace("%renamed%", Integer.toString(report.renamed().size()))
                        .replace(
                                "%manifest%",
                                Integer.toString(report.addedToManifest().size()))
                        .replace("%unchanged%", Integer.toString(report.unchanged())));
        if (report.catalogStopped()) {
            whisper(
                    gameClient,
                    Emulator.getTexts()
                            .getValue(
                                    "commands.error.cmd_update_soundboard.catalog_stopped",
                                    "Some pads were not added: the catalog is full or the database refused them."));
        }
        return true;
    }

    private static void whisper(GameClient gameClient, String text) {
        gameClient.getUser().whisper(text, RoomChatMessageBubbles.ALERT);
    }
}
