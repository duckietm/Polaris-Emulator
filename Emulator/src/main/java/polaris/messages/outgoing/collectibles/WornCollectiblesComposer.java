package polaris.messages.outgoing.collectibles;

import java.util.List;
import polaris.hotel.collectibles.CollectibleFurniTypes;
import polaris.hotel.collectibles.CollectiblesRuntime;
import polaris.hotel.collectibles.WornCollectibles.Worn;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Polaris' header 10305: the collectibles a user in the room wears. Room unit id, then per entry whether it is the
 * avatar collectible, the product's type, item type (as the hub sends it) and code, the serial and the series size (0: unlimited).
 */
public class WornCollectiblesComposer extends MessageComposer {
    private final int roomUnitId;
    private final List<Worn> worn;

    public WornCollectiblesComposer(int roomUnitId, List<Worn> worn) {
        this.roomUnitId = roomUnitId;
        this.worn = List.copyOf(worn);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WornCollectiblesComposer);
        this.response.appendInt(this.roomUnitId);
        this.response.appendInt(this.worn.size());
        for (Worn entry : this.worn) {
            this.response.appendBoolean(entry.avatar());
            this.response.appendInt(entry.product().productType());
            this.response.appendString(
                    CollectibleFurniTypes.wireItemTypeId(entry.product(), CollectiblesRuntime::baseItem));
            this.response.appendString(entry.product().productCode());
            this.response.appendInt(entry.serial());
            this.response.appendInt(entry.seriesSize());
        }
        return this.response;
    }
}
