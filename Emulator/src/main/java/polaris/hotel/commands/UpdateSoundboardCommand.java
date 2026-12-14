package polaris.hotel.commands;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.core.TextsManager;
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
                texts().getValue("commands.keys.cmd_update_soundboard", "update_soundboard;reload_soundboard")
                        .split(";"));
    }

    @Override
    public boolean handle(GameClient gameClient, String[] params) {
        String folder = config().getValue("soundboard.sync.sounds.path", "").trim();
        String manifest = config().getValue("soundboard.sync.manifest.path", "").trim();
        if (folder.isEmpty() || manifest.isEmpty()) {
            whisper(
                    gameClient,
                    texts().getValue(
                                    "commands.error.cmd_update_soundboard.not_configured",
                                    "Set soundboard.sync.sounds.path and soundboard.sync.manifest.path in emulator_settings first."));
            return true;
        }

        var environment = Emulator.getGameEnvironment();
        SoundboardManager manager = environment.getSoundboardManager();
        int staffUserId = gameClient.getUser().getUserInfo().getId();
        int minRank = Math.max(1, config().getInt("soundboard.sync.min_rank", 1));
        int cooldown = Math.clamp(
                config().getInt("soundboard.sync.cooldown.seconds", 0), 0, SoundboardManager.MAX_PAD_COOLDOWN_SECONDS);
        Set<String> catalog = manager.getCatalog().stream()
                .map(sound -> sound.classname == null ? "" : sound.classname.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        SoundboardFolderSync.Report report;
        try {
            report = SoundboardFolderSync.run(
                    Path.of(folder),
                    Path.of(manifest),
                    config().getValue("soundboard.sync.category", ""),
                    catalog::contains,
                    new SoundboardFolderSync.PadWriter() {
                        @Override
                        public boolean add(String classname, String name) {
                            return write(classname, name) == SoundboardFolderSync.PadOutcome.ADDED;
                        }

                        @Override
                        public SoundboardFolderSync.PadOutcome write(String classname, String name) {
                            SoundboardCatalogResult result = manager.upsert(
                                    staffUserId,
                                    new SoundboardCatalogCommand(0, name, classname, "", minRank, true, cooldown));
                            SoundboardFolderSync.PadOutcome outcome = outcomeOf(result);
                            if (outcome == SoundboardFolderSync.PadOutcome.SKIPPED) {
                                LOGGER.warn("Soundboard pad {} was not added: {}", classname, result.code());
                            }
                            return outcome;
                        }
                    });
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Soundboard folder sync failed", exception);
            whisper(
                    gameClient,
                    texts().getValue(
                                    "commands.error.cmd_update_soundboard.failed",
                                    "The soundboard folder could not be read: %error%")
                            .replace("%error%", String.valueOf(exception.getMessage())));
            return true;
        }

        manager.reload();
        SoundboardSettingsSender.sendToActiveRooms(manager, environment.getRoomManager());

        whisper(
                gameClient,
                texts().getValue(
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
                    texts().getValue(
                                    "commands.error.cmd_update_soundboard.catalog_stopped",
                                    "Some pads were not added: the catalog is full or the database refused them."));
        }
        return true;
    }

    /**
     * A full catalog or a database that refuses stops every pad after it; a refusal of this pad's own name, address,
     * rank or cooldown leaves the next clips to be tried.
     */
    static SoundboardFolderSync.PadOutcome outcomeOf(SoundboardCatalogResult result) {
        return switch (result.code()) {
            case SUCCESS -> SoundboardFolderSync.PadOutcome.ADDED;
            case CATALOG_FULL, PERSISTENCE_FAILURE, FORBIDDEN -> SoundboardFolderSync.PadOutcome.STOP;
            case INVALID_NAME, INVALID_URL, INVALID_RANK, INVALID_ORDER, NOT_FOUND, INVALID_COOLDOWN ->
                SoundboardFolderSync.PadOutcome.SKIPPED;
        };
    }

    private static ConfigurationManager config() {
        return Emulator.getConfig();
    }

    private static TextsManager texts() {
        return Emulator.getTexts();
    }

    private static void whisper(GameClient gameClient, String text) {
        gameClient.getUser().whisper(text, RoomChatMessageBubbles.ALERT);
    }
}
