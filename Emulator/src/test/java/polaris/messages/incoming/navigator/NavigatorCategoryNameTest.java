package polaris.messages.incoming.navigator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomCategory;

/** "Show more" names a category by its caption (the hotel tab) or by its stored name (a search). */
class NavigatorCategoryNameTest {

    @Test
    void bothNamesFindTheCategory() {
        RoomCategory category = mock(RoomCategory.class);
        when(category.getCaption()).thenReturn("${navigator.flatcategory.global.BUILDING}");
        when(category.getCaptionSave()).thenReturn("caption_save_building");

        assertTrue(RequestNewNavigatorRoomsEvent.namesCategory(category, "${navigator.flatcategory.global.BUILDING}"));
        assertTrue(RequestNewNavigatorRoomsEvent.namesCategory(category, "caption_save_building"));
        assertFalse(RequestNewNavigatorRoomsEvent.namesCategory(category, "popular"));
        assertFalse(RequestNewNavigatorRoomsEvent.namesCategory(category, ""));
    }
}
