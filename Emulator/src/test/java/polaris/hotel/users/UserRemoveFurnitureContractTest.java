package polaris.hotel.users;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The client hears that a furni left only when a plugin did not keep it in the inventory. */
class UserRemoveFurnitureContractTest {

    @Test
    void theClientIsToldOnlyWhenTheFurniLeft() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/users/User.java"));

        int method = source.indexOf("public void removeFurniture(UserItem item) {");
        int guard =
                source.indexOf("if (!this.userInventory.getItemsComponent().tryRemoveUserItem(item)) return;", method);
        int composer = source.indexOf("new RemoveUserItemComposer(item.getId())", method);

        assertTrue(method >= 0 && guard > method && guard < composer, "the removal is checked first:\n" + source);
    }
}
