package polaris.hotel.navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import polaris.hotel.navigation.NavigatorTextSearch.Field;
import polaris.hotel.navigation.NavigatorTextSearch.Query;
import polaris.hotel.navigation.NavigatorTextSearch.RoomText;
import polaris.hotel.navigation.NavigatorTextSearch.Statement;

class NavigatorTextSearchTest {
    @Test
    void aKnownPrefixPicksWhatTheTextIsLookedForIn() {
        assertEquals(new Query(Field.ANYTHING, "OctaneUser"), NavigatorTextSearch.parse("  OctaneUser "));
        assertEquals(new Query(Field.ROOM_NAME, "lab"), NavigatorTextSearch.parse("roomname:lab"));
        assertEquals(new Query(Field.OWNER, "OctaneUser"), NavigatorTextSearch.parse("OWNER: OctaneUser"));
        assertEquals(new Query(Field.TAG, "wired"), NavigatorTextSearch.parse("tag:wired"));
        assertEquals(new Query(Field.GROUP, "GF1 lab"), NavigatorTextSearch.parse("group:GF1 lab"));
        assertEquals(new Query(Field.DESCRIPTION, "cosy"), NavigatorTextSearch.parse("desc:cosy"));
        assertEquals(new Query(Field.PROMOTION, "party"), NavigatorTextSearch.parse("promo:party"));
    }

    @Test
    void anotherPrefixIsPartOfTheText() {
        assertEquals(new Query(Field.ANYTHING, "Casino: VIP"), NavigatorTextSearch.parse("Casino: VIP"));
        assertEquals(new Query(Field.ANYTHING, ""), NavigatorTextSearch.parse(null));
    }

    @Test
    void aPrefixWithoutTextLooksForNothing() {
        assertTrue(NavigatorTextSearch.parse("owner:").isBlank());
        assertTrue(NavigatorTextSearch.parse("roomname:   ").isBlank());
        assertFalse(NavigatorTextSearch.parse("owner:a").isBlank());
    }

    @Test
    void anOwnerIsTheWholeUserName() {
        Statement statement = NavigatorTextSearch.statement(new Query(Field.OWNER, "OctaneUser"), false, -1, 13);

        assertEquals(
                "SELECT rooms.* FROM rooms WHERE (rooms.owner_id = (SELECT users.id FROM users WHERE users.username = ? LIMIT 1))"
                        + " AND rooms.state <> 'invisible' ORDER BY rooms.users DESC, rooms.id ASC LIMIT ?",
                statement.sql());
        assertEquals(List.of("OctaneUser", 13), statement.parameters());
    }

    @Test
    void aRoomNameAndAGroupNameMatchWhereAWordStarts() {
        Statement name = NavigatorTextSearch.statement(new Query(Field.ROOM_NAME, "lab"), false, -1, 13);
        Statement group = NavigatorTextSearch.statement(new Query(Field.GROUP, "lab"), false, -1, 13);

        assertTrue(name.sql().contains("(rooms.name REGEXP ?)"));
        assertTrue(group.sql().contains("guilds.id = rooms.guild_id AND guilds.name REGEXP ?"));
        assertEquals(List.of("(?i)(^|[^[:alnum:]])lab", 13), name.parameters());
        assertEquals(name.parameters(), group.parameters());

        assertTrue(wordStartFinds("lab", "Wired lab"));
        assertTrue(wordStartFinds("LAB", "GF1 group lab"));
        assertTrue(wordStartFinds("wired", "[Wired Games] P3"));
        assertTrue(wordStartFinds("[wired", "[Wired Games] P3"));
        assertTrue(wordStartFinds("OctaneUser", "OctaneUser2's room"));
        assertFalse(wordStartFinds("lab", "Collaboration hub"));
        assertFalse(wordStartFinds("laboration", "Collaboration hub"));
    }

    @Test
    void aCharacterOfAPatternIsOnlyItself() {
        assertEquals("(?i)(^|[^[:alnum:]])\\(a\\.b\\%\\ \\\\é", NavigatorTextSearch.wordStart("(a.b% \\é"));
        assertFalse(wordStartFinds("(", "Wired lab"));
        assertFalse(wordStartFinds(".", "Wired lab"));
        assertTrue(wordStartFinds("a.b", "a.b"));
        assertFalse(wordStartFinds("a.b", "axb"));
        assertEquals("%;50\\%\\_off\\\\;%", NavigatorTextSearch.wholeTag("50%_off\\"));
        assertEquals("%100\\%%", NavigatorTextSearch.anywhere("100%"));
    }

    @Test
    void aTagIsTheWholeTagWhereverItStands() {
        Statement statement = NavigatorTextSearch.statement(new Query(Field.TAG, "wired"), false, -1, 13);

        assertTrue(statement.sql().contains("(CONCAT(';', rooms.tags, ';') LIKE ?)"));
        assertEquals(List.of("%;wired;%", 13), statement.parameters());
    }

    @Test
    void descriptionsAndPromotionsMatchAnywhere() {
        Statement description = NavigatorTextSearch.statement(new Query(Field.DESCRIPTION, "cosy"), false, -1, 13);
        Statement promotion = NavigatorTextSearch.statement(new Query(Field.PROMOTION, "party"), false, -1, 13);

        assertTrue(description.sql().contains("(rooms.description LIKE ?)"));
        assertEquals(List.of("%cosy%", 13), description.parameters());
        assertTrue(promotion.sql().contains("room_promotions.room_id = rooms.id"));
        assertTrue(promotion.sql().contains("room_promotions.end_timestamp >= UNIX_TIMESTAMP()"));
        assertEquals(List.of("%party%", 13), promotion.parameters());
    }

    @Test
    void withoutAPrefixTheOwnersRoomsComeFirstThenTheBusiest() {
        Statement statement = NavigatorTextSearch.statement(new Query(Field.ANYTHING, "OctaneUser"), false, -1, 36);
        String owner = "rooms.owner_id = (SELECT users.id FROM users WHERE users.username = ? LIMIT 1)";

        assertEquals(
                "SELECT rooms.* FROM rooms WHERE (" + owner
                        + " OR rooms.name REGEXP ? OR CONCAT(';', rooms.tags, ';') LIKE ?)"
                        + " AND rooms.state <> 'invisible' ORDER BY (" + owner
                        + ") DESC, rooms.users DESC, rooms.id ASC LIMIT ?",
                statement.sql());
        assertEquals(
                List.of("OctaneUser", "(?i)(^|[^[:alnum:]])OctaneUser", "%;OctaneUser;%", "OctaneUser", 36),
                statement.parameters());
    }

    @Test
    void staffAlsoFindInvisibleRoomsAndACategoryNarrowsTheSearch() {
        Statement staff = NavigatorTextSearch.statement(new Query(Field.TAG, "wired"), true, -1, 13);
        Statement category = NavigatorTextSearch.statement(new Query(Field.TAG, "wired"), false, 7, 0);

        assertFalse(staff.sql().contains("invisible"));
        assertTrue(category.sql().contains(" AND rooms.state <> 'invisible' AND rooms.category = ? ORDER BY "));
        assertEquals(List.of("%;wired;%", 7, 1), category.parameters());
    }

    /** The database reads the pattern as PCRE; Java spells the POSIX class another way. */
    private static boolean wordStartFinds(String text, String name) {
        return Pattern.compile(NavigatorTextSearch.wordStart(text).replace("[:alnum:]", "\\p{Alnum}"))
                .matcher(name)
                .find();
    }

    private static RoomText room() {
        return new RoomText(
                "OctaneUser",
                "[Wired] Lab-test (v2.0)",
                "wired;50%_off;fun",
                "GF1 Builders",
                "A cosy place",
                "Big Party");
    }

    private static boolean finds(String text) {
        return NavigatorTextSearch.matches(NavigatorTextSearch.parse(text), room());
    }

    @Test
    void aTabSearchFindsARoomByTheRulesOfTheDatabaseSearch() {
        assertTrue(finds("octaneuser"));
        assertFalse(finds("object"));
        assertTrue(finds("owner:OCTANEUSER"));
        assertFalse(finds("owner:Objec"));

        assertTrue(finds("wired"));
        assertTrue(finds("lab"));
        assertTrue(finds("roomname:test"));
        assertTrue(finds("roomname:(v2.0"));
        assertFalse(finds("roomname:ired"));
        assertFalse(finds("roomname:v2x0"));

        assertTrue(finds("tag:50%_off"));
        assertTrue(finds("FUN"));
        assertFalse(finds("tag:50"));
        assertFalse(finds("tag:wired;fun"));

        assertTrue(finds("group:builders"));
        assertFalse(finds("group:uilders"));
        assertFalse(finds("builders"), "a search without a prefix does not look at group names");

        assertTrue(finds("desc:COSY"));
        assertFalse(finds("cosy"));
        assertTrue(finds("promo:party"));
        assertFalse(finds("promo:quiz"));
    }

    @Test
    void aTabSearchWithoutTextFindsNothingAndMissingTextsNeverMatch() {
        assertFalse(finds("owner:"));
        assertFalse(finds("   "));

        RoomText bare = new RoomText(null, null, null, null, null, null);
        for (String text : List.of("x", "owner:x", "roomname:x", "tag:x", "group:x", "desc:x", "promo:x")) {
            assertFalse(NavigatorTextSearch.matches(NavigatorTextSearch.parse(text), bare), text);
        }
    }

    @Test
    void theNamedOwnersRoomsComeFirstOnlyWhenTheOwnerIsSearched() {
        assertTrue(NavigatorTextSearch.isOwner(NavigatorTextSearch.parse("octaneuser"), room()));
        assertTrue(NavigatorTextSearch.isOwner(NavigatorTextSearch.parse("owner:OctaneUser"), room()));
        assertFalse(NavigatorTextSearch.isOwner(NavigatorTextSearch.parse("roomname:OctaneUser"), room()));
        assertFalse(NavigatorTextSearch.isOwner(NavigatorTextSearch.parse("lab"), room()));
    }
}
