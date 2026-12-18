package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Wired text through the word filter, the show-message bubble, rights after a room or group changes, pet food. */
class BugHunt24ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");
    private static final String EFFECTS = "hotel/items/interactions/wired/effects/";
    private static final String EXTRA = "hotel/items/interactions/wired/extra/";

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void theShowMessageBoxJudgesAnyChatBubbleItWasNotOffered() throws Exception {
        assertTrue(source(EFFECTS + "WiredEffectWhisper.java")
                .contains("if (this.bubbleStyle < 200 && this.bubbleStyle != RoomChatMessageBubbles.WIRED.getType()) {"
                        + " this.bubbleStyle = WiredEffectMakeUserSay.allowedBubble(this.bubbleStyle,"
                        + " gameClient.getUser()); }"));
    }

    @Test
    void textsThatMessagesPullInAreFilteredOnSave() throws Exception {
        assertTrue(source(EXTRA + "WiredExtraTextOutputGlobal.java")
                .contains("this.value = WiredExtraTextFilter.filter(normalizeValue(parts[1]), gameClient);"));
        assertTrue(source(EXTRA + "WiredExtraVariableTextConnector.java")
                .contains("mappingsText = WiredExtraTextFilter.filter(storedMappingsText(mappingsText), gameClient);"));
        assertTrue(source(EXTRA + "WiredExtraVariableLeaderboard.java")
                .contains("wire = filteredTexts(wire, gameClient);"));
    }

    @Test
    void everyBoxThatWhispersFiltersItsText() throws Exception {
        for (String box : new String[] {
            "WiredEffectKickUser.java", "WiredEffectSit.java", "WiredEffectLay.java", "WiredEffectMakeFastWalk.java"
        }) {
            assertTrue(source(EFFECTS + box).contains("this.message = WiredEffectUserMessage.filter("), box);
        }
        for (String chest :
                new String[] {"WiredEffectGiveFurniFromChest.java", "WiredEffectGiveCurrencyFromChest.java"}) {
            assertTrue(
                    source(EFFECTS + chest)
                            .contains(
                                    "this.reward.popupText = WiredEffectUserMessage.filter(this.reward.popupText, gameClient);"),
                    chest);
        }
    }

    @Test
    void savingABoxNeverMutesTheBuilder() throws Exception {
        for (String helper :
                new String[] {EXTRA + "WiredExtraTextFilter.java", EFFECTS + "WiredEffectUserMessage.java"}) {
            assertTrue(source(helper).contains("return environment.getWordFilter().filter(text, null);"), helper);
        }
    }

    private static void refreshedAfter(String file, String change) throws Exception {
        String source = source(file);
        int at = source.indexOf(change);

        assertTrue(at > 0, file);
        int refresh = source.indexOf("room.getRightsManager().refreshRightsInRoom();", at);
        // Right after the change (only its comment in between).
        assertTrue(refresh > at && refresh - at < 400, file);
    }

    @Test
    void rightsAreWorkedOutAgainWhenTheOwnerOrGroupGoes() throws Exception {
        refreshedAfter(
                "messages/incoming/housekeeping/HousekeepingTransferRoomOwnershipEvent.java",
                "room.setOwnerName(newOwner.getUsername());");
        refreshedAfter("hotel/guilds/GuildManager.java", "room.setGuild(0);");
    }

    @Test
    void anEmptyPetFoodBowlCannotBeClickedFull() throws Exception {
        assertTrue(source("hotel/items/interactions/pets/InteractionPetFood.java")
                .contains("public void onClick(GameClient client, Room room, Object[] objects) throws Exception {"
                        + " if (!this.hasPortionLeft()) return; super.onClick(client, room, objects); }"));
    }
}
