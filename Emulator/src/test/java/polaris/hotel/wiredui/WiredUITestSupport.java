package polaris.hotel.wiredui;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wiredui.InteractionWiredUI;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;

/** A room of mocks with real Wired UI furni and players whose packets land in a log. */
final class WiredUITestSupport {
    private static final AtomicInteger NEXT_ROOM_ID = new AtomicInteger(9_000);

    final int roomId = NEXT_ROOM_ID.getAndIncrement();
    final Room room = mock(Room.class);
    final RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
    final Map<Integer, UserItem> items = new HashMap<>();
    final Map<Integer, User> users = new HashMap<>();
    final Set<InteractionWiredTrigger> triggers = new LinkedHashSet<>();
    /** Everything the players were sent and every wired event fired, in order. */
    final List<String> log = new ArrayList<>();

    WiredUITestSupport() {
        when(this.room.getId()).thenReturn(this.roomId);
        when(this.room.getRoomSpecialTypes()).thenReturn(this.specialTypes);
        when(this.specialTypes.getTriggers()).thenReturn(this.triggers);
        when(this.room.getUserItem(anyInt())).thenAnswer(call -> this.items.get(call.<Integer>getArgument(0)));
        when(this.room.getFloorItems()).thenAnswer(_ -> new LinkedHashSet<>(this.items.values()));
        when(this.room.getUser(anyInt())).thenAnswer(call -> this.users.get(call.<Integer>getArgument(0)));
        when(this.room.getUser(any(RoomUnit.class)))
                .thenAnswer(call -> this.users.values().stream()
                        .filter(user -> user.getRoomUnit() == call.getArgument(0))
                        .findFirst()
                        .orElse(null));
        when(this.room.canInspectWired(any())).thenReturn(true);
        when(this.room.canModifyWired(any())).thenReturn(true);
    }

    static Item base(String interaction) {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getSpriteId()).thenReturn(19_000);
        when(base.getInteractionType()).thenReturn(new ItemInteraction(interaction, InteractionWiredUI.class));
        return base;
    }

    /** A Wired UI furni of {@code interaction} in the room, configured as {@code data} when given. */
    InteractionWiredUI furni(int id, String interaction, WiredUIData data) {
        InteractionWiredUI furni = new InteractionWiredUI(id, 1, base(interaction), "", 0, 0);
        if (data != null) furni.configuration().replace(data, id, false);
        this.items.put(id, furni);
        return furni;
    }

    void add(UserItem item) {
        this.items.put(item.getId(), item);
    }

    User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        GameClient client = mock(GameClient.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(info.getId()).thenReturn(id);
        when(unit.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(client);
        when(user.getRoomUnit()).thenReturn(unit);
        doAnswer(call -> {
                    this.log.add(id + ":" + describe(call.getArgument(0)));
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));
        this.users.put(id, user);
        return user;
    }

    static WiredUIData dialog(int type, String group, String body) {
        WiredUIData data = WiredUIData.defaults(0, type);
        data.windowGroup = group;
        data.title = "Title";
        data.body = body;
        data.primaryLabel = "Yes";
        data.secondaryLabel = type == WiredUIType.NOTIFICATION ? "" : "No";
        data.hasSecondary = type != WiredUIType.NOTIFICATION;
        return data;
    }

    static WiredUIData keyboard(String group, int... keys) {
        WiredUIData data = WiredUIData.defaults(0, WiredUIType.KEYBOARD);
        data.windowGroup = group;
        data.keys = keys;
        return data;
    }

    static WiredUIData cutscene(String identifier, WiredUIOption... options) {
        WiredUIData data = WiredUIData.defaults(0, WiredUIType.CUTSCENE);
        data.identifier = identifier;
        data.options = new ArrayList<>(List.of(options));
        return data;
    }

    /** {@code <header>(<ints and strings>)} of a composer, as far as the tests need to tell them apart. */
    static String describe(MessageComposer composer) {
        ServerMessage message = composer.compose();
        ByteBuf buffer = message.get();
        try {
            buffer.readInt();
            int header = buffer.readShort();
            ClientMessage body = new ClientMessage(header, buffer);
            return switch (header) {
                case 1873, 2991 -> header + "(" + body.readInt() + ")";
                case 3596 -> header + "(" + body.readInt() + "," + body.readInt() + ")";
                case 3271 ->
                    header + "(" + body.readInt() + "," + body.readInt() + "," + body.readString() + ","
                            + body.readInt() + "," + body.readString() + ")";
                case 1271, 9486 -> header + "(" + body.readInt() + ")";
                default -> String.valueOf(header);
            };
        } finally {
            buffer.release();
        }
    }

    /** Reads a message's body back, past its length and header. */
    static ClientMessage read(ServerMessage message) {
        ByteBuf buffer = message.get();
        buffer.readInt();
        int header = buffer.readShort();
        return new ClientMessage(header, buffer);
    }
}
