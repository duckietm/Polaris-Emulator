package polaris.messages.incoming.furnieditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.zaxxer.hikari.HikariDataSource;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.FurnidataEntry;
import polaris.hotel.items.FurnidataEntryBuilder;
import polaris.hotel.items.FurnidataWriter;
import polaris.hotel.items.FurnitureTextProvider;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.items.editor.FurniEditorRepository;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.Incoming;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.furnieditor.FurniEditorResultComposer;
import polaris.messages.outgoing.furniture.FurnitureDataReloadComposer;

/**
 * Records what {@link FurniEditorUpdateFurnidataEvent#handle} does with one furni editor save: the permission and
 * rate gates, the payload checks, the text edit, the upsert of a missing entry, the structural edit, the reload the
 * clients are sent, the public name mirror and the audit. The traces live in
 * {@code furnieditor/furnidata-update-traces.txt}; regenerate them with
 * {@code -Dpolaris.furnidataUpdateTraces.update=true}.
 */
class FurniEditorUpdateFurnidataEventBehaviourTest {
    private static final int ADMIN_ID = 7;
    private static final int ITEM_ID = 300;

    private final List<String> trace = new ArrayList<>();
    private final Map<Object, String> labels = new HashMap<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<MockedConstruction<?>> constructions = new ArrayList<>();
    private boolean recording;

    // the world of one scenario, reset by fresh()
    private final Map<String, String> config = new HashMap<>();
    private boolean permitted;
    private boolean classnameKnown;
    private boolean providerThere;
    private boolean readOnly;
    private boolean entryThere;
    private FurnidataWriter.CreateResult createResult;
    private boolean itemThere;
    private boolean structureChanges;
    private int deltaSize;
    private boolean mirrorFails;

    private GameClient client;

    @BeforeEach
    void setUp() throws Exception {
        FurnitureTextProvider provider = mock(FurnitureTextProvider.class);
        when(provider.getSource()).thenReturn(Path.of("furnidata.json"));
        when(provider.isSourceReadOnly()).thenAnswer(i -> this.readOnly);
        when(provider.isSourceDirectory()).thenReturn(false);
        when(provider.getMaxBytes()).thenReturn(1_000_000L);
        when(provider.getName(anyString())).thenReturn("Old chair");
        when(provider.reindexFromSource()).thenAnswer(i -> {
            this.record("provider.reindexFromSource() -> " + this.deltaSize + " changed");
            List<FurnidataEntry> delta = new ArrayList<>();
            for (int n = 0; n < this.deltaSize; n++) {
                delta.add(new FurnidataEntry(4000 + n, "chair_" + n, FurnitureType.FLOOR, "n", "d"));
            }
            return delta;
        });

        Item item = mock(Item.class, withSettings().name("item"));
        when(item.getName()).thenReturn("chair_gold");
        when(item.getSpriteId()).thenReturn(4000);
        when(item.getType()).thenReturn(FurnitureType.FLOOR);
        ItemManager items = mock(ItemManager.class);
        when(items.getItem(anyInt())).thenAnswer(i -> this.itemThere ? item : null);
        doAnswer(i -> this.record("items.loadItems()")).when(items).loadItems();

        UserManager users = mock(UserManager.class);
        when(users.getOnlineUsers()).thenAnswer(i -> {
            ConcurrentHashMap<Integer, User> online = new ConcurrentHashMap<>();
            online.put(ADMIN_ID, this.client.getUser());
            return online;
        });

        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getFurnitureTextProvider()).thenAnswer(i -> this.providerThere ? provider : null);
        when(environment.getItemManager()).thenReturn(items);
        when(environment.getUserManager()).thenReturn(users);

        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getValue(anyString(), anyString()))
                .thenAnswer(i -> this.config.getOrDefault(i.<String>getArgument(0), i.getArgument(1)));
        when(configuration.getInt(anyString(), anyInt())).thenAnswer(i -> {
            String value = this.config.get(i.<String>getArgument(0));
            try {
                return value == null ? i.getArgument(1) : Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return i.getArgument(1);
            }
        });

        Database database = mock(Database.class);
        when(database.getDataSource()).thenReturn(mock(HikariDataSource.class));

        MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
        emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
        emulator.when(Emulator::getConfig).thenReturn(configuration);
        emulator.when(Emulator::getDatabase).thenReturn(database);
        this.statics.add(emulator);

        MockedStatic<FurnidataEntryBuilder> builder = mockStatic(FurnidataEntryBuilder.class);
        builder.when(() -> FurnidataEntryBuilder.build(any(), any(), any()))
                .thenAnswer(i -> "{entry " + i.getArgument(1) + " / " + i.getArgument(2) + "}");
        this.statics.add(builder);

        MockedStatic<FurnidataAuditLog> audit = mockStatic(FurnidataAuditLog.class);
        audit.when(() -> FurnidataAuditLog.record(anyInt(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(i -> this.record("audit(" + i.getArgument(1) + ", " + i.getArgument(2) + ", '"
                        + i.getArgument(3) + "' -> '" + i.getArgument(4) + "', '" + i.getArgument(5) + "' -> '"
                        + i.getArgument(6) + "')"));
        this.statics.add(audit);

        this.constructions.add(mockConstruction(FurnidataWriter.class, (writer, context) -> {
            when(writer.withRemovalGuard(anyInt(), anyDouble(), anyBoolean())).thenReturn(writer);
            when(writer.write(anyString(), any(), any())).thenAnswer(i -> {
                this.record("writer.write(" + i.getArgument(0) + ", '" + i.getArgument(1) + "', '" + i.getArgument(2)
                        + "') -> " + this.entryThere);
                return this.entryThere;
            });
            when(writer.create(anyString(), anyInt(), any(), anyString(), anyString()))
                    .thenAnswer(i -> {
                        this.record("writer.create(" + i.getArgument(0) + ", " + i.getArgument(1) + ", "
                                + i.getArgument(3) + ", tier " + i.getArgument(4) + ") -> " + this.createResult);
                        return this.createResult;
                    });
            when(writer.writeStructure(anyString(), any())).thenAnswer(i -> {
                this.record("writer.writeStructure(" + i.getArgument(0) + ", " + i.getArgument(1) + ") -> "
                        + this.structureChanges);
                return this.structureChanges;
            });
        }));
        this.constructions.add(mockConstruction(FurniEditorRepository.class, (repository, context) -> {
            when(repository.findClassname(anyInt()))
                    .thenAnswer(i -> this.classnameKnown ? Optional.of("chair_gold") : Optional.empty());
            doAnswer(i -> {
                        this.record(
                                "repository.updatePublicName(" + i.getArgument(0) + ", '" + i.getArgument(1) + "')");
                        if (this.mirrorFails) throw new java.sql.SQLException("items_base locked");
                        return null;
                    })
                    .when(repository)
                    .updatePublicName(anyInt(), anyString());
        }));
        this.composer(FurniEditorResultComposer.class, "FurniEditorResult");
        this.composer(FurnitureDataReloadComposer.class, "FurnitureDataReload");
    }

    @AfterEach
    void tearDown() {
        this.constructions.forEach(MockedConstruction::close);
        for (int i = this.statics.size() - 1; i >= 0; i--) this.statics.get(i).close();
    }

    // ---------------------------------------------------------------- who may save what

    @Test
    void gates() throws Exception {
        this.fresh();
        this.permitted = false;
        this.save("gate / no permission", ITEM_ID, "{\"name\":\"Gold chair\"}");

        this.fresh();
        this.save("gate / too soon after the last save", ITEM_ID, "{\"name\":\"Gold chair\"}");
        this.save("gate / too soon after the last save, second", ITEM_ID, "{\"name\":\"Gold chair\"}");

        this.fresh();
        this.save("gate / not JSON", ITEM_ID, "{nope");

        this.fresh();
        this.save("gate / a JSON array", ITEM_ID, "[1]");

        this.fresh();
        this.save("gate / no item id", 0, "{\"name\":\"Gold chair\"}");

        this.fresh();
        this.save("gate / a bad structure value", ITEM_ID, "{\"structure\":{\"xdim\":99}}");

        this.fresh();
        this.save("gate / nothing to change", ITEM_ID, "{}");

        this.fresh();
        this.classnameKnown = false;
        this.save("gate / an unknown item", ITEM_ID, "{\"name\":\"Gold chair\"}");

        this.fresh();
        this.providerThere = false;
        this.save("gate / no furnidata source", ITEM_ID, "{\"name\":\"Gold chair\"}");

        this.fresh();
        this.readOnly = true;
        this.save("gate / a furnidata read from a URL", ITEM_ID, "{\"name\":\"Gold chair\"}");
    }

    // ---------------------------------------------------------------- the texts

    @Test
    void texts() throws Exception {
        this.fresh();
        this.save("text / name and description", ITEM_ID, "{\"name\":\"Gold chair\",\"description\":\"Shiny\"}");

        this.fresh();
        this.save("text / only a name", ITEM_ID, "{\"name\":\"Gold chair\"}");

        this.fresh();
        this.save("text / only a description", ITEM_ID, "{\"description\":\"Shiny\"}");

        this.fresh();
        this.save("text / a name that is null", ITEM_ID, "{\"name\":null,\"description\":\"Shiny\"}");

        this.fresh();
        this.save("text / a name that is an object", ITEM_ID, "{\"name\":{\"a\":1}}");

        this.fresh();
        this.mirrorFails = true;
        this.save("text / the public name cannot be mirrored", ITEM_ID, "{\"name\":\"Gold chair\"}");
    }

    // ---------------------------------------------------------------- creating a missing entry

    @Test
    void upsert() throws Exception {
        for (FurnidataWriter.CreateResult result : FurnidataWriter.CreateResult.values()) {
            this.fresh();
            this.entryThere = false;
            this.createResult = result;
            this.save("upsert / " + result, ITEM_ID, "{\"name\":\"Gold chair\",\"description\":\"Shiny\"}");
        }

        this.fresh();
        this.entryThere = false;
        this.itemThere = false;
        this.save("upsert / the item left the item manager", ITEM_ID, "{\"name\":\"Gold chair\"}");
    }

    // ---------------------------------------------------------------- structure and the reload sent to clients

    @Test
    void structureAndReload() throws Exception {
        this.fresh();
        this.save("structure / written", ITEM_ID, "{\"structure\":{\"xdim\":2,\"canstandon\":true}}");

        this.fresh();
        this.structureChanges = false;
        this.save("structure / nothing changed", ITEM_ID, "{\"structure\":{\"xdim\":2}}");

        this.fresh();
        this.structureChanges = false;
        this.save(
                "structure / nothing changed with a text edit",
                ITEM_ID,
                "{\"name\":\"Gold chair\",\"description\":\"Shiny\",\"structure\":{\"xdim\":2}}");

        this.fresh();
        this.deltaSize = 0;
        this.save("reload / no entry changed", ITEM_ID, "{\"name\":\"Gold chair\",\"description\":\"Shiny\"}");

        this.fresh();
        this.config.put("items.furnidata.delta.cap", "1");
        this.deltaSize = 2;
        this.save(
                "reload / more changes than the delta cap",
                ITEM_ID,
                "{\"name\":\"Gold chair\",\"description\":\"Shiny\"}");

        this.fresh();
        this.config.put("items.furnidata.delta.cap", "many");
        this.save(
                "reload / a delta cap that is not a number",
                ITEM_ID,
                "{\"name\":\"Gold chair\",\"description\":\"Shiny\"}");
    }

    // ---------------------------------------------------------------- the harness

    private void fresh() throws Exception {
        this.trace.clear();
        this.config.clear();
        this.recording = false;
        this.permitted = true;
        this.classnameKnown = true;
        this.providerThere = true;
        this.readOnly = false;
        this.entryThere = true;
        this.createResult = FurnidataWriter.CreateResult.CREATED;
        this.itemThere = true;
        this.structureChanges = true;
        this.deltaSize = 1;
        this.mirrorFails = false;

        Field lastCall = FurniEditorUpdateFurnidataEvent.class.getDeclaredField("LAST_CALL");
        lastCall.setAccessible(true);
        ((Map<?, ?>) lastCall.get(null)).clear();

        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(ADMIN_ID);
        User user = mock(User.class, withSettings().name("admin"));
        when(user.getUserInfo()).thenReturn(info);
        when(user.hasPermission(anyString()))
                .thenAnswer(i -> this.permitted && Permission.ACC_CATALOGFURNI.equals(i.getArgument(0)));
        this.client = mock(GameClient.class);
        when(this.client.getUser()).thenReturn(user);
        when(user.getClient()).thenReturn(this.client);
        doAnswer(i -> this.record("admin <- " + this.label(i.getArgument(0))))
                .when(this.client)
                .sendResponse(any(MessageComposer.class));
    }

    private void save(String name, int itemId, String json) {
        this.trace.clear();
        ByteBuf buffer = Unpooled.buffer();
        buffer.writeInt(itemId);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        buffer.writeShort(bytes.length);
        buffer.writeBytes(bytes);
        FurniEditorUpdateFurnidataEvent handler = new FurniEditorUpdateFurnidataEvent();
        handler.client = this.client;
        handler.packet = new ClientMessage(Incoming.FurniEditorUpdateFurnidataEvent, buffer);

        this.recording = true;
        try {
            handler.handle();
        } catch (Exception e) {
            this.record("handle threw " + e.getClass().getSimpleName());
        }
        this.recording = false;

        this.check(name, String.join("\n", this.trace));
    }

    private Object record(String line) {
        if (this.recording) this.trace.add(line);
        return null;
    }

    private <T> void composer(Class<T> type, String name) {
        this.constructions.add(mockConstruction(type, (composer, context) -> {
            String text =
                    name + "(" + context.arguments().stream().map(this::label).collect(Collectors.joining(", ")) + ")";
            this.labels.put(composer, text);
            if (composer instanceof MessageComposer messageComposer) {
                ServerMessage message = mock(ServerMessage.class);
                this.labels.put(message, text);
                when(messageComposer.compose()).thenReturn(message);
            }
        }));
    }

    private String label(Object value) {
        if (value == null) return "null";
        String known = this.labels.get(value);
        if (known != null) return known;
        if (value instanceof List<?> list) return list.size() + " entries";
        return String.valueOf(value);
    }

    // ---------------------------------------------------------------- the expected traces

    private static final String UPDATE_PROPERTY = "polaris.furnidataUpdateTraces.update";
    private static final Path TRACES = Path.of("src/test/resources/furnieditor/furnidata-update-traces.txt");
    private static final Map<String, String> RECORDING = new ConcurrentSkipListMap<>();

    private void check(String name, String trace) {
        if (Boolean.getBoolean(UPDATE_PROPERTY)) {
            RECORDING.put(name, trace);
            return;
        }

        assertEquals(expectedTraces().get(name), trace, name);
    }

    @AfterAll
    static void writeRecording() throws Exception {
        if (!Boolean.getBoolean(UPDATE_PROPERTY)) return;

        StringBuilder text = new StringBuilder();
        new TreeMap<>(RECORDING)
                .forEach((name, lines) -> text.append("== ")
                        .append(name)
                        .append('\n')
                        .append(lines)
                        .append("\n\n"));
        Files.createDirectories(TRACES.getParent());
        Files.writeString(TRACES, text.toString());
    }

    private static Map<String, String> expectedTraces() {
        try {
            Map<String, String> traces = new TreeMap<>();
            String name = null;
            List<String> lines = new ArrayList<>();
            for (String line : Files.readAllLines(TRACES)) {
                if (line.startsWith("== ")) {
                    if (name != null) traces.put(name, String.join("\n", lines).strip());
                    name = line.substring(3);
                    lines.clear();
                } else {
                    lines.add(line);
                }
            }
            if (name != null) traces.put(name, String.join("\n", lines).strip());
            return traces;
        } catch (Exception e) {
            throw new IllegalStateException("Missing " + TRACES + "; record it with -D" + UPDATE_PROPERTY + "=true", e);
        }
    }
}
