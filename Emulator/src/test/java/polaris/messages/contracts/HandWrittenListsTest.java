package polaris.messages.contracts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class HandWrittenListsTest {
    private static final PacketContractContext FROM_SERVER =
            new PacketContractContext("LIST_FIXTURE", "server_to_client", "Fixture.java");

    @Test
    void theExtractorKeepsTheNumberAnAppendSpellsOut() throws Exception {
        ExtractionResult result = new JavaPacketSignatureExtractor()
                .extract(
                        Path.of("src", "test", "resources", "packet-contracts", "java", "ListOutgoingFixture.java"),
                        JavaPacketSide.OUTGOING,
                        "handWritten");

        assertFalse(result.unsupportedReason().isPresent());
        assertEquals(
                Arrays.asList(null, 2, null, null, 0),
                result.fields().stream()
                        .map(field -> ((ScalarSchema) field).literal())
                        .toList());
    }

    @Test
    void aCountAndThatManyItemsIsTheListTheClientReads() {
        // QUESTION_ANSWERED: the two answers are written one after the other, with no loop.
        List<WireSchema> read = List.of(integer(), list(string(), integer()), bool());
        List<WireSchema> written = List.of(integer(), count(2), string(), integer(), string(), integer(), bool());

        assertEquals(List.of(integer(), list(string(), integer()), bool()), HandWrittenLists.rolled(read, written));
    }

    @Test
    void aCountOfZeroIsAnEmptyListOfTheItemsTheClientReads() {
        // USER_CHANGE_NAME: no suggested names, so nothing written says what a name looks like.
        List<WireSchema> read = List.of(integer(), string(), list(string()));
        List<WireSchema> written = List.of(integer(), string(), count(0));

        assertEquals(List.of(integer(), string(), list(string())), HandWrittenLists.rolled(read, written));
    }

    @Test
    void aListInsideAnItemIsRolledToo() {
        ListSchema searches = list(integer(), string(), string(), string());
        List<WireSchema> read = List.of(list(string(), searches));
        // NAVIGATOR_METADATA: four contexts, each with an empty list of saved searches.
        List<WireSchema> byHand =
                List.of(count(4), string(), count(0), string(), count(0), string(), count(0), string(), count(0));
        List<WireSchema> inALoop = List.of(list(string(), count(0)));

        assertEquals(read, HandWrittenLists.rolled(read, byHand));
        assertEquals(read, HandWrittenLists.rolled(read, inALoop));
    }

    @Test
    void whatIsNotACountAndItsItemsIsLeftAsItIs() {
        List<WireSchema> names = List.of(list(string()));
        List<WireSchema> pairs = List.of(list(string(), integer()));
        List<WireSchema> countFromTheData = List.of(integer(), string());
        List<WireSchema> fewerItemsThanTheCount = List.of(count(3), string(), string());
        List<WireSchema> itemsWrittenDifferently = List.of(count(2), string(), integer(), string(), string());
        List<WireSchema> countOfAnotherWidth = List.of(new ScalarSchema("short", "", 1), string());
        List<WireSchema> noListOnTheClient = List.of(count(1), string());

        assertEquals(countFromTheData, HandWrittenLists.rolled(names, countFromTheData));
        assertEquals(fewerItemsThanTheCount, HandWrittenLists.rolled(names, fewerItemsThanTheCount));
        assertEquals(itemsWrittenDifferently, HandWrittenLists.rolled(pairs, itemsWrittenDifferently));
        assertEquals(countOfAnotherWidth, HandWrittenLists.rolled(names, countOfAnotherWidth));
        assertEquals(noListOnTheClient, HandWrittenLists.rolled(List.of(integer(), string()), noListOnTheClient));
    }

    @Test
    void theVerifierComparesAHandWrittenListWithTheOneTheClientReads() {
        List<WireSchema> read = List.of(integer(), list(string(), integer()));
        List<WireSchema> twoPairs = List.of(integer(), count(2), string(), integer(), string(), integer());

        PacketContractVerifier.verify(read, twoPairs, FROM_SERVER);
        PacketContractVerifier.verify(read, List.of(integer(), count(0)), FROM_SERVER);

        // The items are still compared: two strings are not the string and the number the client reads.
        IllegalArgumentException wrongItem = assertThrows(
                IllegalArgumentException.class,
                () -> PacketContractVerifier.verify(
                        read, List.of(integer(), count(2), string(), string(), string(), string()), FROM_SERVER));
        assertTrue(wrongItem.getMessage().contains("list.item[1]"), wrongItem.getMessage());
        assertTrue(wrongItem.getMessage().contains("expected int but observed string"), wrongItem.getMessage());

        IllegalArgumentException tooFew = assertThrows(
                IllegalArgumentException.class,
                () -> PacketContractVerifier.verify(
                        read, List.of(integer(), count(2), string(), integer()), FROM_SERVER));
        assertTrue(tooFew.getMessage().contains("expected 2 fields but observed 4"), tooFew.getMessage());
        IllegalArgumentException tooMany = assertThrows(
                IllegalArgumentException.class,
                () -> PacketContractVerifier.verify(
                        read, List.of(integer(), count(1), string(), integer(), string(), integer()), FROM_SERVER));
        assertTrue(tooMany.getMessage().contains("expected 2 fields but observed 4"), tooMany.getMessage());
        // What the client sends is read by the server field by field: a number there is a number.
        IllegalArgumentException fromClient = assertThrows(
                IllegalArgumentException.class,
                () -> PacketContractVerifier.verify(
                        read, twoPairs, new PacketContractContext("LIST_FIXTURE", "client_to_server", "Fixture.java")));
        assertTrue(fromClient.getMessage().contains("expected 2 fields but observed 6"), fromClient.getMessage());
    }

    @Test
    void theVerifierFindsAHandWrittenListBeforeAndInsideABlockTheServerAlwaysSends() {
        // GROUP_CREATE_OPTIONS: rows of three numbers, written by hand after the fields an older client stops at.
        PacketContractVerifier.verify(
                List.of(
                        integer(),
                        new OptionalSchema("bytesAvailable", List.of(list(integer(), integer(), integer())))),
                List.of(integer(), count(2), integer(), integer(), integer(), integer(), integer(), integer()),
                FROM_SERVER);
        // UNIT_CHAT: an empty list of links in the middle, and a last number the client reads when it is there.
        PacketContractVerifier.verify(
                List.of(integer(), list(string()), string(), new OptionalSchema("bytesAvailable", List.of(integer()))),
                List.of(integer(), count(0), string(), integer()),
                FROM_SERVER);
    }

    private static ScalarSchema integer() {
        return new ScalarSchema("int", "");
    }

    private static ScalarSchema string() {
        return new ScalarSchema("string", "");
    }

    private static ScalarSchema bool() {
        return new ScalarSchema("boolean", "");
    }

    /** An int the source spells out, as in {@code appendInt(2)}. */
    private static ScalarSchema count(int number) {
        return new ScalarSchema("int", "", number);
    }

    private static ListSchema list(WireSchema... item) {
        return new ListSchema("int", List.of(item));
    }
}
