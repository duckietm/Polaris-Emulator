package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Stock Habbo furni still on "default" get their interaction from the classname. */
class StockInteractionsTest {

    @Test
    void petProducts() {
        assertEquals("pet_food", StockInteractions.interactionFor("petfood1"));
        assertEquals("pet_food", StockInteractions.interactionFor("petfood1*2"));
        assertEquals("pet_food", StockInteractions.interactionFor("horse_hay"));
        assertEquals("pet_drink", StockInteractions.interactionFor("waterbowl*4"));
        assertEquals("pet_toy", StockInteractions.interactionFor("toy1*3"));
        assertEquals("pet_toy", StockInteractions.interactionFor("pet_puppy_toy"));
        assertEquals("nest", StockInteractions.interactionFor("nest"));
        assertEquals("nest", StockInteractions.interactionFor("pet_basket_dog"));
        assertEquals("breeding_nest", StockInteractions.interactionFor("pet_breeding_cat"));
        assertEquals("monsterplant_seed", StockInteractions.interactionFor("mnstr_seed_rare"));
    }

    @Test
    void nestWithIsNotANest() {
        assertNull(StockInteractions.interactionFor("nest_with_eggs"));
    }

    @Test
    void badgeDisplaysAndAncientBoxes() {
        assertEquals("badge_display", StockInteractions.interactionFor("badge_display_gold"));
        assertEquals("wf_trg_at_given_time", StockInteractions.interactionFor("wf_proto_trg_at_given_time"));
        assertEquals("wf_cnd_trggrer_on_frn", StockInteractions.interactionFor("WF_PROTO_CND_TRGGRER_ON_FRN"));
        assertEquals("wf_act_toggle_state", StockInteractions.interactionFor("wf_ltdproto_act_toggle_state"));
    }

    @Test
    void theResolutionStatues() {
        for (String name :
                new String[] {"ny2013_res", "ny2013_extrares", "china_c24_resolution1", "ach_resolution_test"}) {
            assertEquals("achievement_resolution", StockInteractions.interactionFor(name), name);
        }
    }

    @Test
    void otherNamesNameNothing() {
        assertNull(StockInteractions.interactionFor("chair_polyfon"));
        assertNull(StockInteractions.interactionFor(""));
        assertNull(StockInteractions.interactionFor(null));
        assertNull(StockInteractions.interactionFor("toy2_extra"));
    }
}
