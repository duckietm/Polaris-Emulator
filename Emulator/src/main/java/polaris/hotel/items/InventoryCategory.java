package polaris.hotel.items;

import java.util.Objects;
import polaris.hotel.items.interactions.InteractionClothing;
import polaris.hotel.items.interactions.InteractionGift;
import polaris.hotel.items.interactions.InteractionGuildFurni;
import polaris.hotel.items.interactions.InteractionMusicDisc;
import polaris.hotel.items.interactions.InteractionPostIt;
import polaris.hotel.items.interactions.InteractionTrophy;
import polaris.hotel.items.interactions.pets.InteractionMonsterPlantSeed;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChestCurrency;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;

/**
 * The official furni category of an inventory or trade item (furnidata {@code specialtype}). The client stacks,
 * filters and offers furni by it: posters per picture, group furni per group, seeds per rarity, only empty chests.
 */
public final class InventoryCategory {
    public static final int DEFAULT = 1;
    public static final int WALL_PAPER = 2;
    public static final int FLOOR = 3;
    public static final int LANDSCAPE = 4;
    public static final int POST_IT = 5;
    public static final int POSTER = 6;
    public static final int SOUND_SET = 7;
    public static final int TRAX_SONG = 8;
    public static final int PRESENT = 9;
    public static final int ECOTRON_BOX = 10;
    public static final int TROPHY = 11;
    public static final int CREDIT_FURNI = 12;
    public static final int PET_SHAMPOO = 13;
    public static final int PET_CUSTOM_PART = 14;
    public static final int PET_CUSTOM_PART_SHAMPOO = 15;
    public static final int PET_SADDLE = 16;
    public static final int GUILD_FURNI = 17;
    public static final int MONSTERPLANT_SEED = 19;
    public static final int MONSTERPLANT_REVIVAL = 20;
    public static final int MONSTERPLANT_REBREED = 21;
    public static final int MONSTERPLANT_FERTILIZE = 22;
    public static final int FIGURE_PURCHASABLE_SET = 23;
    public static final int FURNI_CHEST = 24;
    public static final int COINS_CHEST = 25;

    private InventoryCategory() {}

    public static int of(UserItem item) {
        int byName = ofName(item.getBaseItem().getName());
        if (byName != DEFAULT) return byName;

        return switch (item) {
            case InteractionWiredChestCurrency _ -> COINS_CHEST;
            case InteractionWiredChest _ -> FURNI_CHEST;
            case InteractionGift _ -> PRESENT;
            case InteractionGuildFurni _ -> GUILD_FURNI;
            case InteractionPostIt _ -> POST_IT;
            case InteractionMonsterPlantSeed _ -> MONSTERPLANT_SEED;
            case InteractionClothing _ -> FIGURE_PURCHASABLE_SET;
            case InteractionMusicDisc _ -> TRAX_SONG;
            case InteractionTrophy _ -> TROPHY;
            default -> DEFAULT;
        };
    }

    /** The category of a furni known by its definition only, as an item stored in a chest is. */
    public static int of(Item base) {
        if (base == null) return DEFAULT;
        int byName = ofName(base.getName());
        if (byName != DEFAULT) return byName;

        ItemInteraction interaction = base.getInteractionType();
        Class<? extends UserItem> type = interaction == null ? null : interaction.getType();
        if (type == null) return DEFAULT;
        if (InteractionGift.class.isAssignableFrom(type)) return PRESENT;
        if (InteractionGuildFurni.class.isAssignableFrom(type)) return GUILD_FURNI;
        if (InteractionPostIt.class.isAssignableFrom(type)) return POST_IT;
        if (InteractionMonsterPlantSeed.class.isAssignableFrom(type)) return MONSTERPLANT_SEED;
        if (InteractionClothing.class.isAssignableFrom(type)) return FIGURE_PURCHASABLE_SET;
        if (InteractionMusicDisc.class.isAssignableFrom(type)) return TRAX_SONG;
        if (InteractionTrophy.class.isAssignableFrom(type)) return TROPHY;
        return DEFAULT;
    }

    /** The category the furni name alone tells, or {@link #DEFAULT}. */
    public static int ofName(String name) {
        if (name == null) return DEFAULT;

        switch (name) {
            case "wallpaper":
                return WALL_PAPER;
            case "floor":
                return FLOOR;
            case "landscape":
                return LANDSCAPE;
            case "poster":
                return POSTER;
            case "song_disk":
                return TRAX_SONG;
            case "gnome_box":
                return PET_SHAMPOO;
            case "ecotron_box", "matic_box":
                return ECOTRON_BOX;
            default:
                break;
        }

        if (name.startsWith("sound_set_")) return SOUND_SET;
        if (name.startsWith("horse_dye_")) return PET_SHAMPOO;
        if (name.startsWith("horse_hairstyle_")) return PET_CUSTOM_PART;
        if (name.startsWith("horse_hairdye_")) return PET_CUSTOM_PART_SHAMPOO;
        if (name.startsWith("horse_saddle")) return PET_SADDLE;
        if (name.startsWith("mnstr_revival")) return MONSTERPLANT_REVIVAL;
        if (name.startsWith("mnstr_rebreed")) return MONSTERPLANT_REBREED;
        if (name.startsWith("mnstr_fert")) return MONSTERPLANT_FERTILIZE;
        if (name.startsWith("CF_") || name.startsWith("CFC_")) return CREDIT_FURNI;

        return DEFAULT;
    }

    /**
     * Writes the stuff data the inventory and the trade windows show for the item. A post-it carries its number of
     * notes: here every item is one note.
     */
    public static void appendStuffData(ServerMessage message, UserItem item) {
        switch (of(item)) {
            case WALL_PAPER, FLOOR, LANDSCAPE, POSTER, TRAX_SONG -> {
                message.appendInt(0);
                message.appendString(item.getExtradata());
            }
            case POST_IT -> {
                message.appendInt(0);
                message.appendString("1");
            }
            default -> item.serializeExtradata(message);
        }
    }

    /** The extra number of a floor item: the song of a music disc, the wrapping of a present. */
    public static int extraOf(UserItem item) {
        if (item instanceof InteractionGift gift) return (gift.getColorId() * 1000) + gift.getRibbonId();
        if (of(item) == TRAX_SONG) return songId(item.getExtradata());

        return 1;
    }

    private static int songId(String extradata) {
        if (extradata == null) return 0;

        try {
            return Integer.parseInt(
                    extradata.substring(extradata.lastIndexOf('\n') + 1).trim());
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    /** Whether the client shows both items in one stack, so one may stand for the other. */
    public static boolean stacksTogether(UserItem first, UserItem second) {
        if (first.getBaseItem() != second.getBaseItem()) return false;

        return switch (of(first)) {
            case POSTER -> Objects.equals(first.getExtradata(), second.getExtradata());
            case GUILD_FURNI -> guildId(first) == guildId(second);
            case MONSTERPLANT_SEED -> rarity(first) == rarity(second);
            case FURNI_CHEST, COINS_CHEST -> isPlainChest(first) && isPlainChest(second);
            default -> true;
        };
    }

    private static int guildId(UserItem item) {
        return item instanceof InteractionGuildFurni guildFurni ? guildFurni.getGuildId() : 0;
    }

    private static int rarity(UserItem item) {
        return item instanceof InteractionMonsterPlantSeed seed ? seed.getRarityLevel() : -1;
    }

    private static boolean isPlainChest(UserItem item) {
        if (!(item instanceof InteractionWiredChest chest)) return false;

        String name = chest.getContents().getName();
        return chest.availableAmount() == 0 && (name == null || name.isEmpty());
    }
}
