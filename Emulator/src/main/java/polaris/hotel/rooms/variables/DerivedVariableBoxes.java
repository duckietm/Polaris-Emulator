package polaris.hotel.rooms.variables;

import polaris.hotel.items.interactions.wired.extra.WiredExtraFurniVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraRoomVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraUserVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableLevelUpSystem;
import polaris.hotel.wired.core.WiredDerivedVariableBox;

/** The boxes whose arrival, move, save or pickup changes which derived {@code name.*} sub-variables exist. */
public final class DerivedVariableBoxes {
    private DerivedVariableBoxes() {}

    /** A level-up, time or quest add-on, or a variable box an add-on may share a tile with. */
    public static boolean shapesDerivedVariables(Object item) {
        return item instanceof WiredExtraVariableLevelUpSystem
                || item instanceof WiredDerivedVariableBox
                || item instanceof WiredExtraUserVariable
                || item instanceof WiredExtraFurniVariable
                || item instanceof WiredExtraRoomVariable;
    }
}
