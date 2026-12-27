package polaris.hotel.achievements.resolution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionAchievementResolution;
import polaris.hotel.rooms.Room;
import polaris.messages.ServerMessage;

class ResolutionStatueTest {
    private static final int ITEM = 100;
    private static final int OWNER = 7;
    private static final int NOW = (int) Instant.now().getEpochSecond();

    private final AchievementResolutionManager manager = mock(AchievementResolutionManager.class);
    private final Room room = mock(Room.class);
    private MockedStatic<AchievementResolutionManager> managers;

    @BeforeEach
    void manager() {
        managers = mockStatic(AchievementResolutionManager.class);
        managers.when(AchievementResolutionManager::getInstance).thenReturn(manager);
    }

    @AfterEach
    void close() {
        managers.close();
    }

    private static InteractionAchievementResolution statue(String extradata) {
        return new InteractionAchievementResolution(ITEM, OWNER, mock(Item.class), extradata, 0, 0);
    }

    private static AchievementResolution promise(int endsAt, int completedAt) {
        return new AchievementResolution(ITEM, OWNER, 3, 2, "ACH_Test2", NOW - 1000, endsAt, completedAt);
    }

    /** The four strings the client reads: state, badge, owner, date. */
    private static List<String> shown(InteractionAchievementResolution statue) {
        ServerMessage message = new ServerMessage(1);
        statue.serializeExtradata(message);
        ByteBuf body = message.get();
        body.skipBytes(6);
        assertEquals(2, body.readInt());
        assertEquals(4, body.readInt());
        List<String> strings = new ArrayList<>();
        for (int index = 0; index < 4; index++) {
            byte[] bytes = new byte[body.readShort()];
            body.readBytes(bytes);
            strings.add(new String(bytes, StandardCharsets.UTF_8));
        }
        return strings;
    }

    @Test
    void aStatueFromBeforeIsOneWithoutAPromise() {
        for (String extradata : new String[] {"", "0", "1"}) {
            assertEquals(List.of("0", "ACH_0", "", ""), shown(statue(extradata)));
        }
    }

    @Test
    void thePromiseAndItsCompletionStandOnTheStatue() {
        InteractionAchievementResolution statue = statue("0");

        statue.show(room, promise(NOW + 500, 0), "ann", NOW);
        assertEquals(List.of("1", "ACH_Test2", "ann"), shown(statue).subList(0, 3));

        statue.show(room, promise(NOW + 500, NOW), "ann", NOW);
        List<String> engraved = shown(statue);
        assertEquals(List.of("2", "ACH_Test2", "ann"), engraved.subList(0, 3));
        assertEquals(
                ResolutionStatueData.of(promise(NOW + 500, NOW), "ann", NOW).date(), engraved.get(3));

        statue.show(room, promise(NOW + 500, NOW), "ann", NOW);
        verify(room, times(2)).updateItem(statue);
    }

    @Test
    void aResetStatueStandsWithoutAPromiseAgain() {
        InteractionAchievementResolution statue = statue("0");
        statue.show(room, promise(NOW + 500, 0), "ann", NOW);
        statue.show(room, null, null, 0);

        assertEquals("0", shown(statue).getFirst());
    }

    @Test
    void aPromiseWhoseTimeRanOutShowsAsFailedWithoutAClick() {
        InteractionAchievementResolution statue = statue("0");
        statue.show(room, promise(NOW - 1, 0), "ann", NOW - 10);

        assertEquals("3", shown(statue).getFirst());
        statue.cycle(room);
        statue.cycle(room);
        verify(room, times(2)).updateItem(statue);
    }

    @Test
    void anotherOwnerGetsAStatueWithoutThePromise() {
        InteractionAchievementResolution statue = statue("0");
        statue.show(room, promise(NOW + 500, 0), "ann", NOW);

        statue.setUserId(OWNER);
        verify(manager, never()).clear(anyInt());

        statue.setUserId(8);
        verify(manager).clear(ITEM);
        assertEquals("0", shown(statue).getFirst());
    }

    @Test
    void anAchievedStatueKeepsItsEngravingWithAnotherOwner() {
        InteractionAchievementResolution statue = statue("0");
        statue.show(room, promise(NOW + 500, NOW), "ann", NOW);
        statue.setUserId(8);

        assertEquals(List.of("2", "ACH_Test2", "ann"), shown(statue).subList(0, 3));
        verify(manager).clear(ITEM);
    }

    @Test
    void aDeletedStatueTakesItsPromiseAlong() {
        statue("0").needsDelete(true);

        verify(manager).clear(ITEM);
    }

    @Test
    void aClickDoesNotStepThroughTheStates() throws Exception {
        InteractionAchievementResolution statue = statue("0");
        statue.onClick(null, room, new Object[] {0});

        assertEquals("0", statue.getExtradata());
        verify(room, never()).updateItemState(any());
    }

    @Test
    void theStoredDataReadsBackAsItWasWritten() {
        ResolutionStatueData data = ResolutionStatueData.of(promise(NOW + 500, 0), "ann", NOW);

        assertEquals(data, ResolutionStatueData.parse(data.serialize()));
        assertSame(data, data.at(NOW));
        assertEquals(ResolutionStatueData.FAILED, data.at(NOW + 500).state());
        assertEquals(ResolutionStatueData.NONE, ResolutionStatueData.parse("x\ty\tz\tq\tw"));
    }
}
