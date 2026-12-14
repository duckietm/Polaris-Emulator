package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.pets.HorsePet;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.catalog.CheckPetNameEvent;
import polaris.messages.outgoing.inventory.AddPetComposer;
import polaris.messages.outgoing.inventory.AddUserItemComposer;

/**
 * Puts a pet straight into a user's pet inventory, online or offline (a CMS game reward). An online user sees it at
 * once; an offline user finds it at the next login. The pet inventory limit holds as for a pet bought in the shop.
 */
public class GivePet extends RCONMessage<GivePet.GivePetJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GivePet.class);

    static final String DEFAULT_NAME = "Pet";
    static final String DEFAULT_COLOR = "FFFFFF";

    /** Pets that need more than type, race and colour (monster plant, gnome, leprechaun): not given here. */
    static final int MONSTERPLANT = 16;

    static final int GNOME = 26;
    static final int LEPRECHAUN = 27;

    public GivePet() {
        super(GivePetJSON.class);
    }

    @Override
    public void handle(Gson gson, GivePetJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        PetManager petManager = environment.getPetManager();
        // Not getPetData(type): for a type the hotel does not know it inserts a placeholder pet_actions row and
        // returns it, so every type passed this check and an unknown one created a new pet type.
        if (!petManager.hasPetData(json.type)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "pet type not found";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo userInfo = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        String name = nameOrDefault(json.name);
        String color = colorOrDefault(json.color);
        Pet pet = json.type == 15
                ? new HorsePet(json.type, json.race, color, name, userInfo.getId())
                : new Pet(json.type, json.race, color, name, userInfo.getId());

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            int owned = user != null
                    ? user.getInventory().getPetsComponent().getPets().size()
                    : countInventoryPets(connection, userInfo.getId());
            if (owned >= PetManager.MAXIMUM_PET_INVENTORY_SIZE) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "pet inventory full";
                return;
            }

            pet.needsUpdate = true;
            pet.save(connection);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a pet over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give pet";
            return;
        }

        // Looked up again: a user who logged in while the row was written gets the pet now. The pet inventory is
        // keyed by pet id, so one that already loaded it from the database is not doubled.
        User online = environment.getUserManager().getUser(userInfo.getId());
        if (online != null) {
            online.getInventory().getPetsComponent().addPet(pet);
            if (online.getClient() != null) {
                online.getClient().sendResponse(new AddPetComposer(pet));
                online.getClient()
                        .sendResponse(
                                new AddUserItemComposer(pet.getId(), AddUserItemComposer.AddUserItemCategory.PET));
            }
        }

        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when the pet may be given (the type is checked against the hotel later). */
    static String check(GivePetJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.type < 0 || json.type == MONSTERPLANT || json.type == GNOME || json.type == LEPRECHAUN) {
            return "invalid type";
        }

        if (json.race < 0) {
            return "invalid race";
        }

        String color = colorOrDefault(json.color);
        if (!color.matches("[0-9A-Fa-f]{6}")) {
            return "invalid color";
        }

        String name = nameOrDefault(json.name);
        if (name.length() < CheckPetNameEvent.PET_NAME_LENGTH_MINIMUM
                || name.length() > CheckPetNameEvent.PET_NAME_LENGTH_MAXIMUM
                || !StringUtils.isAlphanumeric(name)) {
            return "invalid name";
        }

        return null;
    }

    static String nameOrDefault(String name) {
        return name == null || name.isBlank() ? DEFAULT_NAME : name.strip();
    }

    static String colorOrDefault(String color) {
        return color == null || color.isBlank() ? DEFAULT_COLOR : color.strip();
    }

    private static int countInventoryPets(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT COUNT(*) FROM users_pets WHERE user_id = ? AND room_id = 0")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        }
    }

    static class GivePetJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The pet type (pet_actions / pets data), e.g. 0 dog, 1 cat, 15 horse. */
        public int type = -1;

        public int race = 0;

        /** Six hex digits; default FFFFFF. */
        @Size(max = 6, message = "invalid color")
        public String color = DEFAULT_COLOR;

        /** 3 - 15 letters or digits, as the shop asks; default "Pet". */
        @Size(max = 32, message = "invalid name")
        public String name = DEFAULT_NAME;
    }
}
