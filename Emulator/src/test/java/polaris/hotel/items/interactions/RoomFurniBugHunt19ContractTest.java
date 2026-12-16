package polaris.hotel.items.interactions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Dispensers, rink tiles, slopes and dice that broke or could be farmed. */
class RoomFurniBugHunt19ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void aPlayersClickOnADispenserDoesNotFlipItsState() throws Exception {
        for (String file : new String[] {
            "hotel/items/interactions/InteractionHanditem.java", "hotel/items/interactions/InteractionEffectGiver.java"
        }) {
            String source = source(file);
            assertTrue(source.contains("super.onClick(client, room, new Object[0]);"), file);
            assertTrue(source.contains("objects[1] instanceof WiredEffectType"), file);
            assertFalse(source.contains("super.onClick(client, room, objects); if (RoomLayout"), file);
        }
    }

    @Test
    void slopesAndHanditemTilesFireTheWalkOnTrigger() throws Exception {
        assertTrue(source("hotel/items/interactions/InteractionSnowboardSlope.java")
                .contains("super.onWalkOn(roomUnit, room, objects); room.giveEffect(roomUnit, 97, -1);"));
        assertTrue(source("hotel/items/interactions/InteractionHanditemTile.java")
                .contains("super.onWalkOn(roomUnit, room, objects); InteractionHanditemTile instance"));
    }

    @Test
    void closingADiceRespectsTheRoomsDiceSwitch() throws Exception {
        String close = source("messages/incoming/rooms/items/CloseDiceEvent.java");
        int roomCheck = close.indexOf("if (room == null) return;");
        int diceSwitch = close.indexOf("if (RoomDiceDisableSupport.isActive(room)) return;");
        assertTrue(roomCheck > 0 && diceSwitch > roomCheck);
    }

    @Test
    void rinkPlacementCountsTheRoomsTilesForItsOwner() throws Exception {
        String[][] fields = {
            {"hotel/items/interactions/games/tag/icetag/InteractionIceTagField.java", "InteractionIceTagField"},
            {
                "hotel/items/interactions/games/tag/rollerskate/InteractionRollerskateField.java",
                "InteractionRollerskateField"
            },
            {"hotel/items/interactions/games/tag/bunnyrun/InteractionBunnyrunField.java", "InteractionBunnyrunField"},
        };
        for (String[] field : fields) {
            String source = source(field[0]);
            assertTrue(
                    source.contains("AchievementManager.progressCountAchievement( room.getOwnerId(), achievement, "
                            + "room.getRoomSpecialTypes() .getItemsOfType(" + field[1] + ".class) .size());"),
                    field[0]);
            assertFalse(source.contains("getUserManager().getUser(this.getUserId())"), field[0]);
        }
    }

    @Test
    void rinkTimeIsCarriedAcrossTiles() throws Exception {
        for (String file : new String[] {
            "hotel/items/interactions/games/tag/icetag/InteractionIceTagField.java",
            "hotel/items/interactions/games/tag/rollerskate/InteractionRollerskateField.java"
        }) {
            String source = source(file);
            assertTrue(source.contains("private static final TagFieldTime SKATE_TIME = new TagFieldTime();"), file);
            assertTrue(source.contains("SKATE_TIME.addSeconds("), file);
            assertFalse(source.contains(") / 60);"), file);
        }
    }
}
