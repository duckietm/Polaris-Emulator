package polaris.hotel.livecam;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.Outgoing;

/**
 * The livecam's copy of a chat packet: talk and shout keep their bubble, speaker and tone, but the text is
 * replaced by gibberish ({@link LivecamGibberish}); whispers and anything that cannot be read are dropped.
 * The real text never leaves the server for a viewer.
 */
public final class LivecamChat {

    private LivecamChat() {}

    /** Whether {@code header} carries a chat line (talk, shout or whisper). */
    public static boolean isChat(int header) {
        return header == Outgoing.RoomUserTalkComposer
                || header == Outgoing.RoomUserShoutComposer
                || header == Outgoing.RoomUserWhisperComposer;
    }

    /**
     * The viewer's copy of a talk or shout packet, or null when it must not be shown. Layout (RoomChatMessage):
     * int unit, string text, int emotion, int bubble, int 0, string colour, int text length, then the prefix and
     * bubble fields, copied as they are.
     */
    public static ServerMessage scramble(ServerMessage message) {
        if (message == null) {
            return null;
        }
        int header = message.getHeader();
        if (header != Outgoing.RoomUserTalkComposer && header != Outgoing.RoomUserShoutComposer) {
            return null;
        }
        ByteBuf frame = message.get();
        try {
            frame.skipBytes(4 + 2);
            int unit = frame.readInt();
            String text = readString(frame);
            int emotion = frame.readInt();
            int bubble = frame.readInt();
            int zero = frame.readInt();
            String colour = readString(frame);
            frame.readInt();
            byte[] rest = new byte[frame.readableBytes()];
            frame.readBytes(rest);

            String gibberish = LivecamGibberish.of(text);
            ServerMessage copy = new ServerMessage(header);
            copy.appendInt(unit);
            copy.appendString(gibberish);
            copy.appendInt(emotion);
            copy.appendInt(bubble);
            copy.appendInt(zero);
            copy.appendString(colour);
            copy.appendInt(gibberish.length());
            copy.appendRawBytes(rest);
            return copy;
        } catch (IndexOutOfBoundsException exception) {
            return null;
        } finally {
            frame.release();
        }
    }

    private static String readString(ByteBuf frame) {
        int length = frame.readUnsignedShort();
        byte[] bytes = new byte[length];
        frame.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
