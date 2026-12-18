package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Rentable space timers, click order of state triggers, love locks, dice rolls and room promotions. */
class BugHunt26ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");
    private static final String INTERACTIONS = "hotel/items/interactions/";
    private static final String SUPER_CLICK = "super.onClick(client, room, objects);";

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    private static String onClickBody(String file) throws Exception {
        String text = source(file);
        int start = text.indexOf("public void onClick(");
        assertTrue(start >= 0, file);
        int open = text.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') depth++;
            if (c == '}' && --depth == 0) return text.substring(open, i + 1);
        }
        throw new AssertionError("unterminated onClick in " + file);
    }

    @Test
    void aStaleRentTimerLeavesAReloadedRoomAlone() throws Exception {
        assertTrue(source(INTERACTIONS + "InteractionRentableSpace.java")
                .contains("if (room == null || room.getUserItem(this.getId()) != this) return;"));
    }

    @Test
    void stateTriggersFireOnlyAfterTheRightsCheckAndTheChange() throws Exception {
        for (String file : new String[] {
            "InteractionMultiHeight.java",
            "InteractionColorWheel.java",
            "InteractionBackgroundToner.java",
            "InteractionMuteArea.java",
            "games/football/scoreboards/InteractionFootballScoreboard.java"
        }) {
            String body = onClickBody(INTERACTIONS + file);
            int call = body.indexOf(SUPER_CLICK);
            assertTrue(call >= 0, file);
            assertEquals(call, body.lastIndexOf(SUPER_CLICK), file + " calls super.onClick once");
            int rights = body.indexOf("hasRights(");
            int firstReturn = body.indexOf("return;");
            int guard = rights >= 0 ? rights : firstReturn;
            assertTrue(guard >= 0 && guard < call, file + " checks rights first");
            int change = body.indexOf("setExtradata(");
            assertTrue(change < call, file + " changes its state first");
        }
    }

    @Test
    void aLoveLockWithoutAPartnerConfirmsNobody() throws Exception {
        String event = source("messages/incoming/rooms/items/lovelock/LoveLockStartConfirmEvent.java");
        int guard = event.indexOf("if (partnerId <= 0) return;");
        assertTrue(guard >= 0);
        assertTrue(guard < event.indexOf("Confirmed = true"));
    }

    @Test
    void oneDiceRollAtATime() throws Exception {
        String dice = source(INTERACTIONS + "InteractionDice.java");
        assertTrue(dice.contains("synchronized String claimRoll()"));
        assertTrue(dice.contains("String previous = this.claimRoll();"));
    }

    @Test
    void twoPromotionBuyersExtendOneEvent() throws Exception {
        String buy = source("messages/incoming/rooms/promotions/BuyRoomPromotionEvent.java");
        int lock = buy.indexOf("synchronized (room.getPromotionManager()) {");
        assertTrue(lock >= 0);
        assertTrue(lock < buy.indexOf("newEvent = !room.isPromoted();"));
        assertTrue(lock < buy.indexOf("room.createPromotion("));
    }

    @Test
    void anExpiredRentalIsNeitherExtendedNorBoughtOut() throws Exception {
        String manager = source("hotel/items/rentable/RentableFurnitureManager.java");
        assertTrue(manager.contains("static boolean stillExpired(UserItem item, int now)"));
        assertTrue(manager.contains("synchronized (item)"));
    }
}
