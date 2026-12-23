package polaris.hotel.wired.variablefx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.games.GamePlayer;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.extra.WiredExtraUserVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableFx;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableFxHealthPoints;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.variables.RoomFurniVariableManager;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.wired.WiredVariableFxConfigsComposer;
import polaris.messages.outgoing.wired.WiredVariableFxStatusComposer;
import polaris.messages.outgoing.wired.WiredVariableFxStatusRemovedComposer;

/**
 * One flush sends every viewer the configs they lack and the statuses that changed for them, and
 * only to those the box's visibility lets see the holder.
 */
class WiredVariableFxServiceTest {

    private static final int DEFINITION_ID = 20;

    private static Item base() {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getSpriteId()).thenReturn(4321);
        return base;
    }

    /** A player in the room with a client that records what it is sent. */
    private static final class Player {
        final User user = mock(User.class);
        GameClient client = mock(GameClient.class);
        final List<MessageComposer> sent = new ArrayList<>();
        final int userId;

        Player(int userId, int roomUnitId, GameTeamColors team) {
            this.userId = userId;
            UserInfo info = mock(UserInfo.class);
            when(info.getId()).thenReturn(userId);
            if (team != null) {
                GamePlayer player = mock(GamePlayer.class);
                when(player.getTeamColor()).thenReturn(team);
                when(info.getGamePlayer()).thenReturn(player);
            }
            when(this.user.getUserInfo()).thenReturn(info);
            this.openRoom(roomUnitId);
            this.connect();
        }

        /** A new unit, as opening the room makes. */
        void openRoom(int roomUnitId) {
            RoomUnit unit = mock(RoomUnit.class);
            when(unit.getId()).thenReturn(roomUnitId);
            when(unit.isInRoom()).thenReturn(true);
            when(this.user.getRoomUnit()).thenReturn(unit);
        }

        /** A new connection, as a reconnect makes. */
        void connect() {
            this.client = mock(GameClient.class);
            when(this.user.getClient()).thenReturn(this.client);
            Mockito.doAnswer(invocation -> {
                        this.sent.add(invocation.getArgument(0));
                        return null;
                    })
                    .when(this.client)
                    .sendResponse(any(MessageComposer.class));
        }

        <T> List<T> sentOf(Class<T> type) {
            List<T> matches = new ArrayList<>();
            for (MessageComposer composer : this.sent) {
                if (type.isInstance(composer)) matches.add(type.cast(composer));
            }
            return matches;
        }
    }

    private static final class Fixture {
        final Room room = mock(Room.class);
        final RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
        final RoomUserVariableManager userVariables = mock(RoomUserVariableManager.class);
        final RoomFurniVariableManager furniVariables = mock(RoomFurniVariableManager.class);
        final List<User> users = new ArrayList<>();
        final WiredExtraVariableFxHealthPoints box = new WiredExtraVariableFxHealthPoints(7, 1, base(), "", 0, 0);
        final WiredExtraUserVariable variable = new WiredExtraUserVariable(DEFINITION_ID, 1, base(), "", 0, 0);

        Fixture(int visibility) throws Exception {
            when(this.room.getId()).thenReturn(81);
            when(this.room.getRoomSpecialTypes()).thenReturn(this.specialTypes);
            when(this.room.getUserVariableManager()).thenReturn(this.userVariables);
            when(this.room.getFurniVariableManager()).thenReturn(this.furniVariables);
            when(this.room.getUsers()).thenReturn(this.users);
            when(this.room.getFloorItems()).thenReturn(Set.of());

            this.box.setX((short) 2);
            this.box.setY((short) 3);
            this.box.saveData(
                    new WiredSettings(
                            new int[] {
                                WiredExtraVariableFx.SOURCE_USER,
                                visibility,
                                0,
                                3000,
                                0,
                                -1,
                                2,
                                0,
                                0,
                                100,
                                0,
                                0,
                                0,
                                0,
                                0,
                                0
                            },
                            "",
                            new int[0],
                            0),
                    null);
            Set<InteractionWiredExtra> extras = new LinkedHashSet<>();
            extras.add(this.box);
            extras.add(this.variable);
            when(this.specialTypes.getExtras()).thenReturn(extras);
            when(this.specialTypes.getExtras(2, 3)).thenReturn(extras);
        }

        Player join(int userId, int roomUnitId, GameTeamColors team, Integer value) {
            Player player = new Player(userId, roomUnitId, team);
            this.users.add(player.user);
            if (value != null) {
                when(this.userVariables.hasVariable(userId, DEFINITION_ID)).thenReturn(true);
                when(this.userVariables.getCurrentValue(userId, DEFINITION_ID)).thenReturn(value);
            }
            return player;
        }
    }

    @Test
    void aNewcomerGetsTheConfigsAndAFullStatusSync() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player holder = fixture.join(1, 100, null, 60);
        Player watcher = fixture.join(2, 101, null, null);
        WiredVariableFxService service = new WiredVariableFxService(81);

        service.flush(fixture.room);

        for (Player player : List.of(holder, watcher)) {
            assertEquals(2, player.sent.size(), "user " + player.userId);
            assertInstanceOf(WiredVariableFxConfigsComposer.class, player.sent.getFirst());
            assertInstanceOf(WiredVariableFxStatusComposer.class, player.sent.get(1));
        }
    }

    @Test
    void aReconnectOrANewEntryStartsTheViewerOver() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player holder = fixture.join(1, 100, null, 60);
        Player watcher = fixture.join(2, 101, null, null);
        WiredVariableFxService service = new WiredVariableFxService(81);
        service.flush(fixture.room);
        holder.sent.clear();
        watcher.sent.clear();

        watcher.connect();
        service.flush(fixture.room);
        assertEquals(2, watcher.sent.size());
        assertInstanceOf(WiredVariableFxConfigsComposer.class, watcher.sent.getFirst());
        assertInstanceOf(WiredVariableFxStatusComposer.class, watcher.sent.get(1));
        assertTrue(holder.sent.isEmpty());

        watcher.sent.clear();
        watcher.openRoom(102);
        service.flush(fixture.room);
        assertEquals(1, watcher.sentOf(WiredVariableFxConfigsComposer.class).size());
        assertEquals(1, watcher.sentOf(WiredVariableFxStatusComposer.class).size());
    }

    @Test
    void aPlayerStillOpeningTheRoomWaitsUntilTheyAreIn() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player holder = fixture.join(1, 100, null, 60);
        WiredVariableFxService service = new WiredVariableFxService(81);
        when(holder.user.getUserInfo().getLoadingRoom()).thenReturn(81);
        service.flush(fixture.room);
        assertTrue(holder.sent.isEmpty());

        when(holder.user.getUserInfo().getLoadingRoom()).thenReturn(0);
        service.flush(fixture.room);
        assertEquals(2, holder.sent.size());
    }

    @Test
    void nothingGoesOutWhileNothingChangesAndAChangeGoesOutOnce() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player holder = fixture.join(1, 100, null, 60);
        WiredVariableFxService service = new WiredVariableFxService(81);
        service.flush(fixture.room);
        holder.sent.clear();

        service.flush(fixture.room);
        assertTrue(holder.sent.isEmpty());

        when(fixture.userVariables.getCurrentValue(1, DEFINITION_ID)).thenReturn(59);
        service.flush(fixture.room);
        assertEquals(1, holder.sentOf(WiredVariableFxStatusComposer.class).size());
        assertTrue(holder.sentOf(WiredVariableFxConfigsComposer.class).isEmpty());
    }

    @Test
    void aHolderWhoLosesTheVariableIsRemovedFromEveryViewer() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player holder = fixture.join(1, 100, null, 60);
        Player watcher = fixture.join(2, 101, null, null);
        WiredVariableFxService service = new WiredVariableFxService(81);
        service.flush(fixture.room);
        holder.sent.clear();
        watcher.sent.clear();

        when(fixture.userVariables.hasVariable(1, DEFINITION_ID)).thenReturn(false);
        service.flush(fixture.room);

        assertEquals(
                1, holder.sentOf(WiredVariableFxStatusRemovedComposer.class).size());
        assertEquals(
                1, watcher.sentOf(WiredVariableFxStatusRemovedComposer.class).size());
    }

    @Test
    void onlyTheHolderSeesAnOnlyUserFx() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_ONLY_USER);
        Player holder = fixture.join(1, 100, null, 60);
        Player watcher = fixture.join(2, 101, null, null);
        WiredVariableFxService service = new WiredVariableFxService(81);

        service.flush(fixture.room);

        assertEquals(1, holder.sentOf(WiredVariableFxStatusComposer.class).size());
        assertTrue(watcher.sentOf(WiredVariableFxStatusComposer.class).isEmpty());
        // The config still goes to everyone: it is harmless without statuses and saves a resync later.
        assertEquals(1, watcher.sentOf(WiredVariableFxConfigsComposer.class).size());
    }

    @Test
    void aTeamFxIsSeenByTeamMatesAndTheHolder() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_GAME_TEAM);
        Player holder = fixture.join(1, 100, GameTeamColors.RED, 60);
        Player mate = fixture.join(2, 101, GameTeamColors.RED, null);
        Player rival = fixture.join(3, 102, GameTeamColors.BLUE, null);
        Player spectator = fixture.join(4, 103, null, null);
        WiredVariableFxService service = new WiredVariableFxService(81);

        service.flush(fixture.room);

        assertEquals(1, holder.sentOf(WiredVariableFxStatusComposer.class).size());
        assertEquals(1, mate.sentOf(WiredVariableFxStatusComposer.class).size());
        assertTrue(rival.sentOf(WiredVariableFxStatusComposer.class).isEmpty());
        assertTrue(spectator.sentOf(WiredVariableFxStatusComposer.class).isEmpty());
    }

    @Test
    void anImportedHasVariableAudienceIsReadThroughTheImportingRoomsReference() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player member = fixture.join(1, 100, null, 60);
        fixture.join(2, 101, null, 60);
        WiredExtraVariableFxHealthPoints imported = new WiredExtraVariableFxHealthPoints(8, 1, base(), "", 0, 0);
        imported.saveData(
                new WiredSettings(
                        new int[] {
                            WiredExtraVariableFx.SOURCE_USER,
                            WiredExtraVariableFx.VISIBILITY_HAS_VARIABLE,
                            0,
                            3000,
                            0,
                            -1,
                            2,
                            0,
                            0,
                            100,
                            0,
                            0,
                            0,
                            0,
                            0,
                            0
                        },
                        "\t\tcustom:300\t",
                        new int[0],
                        0),
                null);
        // The source room's audience variable 300 is reference 950 here; only the member holds it.
        when(fixture.userVariables.hasVariable(1, 950)).thenReturn(true);

        assertEquals(
                Set.of(),
                WiredVariableFxService.audienceOf(fixture.room, imported, IntUnaryOperator.identity(), fixture.users),
                "the source room's id names nothing here");
        assertEquals(
                Set.of(member.userId),
                WiredVariableFxService.audienceOf(fixture.room, imported, id -> id == 300 ? 950 : id, fixture.users));
    }

    @Test
    void aViewerWhoLeavesAndReturnsIsSyncedFromScratch() throws Exception {
        Fixture fixture = new Fixture(WiredExtraVariableFx.VISIBILITY_EVERYONE);
        Player holder = fixture.join(1, 100, null, 60);
        WiredVariableFxService service = new WiredVariableFxService(81);
        service.flush(fixture.room);

        fixture.users.clear();
        service.flush(fixture.room);
        fixture.users.add(holder.user);
        holder.sent.clear();

        service.flush(fixture.room);

        assertEquals(1, holder.sentOf(WiredVariableFxConfigsComposer.class).size());
        assertEquals(1, holder.sentOf(WiredVariableFxStatusComposer.class).size());
        assertTrue(holder.sentOf(WiredVariableFxStatusRemovedComposer.class).isEmpty());
    }
}
