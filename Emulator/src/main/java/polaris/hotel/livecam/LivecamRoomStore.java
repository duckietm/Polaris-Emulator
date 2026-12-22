package polaris.hotel.livecam;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.sql.DataSource;

/** The rooms listed for the livecam ({@code livecam_rooms}), in their order. */
public interface LivecamRoomStore {

    /** At most this many listed rooms are read. */
    int MAX_ROOMS = 100;

    List<Integer> listedRoomIds() throws SQLException;

    /** The store on the hotel database. */
    static LivecamRoomStore jdbc(Supplier<DataSource> dataSource) {
        return () -> {
            DataSource source = dataSource.get();
            if (source == null) {
                return List.of();
            }
            List<Integer> ids = new ArrayList<>();
            try (Connection connection = source.getConnection();
                    PreparedStatement statement = connection.prepareStatement("SELECT room_id FROM livecam_rooms"
                            + " WHERE enabled = 1 AND room_id > 0 ORDER BY sort_order, room_id LIMIT " + MAX_ROOMS);
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    ids.add(set.getInt("room_id"));
                }
            }
            return ids;
        };
    }
}
