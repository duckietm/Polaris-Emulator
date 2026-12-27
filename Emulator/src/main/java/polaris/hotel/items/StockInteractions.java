package polaris.hotel.items;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * The interaction a stock Habbo furni has by its classname, for a base item that is still on {@code default}. A hotel
 * that adds Habbo's furniture after its migrations ran gets rows with no interaction, so a food bowl fed no pet, a
 * badge display showed no badge and the "Ancient" wired boxes (LTD copies of a standard box) did nothing. A base item
 * with any other interaction keeps the one staff chose. A colour variant ({@code petfood1*2}) is looked up by its
 * name, then by the name before its {@code *}.
 */
final class StockInteractions {

    private record Rule(String interaction, Predicate<String> matches) {}

    private static final List<Rule> RULES = List.of(
            rule(
                    "pet_food",
                    n -> n.startsWith("petfood")
                            || n.startsWith("goodie")
                            || n.equals("pet_food_corn")
                            || n.equals("horse_hay")),
            rule(
                    "pet_drink",
                    n -> n.startsWith("waterbowl") || n.equals("pet_waterbottle") || n.equals("horse_trough")),
            rule(
                    "pet_toy",
                    n -> n.startsWith("toy1")
                            || n.equals("toy2")
                            || n.startsWith("pet_toy_")
                            || n.equals("pet_puppy_toy")
                            || n.equals("pet_ufo_toy")),
            rule(
                    "nest",
                    n -> (n.equals("nest") || n.startsWith("nest_")) && !n.startsWith("nest_with_")
                            || n.startsWith("pet_basket_")
                            || n.startsWith("pet_blanket_")
                            || n.equals("horse_hayfloor")),
            rule("breeding_nest", n -> n.startsWith("pet_breeding_")),
            rule("monsterplant_seed", n -> n.startsWith("mnstr_seed")),
            rule("badge_display", n -> n.startsWith("badge_display")),
            rule(
                    "achievement_resolution",
                    n -> n.equals("ny2013_res") || n.equals("ny2013_extrares") || n.contains("_resolution")),
            rule("wf_trg_at_given_time", n -> n.equals("wf_proto_trg_at_given_time")),
            rule("wf_cnd_trggrer_on_frn", n -> n.equals("wf_proto_cnd_trggrer_on_frn")),
            rule("wf_act_toggle_state", n -> n.equals("wf_ltdproto_act_toggle_state")));

    private StockInteractions() {}

    private static Rule rule(String interaction, Predicate<String> matches) {
        return new Rule(interaction, matches);
    }

    /** The interaction name the classname stands for, or null when it names none. */
    static String interactionFor(String className) {
        if (className == null || className.isBlank()) return null;

        String name = className.trim().toLowerCase(Locale.ROOT);
        String found = match(name);
        if (found != null) return found;

        int star = name.indexOf('*');
        return star > 0 ? match(name.substring(0, star)) : null;
    }

    private static String match(String name) {
        for (Rule rule : RULES) {
            if (rule.matches().test(name)) return rule.interaction();
        }
        return null;
    }
}
