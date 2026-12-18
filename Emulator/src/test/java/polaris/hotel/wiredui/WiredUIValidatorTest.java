package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WiredUIValidatorTest {

    private static int validate(WiredUIData data) {
        return WiredUIValidator.validate(data, data.type(), _ -> false);
    }

    @Test
    void validWindowsOfEveryTypePass() {
        assertEquals(0, validate(WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "a_1", "Hi")));
        assertEquals(0, validate(WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Hi")));
        assertEquals(0, validate(WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "", "Hi")));
        assertEquals(0, validate(WiredUITestSupport.keyboard("", 37, 65, 13)));
        assertEquals(0, validate(WiredUITestSupport.cutscene("quiz", new WiredUIOption("", "One"))));
    }

    @Test
    void aWindowOfAnotherTypeIsRefused() {
        WiredUIData data = WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Hi");
        assertEquals(WiredUIValidator.TYPE_MISMATCH, WiredUIValidator.validate(data, WiredUIType.CONFIRMATION, null));
        assertEquals(WiredUIValidator.TYPE_MISMATCH, WiredUIValidator.validate(null, WiredUIType.WARNING, null));
    }

    @Test
    void textLimitsAreCheckedInCharacters() {
        WiredUIData data = WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "", "Hi");
        data.title = "\uD83D\uDE00".repeat(80);
        assertEquals(0, validate(data), "80 emoji are 80 characters");
        data.title = "x".repeat(81);
        assertEquals(WiredUIValidator.TITLE_TOO_LONG, validate(data));

        data = WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "", "x".repeat(2001));
        assertEquals(WiredUIValidator.BODY_TOO_LONG, validate(data));

        data = WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "", "Hi");
        data.primaryLabel = "x".repeat(41);
        assertEquals(WiredUIValidator.BUTTON_TOO_LONG, validate(data));
        data.primaryLabel = "ok";
        data.secondaryLabel = "x".repeat(41);
        assertEquals(WiredUIValidator.BUTTON_TOO_LONG, validate(data));
    }

    @Test
    void anEmptyDialogBodyIsAllowed() {
        for (int type : new int[] {WiredUIType.NOTIFICATION, WiredUIType.WARNING, WiredUIType.CONFIRMATION}) {
            assertEquals(WiredUIValidator.OK, validate(WiredUITestSupport.dialog(type, "", "")));
            assertEquals(WiredUIValidator.OK, validate(WiredUITestSupport.dialog(type, "", "  ")));
        }
    }

    @Test
    void windowGroupsAreShortLowercaseNames() {
        assertEquals(
                WiredUIValidator.GROUP_TOO_LONG,
                validate(WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "g".repeat(65), "Hi")));
        assertEquals(
                WiredUIValidator.GROUP_INVALID,
                validate(WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "Group", "Hi")));
        assertEquals(WiredUIValidator.GROUP_INVALID, validate(WiredUITestSupport.keyboard("a b", 37)));
        WiredUIData cutscene = WiredUITestSupport.cutscene("quiz", new WiredUIOption("", "One"));
        cutscene.windowGroup = "Not Checked";
        assertEquals(0, validate(cutscene), "a cutscene's group is ignored");
    }

    @Test
    void keyboardKeysMustBeSupportedAndDistinct() {
        assertEquals(WiredUIValidator.KEYS_INVALID, validate(WiredUITestSupport.keyboard("")));
        assertEquals(WiredUIValidator.KEYS_INVALID, validate(WiredUITestSupport.keyboard("", 84)));
        assertEquals(WiredUIValidator.KEYS_INVALID, validate(WiredUITestSupport.keyboard("", 112)));
        assertEquals(WiredUIValidator.KEYS_INVALID, validate(WiredUITestSupport.keyboard("", 37, 37)));
        WiredUIData oversized = WiredUITestSupport.keyboard("", 37);
        oversized.oversized = true;
        assertEquals(WiredUIValidator.KEYS_INVALID, validate(oversized));
    }

    @Test
    void cutsceneIdentifierRules() {
        assertEquals(
                WiredUIValidator.IDENTIFIER_INVALID,
                validate(WiredUITestSupport.cutscene("", new WiredUIOption("", "One"))));
        assertEquals(
                WiredUIValidator.IDENTIFIER_INVALID,
                validate(WiredUITestSupport.cutscene("Quiz", new WiredUIOption("", "One"))));
        WiredUIData taken = WiredUITestSupport.cutscene("quiz", new WiredUIOption("", "One"));
        assertEquals(
                WiredUIValidator.IDENTIFIER_TAKEN,
                WiredUIValidator.validate(taken, WiredUIType.CUTSCENE, "quiz"::equals));
    }

    @Test
    void cutsceneOptionRules() {
        assertEquals(WiredUIValidator.OPTION_COUNT, validate(WiredUITestSupport.cutscene("q")));
        List<WiredUIOption> many = new ArrayList<>();
        for (int i = 0; i < 21; i++) many.add(new WiredUIOption("", "Option " + i));
        assertEquals(
                WiredUIValidator.OPTION_COUNT,
                validate(WiredUITestSupport.cutscene("q", many.toArray(new WiredUIOption[0]))));
        assertEquals(
                WiredUIValidator.OPTION_ID_INVALID,
                validate(WiredUITestSupport.cutscene("q", new WiredUIOption("Yes", "Yes"))));
        assertEquals(
                WiredUIValidator.OPTION_ID_DUPLICATE,
                validate(WiredUITestSupport.cutscene("q", new WiredUIOption("a", "A"), new WiredUIOption("a", "B"))));
        // An empty id is the option's position, which may clash with a numeric id.
        assertEquals(
                WiredUIValidator.OPTION_ID_DUPLICATE,
                validate(WiredUITestSupport.cutscene("q", new WiredUIOption("2", "A"), new WiredUIOption("", "B"))));
        assertEquals(
                WiredUIValidator.OPTION_TEXT_INVALID,
                validate(WiredUITestSupport.cutscene("q", new WiredUIOption("", " "))));
        assertEquals(
                WiredUIValidator.OPTION_TEXT_INVALID,
                validate(WiredUITestSupport.cutscene("q", new WiredUIOption("", "a\nb"))));
        assertEquals(
                WiredUIValidator.OPTION_TEXT_INVALID,
                validate(WiredUITestSupport.cutscene("q", new WiredUIOption("", "x".repeat(121)))));
    }
}
