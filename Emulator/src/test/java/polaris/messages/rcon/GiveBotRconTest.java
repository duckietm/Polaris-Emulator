package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;

class GiveBotRconTest {
    private static final String FIGURE = "hr-100.hd-180-1.ch-210-66.lg-270-82.sh-290-80";

    private static GiveBot.GiveBotJSON payload() {
        GiveBot.GiveBotJSON json = new GiveBot.GiveBotJSON();
        json.user_id = 1;
        json.figure = FIGURE;
        return json;
    }

    @Test
    void givesAGenericBotWithOnlyUserAndFigure() {
        GiveBot.GiveBotJSON json = payload();

        assertNull(GiveBot.check(json));
        assertEquals("generic", GiveBot.typeOrDefault(json.type));
        assertEquals("generic", GiveBot.typeOrDefault(" "));
    }

    @Test
    void acceptsTheShopBotTypesButNotFrank() {
        GiveBot.GiveBotJSON json = payload();

        for (String type : new String[] {"generic", "bartender", "visitor_log", "Bartender"}) {
            json.type = type;
            assertNull(GiveBot.check(json), type);
        }

        json.type = "frank";
        assertEquals("invalid type", GiveBot.check(json));
        json.type = "weapons_dealer";
        assertEquals("invalid type", GiveBot.check(json));
    }

    @Test
    void refusesABadUserFigureNameMottoOrGender() {
        GiveBot.GiveBotJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveBot.check(json));

        json = payload();
        json.figure = null;
        assertEquals("invalid figure", GiveBot.check(json));
        json.figure = "not a figure";
        assertEquals("invalid figure", GiveBot.check(json));

        json = payload();
        json.name = "a".repeat(16);
        assertEquals("invalid name", GiveBot.check(json));
        json.name = "line\nbreak";
        assertEquals("invalid name", GiveBot.check(json));

        json = payload();
        json.motto = "m".repeat(101);
        assertEquals("invalid motto", GiveBot.check(json));

        json = payload();
        json.gender = "X";
        assertEquals("invalid gender", GiveBot.check(json));
        json.gender = "f";
        assertNull(GiveBot.check(json));
    }

    @Test
    void keepsTheBotInventoryLimitAndReachesAUserWhoLoggedInMeanwhile() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveBot.java"));

        assertTrue(source.contains("owned >= BotManager.MAXIMUM_BOT_INVENTORY_SIZE"));
        assertTrue(source.contains("SELECT COUNT(*) FROM bots WHERE user_id = ? AND room_id = 0"));
        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"));
        assertTrue(source.contains("User online = environment.getUserManager().getUser(userInfo.getId())"));
    }

    @Test
    void reachesOfflineUsersAndTellsTheCms() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveBot.java"));

        assertTrue(
                source.contains("user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id)"),
                "an offline user must be found");
        assertTrue(source.contains("RCONMessage.USER_NOT_FOUND"), "a missing user must use the missing-user status");
        assertTrue(
                source.contains(": countInventoryBots(connection, userInfo.getId())"),
                "an offline user's bots must be counted in the database");
        assertTrue(source.contains("createBot(connection, data, type, userInfo.getId())"), "the bot must be stored");
        assertTrue(source.contains("this.message = online != null ? \"\" : \"offline\";"), "the CMS must see offline");
    }

    @Test
    void countsTheBotsInAnOfflineUsersInventory() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet set = mock(ResultSet.class);
        when(connection.prepareStatement("SELECT COUNT(*) FROM bots WHERE user_id = ? AND room_id = 0"))
                .thenReturn(statement);
        when(statement.executeQuery()).thenReturn(set);
        when(set.next()).thenReturn(true);
        when(set.getInt(1)).thenReturn(4);

        assertEquals(4, GiveBot.countInventoryBots(connection, 7));
        verify(statement).setInt(1, 7);

        when(set.next()).thenReturn(false);
        assertEquals(0, GiveBot.countInventoryBots(connection, 7), "no row counts as no bots");
    }
}
