package polaris.hotel.items.interactions.wired.effects;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredMoveCarryHelper;

/** The chase only sees users on a clear line, and never one standing on the furni itself. */
class WiredEffectMoveFurniTowardsSightTest {
    private final RoomTile[] row = new RoomTile[5];
    private final Room room = mock(Room.class);
    private final RoomLayout layout = mock(RoomLayout.class);
    private final UserItem furni = mock(UserItem.class);
    private final Item base = mock(Item.class);
    private final WiredEffectMoveFurniTowards box = new WiredEffectMoveFurniTowards(1, 1, mock(Item.class), "", 0, 0);
    private MockedStatic<WiredMoveCarryHelper> carry;

    @BeforeEach
    void setUp() {
        this.carry = mockStatic(WiredMoveCarryHelper.class);
        for (int x = 0; x < this.row.length; x++) this.row[x] = mock(RoomTile.class);
        when(this.layout.getTile(anyShort(), anyShort())).thenAnswer(call -> this.row[call.<Short>getArgument(0)]);
        when(this.layout.getTileInFront(any(RoomTile.class), anyInt())).thenAnswer(call -> {
            int next = java.util.Arrays.asList(this.row).indexOf(call.<RoomTile>getArgument(0)) + 1;
            return next < this.row.length ? this.row[next] : null;
        });
        when(this.furni.getBaseItem()).thenReturn(this.base);
        when(this.base.getWidth()).thenReturn(1);
        when(this.base.getLength()).thenReturn(1);
        when(this.room.furnitureFitsAtWithPhysics(any(), any(), anyInt(), anyBoolean(), any()))
                .thenReturn(FurnitureMovementError.NONE);
    }

    @AfterEach
    void tearDown() {
        this.carry.close();
    }

    private boolean sees(int between) {
        return this.box.isInSight(this.room, this.furni, this.layout, 0, 0, RoomUserRotation.EAST, between, null);
    }

    @Test
    void aFurniInBetweenHidesTheUser() {
        assertTrue(this.sees(2));
        when(this.room.furnitureFitsAtWithPhysics(eq(this.row[2]), any(), anyInt(), anyBoolean(), any()))
                .thenReturn(FurnitureMovementError.CANT_STACK);
        assertTrue(this.sees(0), "right next to it");
        assertTrue(this.sees(1), "the tile itself is not in between");
        assertFalse(this.sees(2));
    }

    @Test
    void aBigFurniLooksPastItsOwnTiles() {
        when(this.base.getWidth()).thenReturn(2);
        ObjectOpenHashSet<RoomTile> own = new ObjectOpenHashSet<>();
        own.add(this.row[0]);
        own.add(this.row[1]);
        when(this.layout.getTilesAt(any(), anyInt(), anyInt(), anyInt())).thenReturn(own);
        assertFalse(this.sees(0), "that user stands on the furni");
        assertTrue(this.sees(1));
    }
}
