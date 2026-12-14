package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.items.interactions.InteractionObstacle;
import polaris.hotel.items.interactions.pets.InteractionMonsterPlantSeed;
import polaris.hotel.items.interactions.pets.InteractionNest;
import polaris.hotel.items.interactions.pets.InteractionPetBreedingNest;
import polaris.hotel.items.interactions.pets.InteractionPetDrink;
import polaris.hotel.items.interactions.pets.InteractionPetFood;
import polaris.hotel.items.interactions.pets.InteractionPetToy;
import polaris.hotel.items.interactions.pets.InteractionPetTrampoline;
import polaris.hotel.items.interactions.pets.InteractionPetTree;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;

/**
 * Gives pet furni (food, drink, toys, nests, trees, trampolines, breeding nests, horse obstacles, monster plant
 * seeds) into a user's inventory, online or offline (a CMS game reward). Any other furni is refused: give it with
 * givefurni. The amount shares givefurni's ceiling, {@code rcon.givefurni.max_amount}.
 */
public class GivePetItem extends RCONMessage<GivePetItem.GivePetItemJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GivePetItem.class);

    /** The interactions that make furni a pet item. */
    static final List<Class<?>> PET_INTERACTIONS = List.of(
            InteractionPetFood.class,
            InteractionPetDrink.class,
            InteractionPetToy.class,
            InteractionNest.class,
            InteractionPetTree.class,
            InteractionPetTrampoline.class,
            InteractionPetBreedingNest.class,
            InteractionObstacle.class,
            InteractionMonsterPlantSeed.class);

    public GivePetItem() {
        super(GivePetItemJSON.class);
    }

    @Override
    public void handle(Gson gson, GivePetItemJSON json) {
        int maxAmount = RconGrantGuard.parseMaxAmount(Emulator.getConfig()
                .getValue("rcon.givefurni.max_amount", String.valueOf(GiveFurni.DEFAULT_MAX_AMOUNT)));
        String validationError = check(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        ItemManager itemManager = environment.getItemManager();
        Item baseItem =
                json.itemid > 0 ? itemManager.getItem(json.itemid) : itemManager.getItem(json.item_name.strip());
        if (baseItem == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "item not found";
            return;
        }

        if (!isPetItem(
                baseItem.getInteractionType() == null
                        ? null
                        : baseItem.getInteractionType().getType())) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "item is not a pet item";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        List<UserItem> created;
        try {
            created =
                    RconFurniDelivery.createAll(itemManager, info.getId(), Collections.nCopies(json.amount, baseItem));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a pet item over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give pet item";
            return;
        }

        if (created == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "pet item could not be given";
            return;
        }

        this.message = RconFurniDelivery.deliver(environment, info.getId(), created) ? "" : "offline";
    }

    /** True when furni with this interaction is pet furni. */
    static boolean isPetItem(Class<?> interaction) {
        if (interaction == null) {
            return false;
        }
        for (Class<?> pet : PET_INTERACTIONS) {
            if (pet.isAssignableFrom(interaction)) {
                return true;
            }
        }
        return false;
    }

    /** Why the payload is refused, or null when it may be given (the furni is looked up later). */
    static String check(GivePetItemJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        boolean hasName = json.item_name != null && !json.item_name.isBlank();
        if (json.itemid <= 0 && !hasName) {
            return "invalid item";
        }

        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    static class GivePetItemJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The pet item's base item id (items_base.id); or leave it out and give item_name. */
        public int itemid = -1;

        /** The pet item's classname (items_base.item_name), when no item id is given. */
        @Size(max = 128, message = "invalid item")
        public String item_name = "";

        /** How many copies (default 1), at most rcon.givefurni.max_amount. */
        public int amount = 1;
    }
}
