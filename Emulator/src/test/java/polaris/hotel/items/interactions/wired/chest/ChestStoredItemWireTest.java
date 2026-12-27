package polaris.hotel.items.interactions.wired.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.InventoryCategory;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.pets.InteractionMonsterPlantSeed;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;

/** The official furni category of a stored item, and how a seed's rarity reaches the client. */
class ChestStoredItemWireTest {
    private static Item base(String name, FurnitureType type, Class<? extends UserItem> interaction) {
        Item base = mock(Item.class);
        when(base.getName()).thenReturn(name);
        when(base.getType()).thenReturn(type);
        when(base.getInteractionType()).thenReturn(new ItemInteraction(name, interaction));
        return base;
    }

    private static ChestFurniStoredItem stored(Item base, String extradata) {
        UserItem item = mock(UserItem.class);
        when(item.getId()).thenReturn(50);
        when(item.getBaseItem()).thenReturn(base);
        when(item.getExtradata()).thenReturn(extradata);
        return ChestFurniStoredItem.fromUserItem(item, 1);
    }

    @Test
    void aStoredItemKnowsItsOfficialCategory() {
        assertEquals(
                InventoryCategory.POSTER,
                stored(base("poster", FurnitureType.WALL, InteractionDefault.class), "12").specialType);
        assertEquals(
                InventoryCategory.MONSTERPLANT_SEED,
                stored(base("a_seed", FurnitureType.FLOOR, InteractionMonsterPlantSeed.class), "4").specialType);
        assertEquals(
                InventoryCategory.DEFAULT,
                stored(base("chair_x", FurnitureType.FLOOR, InteractionDefault.class), "0").specialType);
    }

    @Test
    void aSeedTellsItsRarityTheWayTheSeedItselfDoes() {
        ChestFurniStoredItem seed = stored(base("a_seed", FurnitureType.FLOOR, InteractionMonsterPlantSeed.class), "4");
        ServerMessage message = new ServerMessage(1);
        ChestFurniWireUtil.appendStoredItem(message, seed);

        ByteBuf wire = message.get();
        try {
            wire.skipBytes(4 + 2 + 4 + 4 + 8 + 1 + 4 + 2 + 1);
            assertEquals(InventoryCategory.MONSTERPLANT_SEED, wire.readInt());
            assertEquals(1, wire.readInt());
            assertEquals(1, wire.readInt());
            assertEquals("rarity", text(wire));
            assertEquals("3", text(wire));
            assertEquals(4, wire.readableBytes(), "only the floor furni's extra follows");
        } finally {
            wire.release();
        }
    }

    private static String text(ByteBuf wire) {
        return wire.readCharSequence(wire.readShort(), StandardCharsets.UTF_8).toString();
    }
}
