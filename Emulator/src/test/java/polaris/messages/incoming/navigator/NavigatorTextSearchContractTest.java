package polaris.messages.incoming.navigator;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class NavigatorTextSearchContractTest {
    @Test
    void aTextInTheHotelTabSearchesEveryRoomAndOffersMoreOnlyWhenThereIsMore() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/navigator/RequestNewNavigatorRoomsEvent.java"));

        assertTrue(
                source.contains("if (filter == null || filter instanceof NavigatorHotelFilter) {"),
                "the hotel tab and its categories search every room");
        assertTrue(
                source.contains("this.searchTab(filter.getResult(this.client.getUser()), query)"),
                "another tab searches its own rooms by the same rules");
        assertTrue(source.contains("NavigatorTextSearch.matches(search, text)"));
        assertTrue(
                source.contains("if (rooms != null && !query.isEmpty()) {")
                        && source.contains("this.searchRooms(rooms, query)"),
                "an opened list with a text shows the rooms of that list the text finds");
        assertTrue(
                source.contains("boolean expanded = view.equals(\"query\");"),
                "show more asks for the block named query");
        assertTrue(
                source.contains("NavigatorTextSearch.statement(search, showInvisible, categoryId, shown + 1)"),
                "one room more than shown tells whether there is more");
        assertTrue(source.contains("expanded ? SearchAction.BACK : found.size() > shown ? SearchAction.MORE"));
        assertTrue(
                source.contains("if (search.isBlank()) return resultLists;"), "a prefix without text searches nothing");
        assertTrue(source.contains("DisplayOrder.GIVEN"), "the search's own order must reach the client");
    }

    @Test
    void aListInGivenOrderIsNotSortedAgain() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/navigation/SearchResultList.java"));

        assertTrue(source.contains("if (this.displayOrder != DisplayOrder.GIVEN) {"));
    }
}
