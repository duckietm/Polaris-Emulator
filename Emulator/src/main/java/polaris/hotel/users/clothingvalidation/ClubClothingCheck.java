package polaris.hotel.users.clothingvalidation;

import java.util.concurrent.atomic.AtomicBoolean;
import polaris.hotel.users.User;

/**
 * Habbo Club clothing, club colours and the wardrobe are for members. The avatar editor keeps to it by itself; this
 * makes the server refuse a look or a wardrobe slot sent by a player without the club. Off by default, as a hotel may
 * give the club parts to everyone.
 */
public final class ClubClothingCheck {
    /** Off by default ({@code hotel.users.clothingvalidation.clubsets}). */
    public static final AtomicBoolean ENABLED = new AtomicBoolean(false);

    private ClubClothingCheck() {}

    /** Whether the player may not wear {@code look} because it has club parts and they are not a member. */
    public static boolean refusesLook(User user, String look) {
        return ENABLED.get() && !user.getUserStats().hasActiveClub() && SoldClothingCheck.FIGURE_SETS.needsClub(look);
    }

    /** Whether the player may not store looks: the wardrobe is a club benefit. */
    public static boolean refusesWardrobe(User user) {
        return ENABLED.get() && !user.getUserStats().hasActiveClub();
    }
}
