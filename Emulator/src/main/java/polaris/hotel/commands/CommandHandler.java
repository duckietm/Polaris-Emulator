package polaris.hotel.commands;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.CommandLog;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.permissions.PermissionSetting;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetCommand;
import polaris.hotel.pets.PetVocalsType;
import polaris.hotel.pets.RideablePet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomRightLevels;
import polaris.messages.outgoing.rooms.users.RoomUserTypingComposer;
import polaris.plugin.events.users.UserCommandEvent;
import polaris.plugin.events.users.UserExecuteCommandEvent;

public class CommandHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(CommandHandler.class);

    static final String GENERIC_ERROR_KEY = "commands.error.generic";
    static final String GENERIC_ERROR_FALLBACK = "Something went wrong running that command.";
    static final String NO_PERMISSION_KEY = "commands.error.no_permission";
    static final String NO_PERMISSION_FALLBACK = "You do not have permission to use this command.";

    // In registration order: when two commands share an alias, the one registered last runs, so a plugin that
    // replaces a built-in command wins every time instead of whichever the hash order picked.
    private static final LinkedHashMap<String, Command> commands = new LinkedHashMap<>();
    /**
     * Commands that act on the caller's room. Sent from the staff chat there is none, and they threw a
     * NullPointerException; they now do nothing.
     */
    static final Set<Class<? extends Command>> ROOM_COMMANDS = Set.of(
            RoomGiftCommand.class,
            SayAllCommand.class,
            RoomCreditsCommand.class,
            RoomPointsCommand.class,
            RoomItemCommand.class,
            RoomEffectCommand.class,
            FreezeCommand.class,
            MimicCommand.class,
            PullCommand.class,
            PushCommand.class,
            SuperPullCommand.class,
            TransformCommand.class,
            RoomBundleCommand.class,
            RoomBadgeCommand.class,
            WordQuizCommand.class);

    private static final Comparator<Command> ALPHABETICAL_ORDER = new Comparator<>() {
        public int compare(Command c1, Command c2) {
            int res = String.CASE_INSENSITIVE_ORDER.compare(c1.permission, c2.permission);
            return (res != 0) ? res : c1.permission.compareTo(c2.permission);
        }
    };

    public CommandHandler() {
        long millis = System.currentTimeMillis();
        this.reloadCommands();
        LOGGER.info("Command Handler -> Loaded! ({} MS)", System.currentTimeMillis() - millis);
    }

    public static void addCommand(Command command) {
        if (command == null) return;

        warnAboutSharedAliases(command);
        commands.put(command.getClass().getName(), command);
    }

    private static void warnAboutSharedAliases(Command command) {
        if (command.keys == null) return;

        for (Command other : commands.values()) {
            if (other.getClass() == command.getClass() || other.keys == null) continue;

            for (String key : command.keys) {
                for (String otherKey : other.keys) {
                    if (key != null && key.equalsIgnoreCase(otherKey)) {
                        LOGGER.warn(
                                "Command alias ':{}' of {} is also used by {}; {} runs",
                                key,
                                command.getClass().getName(),
                                other.getClass().getName(),
                                command.getClass().getName());
                    }
                }
            }
        }
    }

    /**
     * Drops the commands whose classes a plugin's class loader defined. They stayed in this map after the plugin was
     * unloaded or failed to start, still runnable, and kept its class loader - and on Windows its jar - alive.
     */
    public static int removeCommandsLoadedBy(ClassLoader loader) {
        if (loader == null) return 0;

        int before = commands.size();
        commands.values().removeIf(command -> command.getClass().getClassLoader() == loader);
        return before - commands.size();
    }

    public static void addCommand(Class<? extends Command> command) {
        try {
            // command.getConstructor().setAccessible(true);
            addCommand(command.getDeclaredConstructor().newInstance());
            LOGGER.debug("Added command: {}", command.getName());
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }
    }

    /** What running a line as a command did. Only {@link #SUCCESS} counts as handled for RCON, wired and plugins. */
    enum CommandOutcome {
        /** Not a known command (or a pet command): the line stays plain chat. */
        UNKNOWN(false),
        SUCCESS(true),
        /** The command ran and returned false; easter eggs rely on the line still being said. */
        RETURNED_FALSE(false),
        /** The command threw. */
        FAILED(true),
        /** A known command the user may not use. */
        NO_PERMISSION(true);

        private final boolean consumesChat;

        CommandOutcome(boolean consumesChat) {
            this.consumesChat = consumesChat;
        }

        boolean consumesChat() {
            return this.consumesChat;
        }
    }

    /**
     * Runs a command line. Returns true only when the command ran successfully; used by RCON, wired,
     * sticky poles and plugins, so it gives no extra feedback.
     */
    public static boolean handleCommand(GameClient gameClient, String commandLine) {
        return execute(gameClient, commandLine) == CommandOutcome.SUCCESS;
    }

    /**
     * Runs a line the player typed. A failing or forbidden command is answered with a whisper and not said
     * in the room; returns true when the line must not be said as chat.
     */
    public static boolean handleChatCommand(GameClient gameClient, String commandLine) {
        CommandOutcome outcome = execute(gameClient, commandLine);

        if (outcome == CommandOutcome.FAILED) {
            gameClient
                    .getUser()
                    .whisperLocalizedOrDefault(GENERIC_ERROR_KEY, GENERIC_ERROR_FALLBACK, RoomChatMessageBubbles.ALERT);
        } else if (outcome == CommandOutcome.NO_PERMISSION) {
            gameClient
                    .getUser()
                    .whisperLocalizedOrDefault(NO_PERMISSION_KEY, NO_PERMISSION_FALLBACK, RoomChatMessageBubbles.ALERT);
        }

        return outcome.consumesChat();
    }

    private static CommandOutcome execute(GameClient gameClient, String commandLine) {
        if (gameClient != null && commandLine != null) {
            if (commandLine.startsWith(":")) {
                commandLine = commandLine.replaceFirst(":", "");

                // Any run of whitespace separates two parameters: "a  b" is two, not three with an empty one.
                String[] parts = commandLine.trim().split("\\s+");

                if (parts.length >= 1) {
                    for (Command command : commands.sequencedValues().reversed()) {
                        for (String s : command.keys) {
                            if (s.equalsIgnoreCase(parts[0])) {
                                boolean succes = false;
                                boolean failed = false;
                                if (command.permission == null
                                        || gameClient
                                                .getUser()
                                                .hasPermission(
                                                        command.permission,
                                                        gameClient
                                                                                        .getUser()
                                                                                        .getUserInfo()
                                                                                        .getCurrentRoom()
                                                                                != null
                                                                        && (gameClient
                                                                                .getUser()
                                                                                .getUserInfo()
                                                                                .getCurrentRoom()
                                                                                .hasRights(gameClient.getUser()))
                                                                || gameClient
                                                                        .getUser()
                                                                        .hasPermission(Permission.ACC_PLACEFURNI)
                                                                || (gameClient
                                                                                        .getUser()
                                                                                        .getUserInfo()
                                                                                        .getCurrentRoom()
                                                                                != null
                                                                        && gameClient
                                                                                        .getUser()
                                                                                        .getUserInfo()
                                                                                        .getCurrentRoom()
                                                                                        .getGuildId()
                                                                                > 0
                                                                        && gameClient
                                                                                .getUser()
                                                                                .getUserInfo()
                                                                                .getCurrentRoom()
                                                                                .getGuildRightLevel(
                                                                                        gameClient.getUser())
                                                                                .isEqualOrGreaterThan(
                                                                                        RoomRightLevels
                                                                                                .GUILD_RIGHTS)))) {
                                    if (ROOM_COMMANDS.contains(command.getClass())
                                            && gameClient
                                                            .getUser()
                                                            .getUserInfo()
                                                            .getCurrentRoom()
                                                    == null) {
                                        return CommandOutcome.RETURNED_FALSE;
                                    }

                                    try {
                                        UserExecuteCommandEvent userExecuteCommandEvent =
                                                new UserExecuteCommandEvent(gameClient.getUser(), command, parts);
                                        Emulator.getPluginManager().fireEvent(userExecuteCommandEvent);

                                        if (userExecuteCommandEvent.isCancelled()) {
                                            return userExecuteCommandEvent.isSuccess()
                                                    ? CommandOutcome.SUCCESS
                                                    : CommandOutcome.RETURNED_FALSE;
                                        }

                                        if (gameClient.getUser().getUserInfo().getCurrentRoom() != null)
                                            gameClient
                                                    .getUser()
                                                    .getUserInfo()
                                                    .getCurrentRoom()
                                                    .sendComposer(new RoomUserTypingComposer(
                                                                    gameClient
                                                                            .getUser()
                                                                            .getRoomUnit(),
                                                                    false)
                                                            .compose());

                                        UserCommandEvent event = new UserCommandEvent(
                                                gameClient.getUser(), parts, command.handle(gameClient, parts));
                                        Emulator.getPluginManager().fireEvent(event);

                                        succes = event.succes;
                                    } catch (Exception e) {
                                        LOGGER.error("Caught exception", e);
                                        failed = true;
                                    }

                                    if (gameClient
                                            .getUser()
                                            .getUserInfo()
                                            .getRank()
                                            .isLogCommands()) {
                                        Emulator.getDatabaseLogger()
                                                .store(new CommandLog(
                                                        gameClient
                                                                .getUser()
                                                                .getUserInfo()
                                                                .getId(),
                                                        command,
                                                        commandLine,
                                                        succes));
                                    }

                                    if (failed) {
                                        return CommandOutcome.FAILED;
                                    }

                                    return succes ? CommandOutcome.SUCCESS : CommandOutcome.RETURNED_FALSE;
                                }

                                return CommandOutcome.NO_PERMISSION;
                            }
                        }
                    }
                }
            } else {
                String[] args = commandLine.trim().split("\\s+");

                if (args.length <= 1) return CommandOutcome.UNKNOWN;

                if (gameClient.getUser().getUserInfo().getCurrentRoom() != null) {
                    Room room = gameClient.getUser().getUserInfo().getCurrentRoom();

                    if (room.getCurrentPets().isEmpty()) return CommandOutcome.UNKNOWN;

                    for (Pet pet : room.getCurrentPets().values()) {
                        if (pet != null) {
                            if (pet.getName().equalsIgnoreCase(args[0])) {
                                StringBuilder s = new StringBuilder();

                                for (int i = 1; i < args.length; i++) {
                                    s.append(args[i]).append(" ");
                                }

                                s = new StringBuilder(s.substring(0, s.length() - 1));

                                for (PetCommand command : pet.getPetData().getPetCommands()) {
                                    if (command.key.equalsIgnoreCase(s.toString())) {
                                        if (pet instanceof RideablePet rideablePet && rideablePet.getRider() != null) {
                                            if (rideablePet
                                                            .getRider()
                                                            .getUserInfo()
                                                            .getId()
                                                    == gameClient
                                                            .getUser()
                                                            .getUserInfo()
                                                            .getId()) {
                                                rideablePet
                                                        .getRider()
                                                        .getUserInfo()
                                                        .dismountPet();
                                            }
                                            break;
                                        }

                                        if (command.level <= pet.getLevel())
                                            pet.handleCommand(command, gameClient.getUser(), args);
                                        else pet.say(pet.getPetData().randomVocal(PetVocalsType.UNKNOWN_COMMAND));

                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return CommandOutcome.UNKNOWN;
    }

    public static Command getCommand(String key) {
        for (Command command : commands.sequencedValues().reversed()) {
            for (String k : command.keys) {
                if (key.equalsIgnoreCase(k)) {
                    return command;
                }
            }
        }

        return null;
    }

    public void reloadCommands() {
        addCommand(new AboutCommand());
        addCommand(new AfkCommand());
        addCommand(new AlertCommand());
        addCommand(new AllowTradingCommand());
        addCommand(new ArcturusCommand());
        addCommand(new BadgeCommand());
        addCommand(new BanCommand());
        addCommand(new BlockAlertCommand());
        addCommand(new BotsCommand());
        addCommand(new CalendarCommand());
        addCommand(new ChatTypeCommand());
        addCommand(new CommandsCommand());
        addCommand(new ControlCommand());
        addCommand(new CoordsCommand());
        addCommand(new CreditsCommand());
        addCommand(new DanceCommand());
        addCommand(new DiagonalCommand());
        addCommand(new DisableMassMentionsCommand());
        addCommand(new DisableMentionsCommand());
        addCommand(new DisconnectCommand());
        addCommand(new EjectAllCommand());
        addCommand(new EmptyInventoryCommand());
        addCommand(new EmptyBotsInventoryCommand());
        addCommand(new EmptyPetsInventoryCommand());
        addCommand(new EmuStatsCommand());
        addCommand(new EnableCommand());
        addCommand(new EventCommand());
        addCommand(new FacelessCommand());
        addCommand(new FastwalkCommand());
        addCommand(new FilterWordCommand());
        addCommand(new FreezeBotsCommand());
        addCommand(new FreezeCommand());
        addCommand(new FurniDataCommand());
        addCommand(new GiftCommand());
        addCommand(new GiveCollectibleCommand());
        addCommand(new GiveRankCommand());
        addCommand(new HabnamCommand());
        addCommand(new HandItemCommand());
        addCommand(new EpicPopupCommand());
        addCommand(new HappyHourCommand());
        addCommand(new HideWiredCommand());
        addCommand(new HotelAlertCommand());
        addCommand(new HotelAlertLinkCommand());
        addCommand(new InvisibleCommand());
        addCommand(new IPBanCommand());
        addCommand(new LayCommand());
        addCommand(new MachineBanCommand());
        addCommand(new MaintenanceCommand());
        addCommand(new MassBadgeCommand());
        addCommand(new RoomBadgeCommand());
        addCommand(new MassCreditsCommand());
        addCommand(new MassGiftCommand());
        addCommand(new MassPixelsCommand());
        addCommand(new MassPointsCommand());
        addCommand(new MimicCommand());
        addCommand(new MoonwalkCommand());
        addCommand(new MultiCommand());
        addCommand(new MuteBotsCommand());
        addCommand(new MuteCommand());
        addCommand(new MutePetsCommand());
        addCommand(new PayCommand());
        addCommand(new PetInfoCommand());
        addCommand(new PickallCommand());
        addCommand(new PickallBuildersClubCommand());
        addCommand(new PingCommand());
        addCommand(new ProfileImageCommand());
        addCommand(new PixelCommand());
        addCommand(new PluginsCommand());
        addCommand(new PointsCommand());
        addCommand(new PromoteTargetOfferCommand());
        addCommand(new PullCommand());
        addCommand(new PushCommand());
        addCommand(new RedeemCommand());
        addCommand(new ReloadRoomCommand());
        addCommand(new RoomAlertCommand());
        addCommand(new RoomBundleCommand());
        addCommand(new CopyRoomCommand());
        addCommand(new DebugLoadCommand());
        addCommand(new RoomCreditsCommand());
        addCommand(new RoomDanceCommand());
        addCommand(new RoomEffectCommand());
        addCommand(new RoomGiftCommand());
        addCommand(new RoomSpecialEffectCommand());
        addCommand(new RoomItemCommand());
        addCommand(new RoomKickCommand());
        addCommand(new RoomMuteCommand());
        addCommand(new RoomPixelsCommand());
        addCommand(new RoomPointsCommand());
        addCommand(new SayAllCommand());
        addCommand(new SayCommand());
        addCommand(new SetMaxCommand());
        addCommand(new SetPollCommand());
        addCommand(new SetRoomTemplateCommand());
        addCommand(new SetSpeedCommand());
        addCommand(new ShoutAllCommand());
        addCommand(new ShoutCommand());
        addCommand(new ShutdownCommand());
        addCommand(new SitCommand());
        addCommand(new SnowWarSaveCommand());
        addCommand(new StandCommand());
        addCommand(new SitDownCommand());
        addCommand(new StaffAlertCommand());
        addCommand(new StaffOnlineCommand());
        addCommand(new StalkCommand());
        addCommand(new SummonCommand());
        addCommand(new SummonRankCommand());
        addCommand(new SuperbanCommand());
        addCommand(new SuperPullCommand());
        addCommand(new TakeBadgeCommand());
        addCommand(new TeleportCommand());
        addCommand(new TransformCommand());
        addCommand(new UnbanCommand());
        addCommand(new UnloadRoomCommand());
        addCommand(new UnmuteCommand());
        addCommand(new UpdateAllCommand());
        addCommand(new UpdateAchievementsCommand());
        addCommand(new UpdateBotsCommand());
        addCommand(new UpdateCalendarCommand());
        addCommand(new UpdateCatalogCommand());
        addCommand(new UpdateConfigCommand());
        addCommand(new UpdateGuildPartsCommand());
        addCommand(new UpdateHotelViewCommand());
        addCommand(new UpdateItemsCommand());
        addCommand(new UpdateNavigatorCommand());
        addCommand(new UpdatePermissionsCommand());
        addCommand(new PermissionCommand());
        addCommand(new UpdatePetDataCommand());
        addCommand(new UpdatePluginsCommand());
        addCommand(new UpdatePollsCommand());
        addCommand(new UpdateRewardTracksCommand());
        addCommand(new RewardTrackPointsCommand());
        addCommand(new UpdateTextsCommand());
        addCommand(new UpdateWordFilterCommand());
        addCommand(new UserInfoCommand());
        addCommand(new WordQuizCommand());
        addCommand(new UpdateYoutubePlaylistsCommand());
        addCommand(new AddYoutubePlaylistCommand());
        addCommand(new SoftKickCommand());
        addCommand(new SubscriptionCommand());
        addCommand(new UpdateChatBubblesCommand());
        addCommand(new UpdateSoundboardCommand());
        addCommand(new GivePrefixCommand());
        addCommand(new ListPrefixesCommand());
        addCommand(new RemovePrefixCommand());
        addCommand(new WiredCommand());
        addCommand(new TestCommand());
    }

    public List<Command> getCommandsForRank(int rankId) {
        List<Command> allowedCommands = new ArrayList<>();
        if (Emulator.getGameEnvironment().getPermissionsManager().rankExists(rankId)) {
            Map<String, Permission> permissions = Emulator.getGameEnvironment()
                    .getPermissionsManager()
                    .getRank(rankId)
                    .getPermissions();

            for (Command command : commands.values()) {
                if (allowedCommands.contains(command)) continue;

                if (permissions.containsKey(command.permission)
                        && permissions.get(command.permission).setting != PermissionSetting.DISALLOWED) {
                    allowedCommands.add(command);
                }
            }
        }

        allowedCommands.sort(CommandHandler.ALPHABETICAL_ORDER);

        return allowedCommands;
    }

    public void dispose() {
        commands.clear();
        LOGGER.info("Command Handler -> Disposed!");
    }
}
