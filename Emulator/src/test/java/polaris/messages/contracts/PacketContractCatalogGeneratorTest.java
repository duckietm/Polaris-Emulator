package polaris.messages.contracts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PacketContractCatalogGeneratorTest {
    @Test
    void acceptsAJavaPrefixWhenTypeScriptOnlyAddsTrailingOptionalFields() {
        assertTrue(PacketContractCatalogGenerator.signaturesCompatible(
                List.of("int"), List.of("int", "optional<bytesAvailable:[string]>")));
    }

    @Test
    void unfoldsTheTrailingBlockTheClientReadsWhileBytesAreLeft() {
        PacketContractCatalogGenerator generator = new PacketContractCatalogGenerator(
                Path.of("..").toAbsolutePath().normalize());

        // WIRED_CLICK_USER_RESPONSE and seven more: the server always sends the block, the client reads it only while
        // bytes are left so that it also accepts older servers. They were set aside as wire mismatches.
        List<JsonObject> blockOfRows = fields("""
                [
                  {"type": "int"},
                  {"type": "boolean"},
                  {"type": "optional", "controller": "bytesAvailable", "fields": [
                    {"type": "list", "countType": "int", "item": [
                      {"type": "int"}, {"type": "string"}, {"type": "boolean"}
                    ]}
                  ]}
                ]
                """);
        List<JsonObject> blockInsideABlock = fields("""
                [
                  {"type": "int"},
                  {"type": "optional", "controller": "bytesAvailable", "fields": [
                    {"type": "string"},
                    {"type": "optional", "controller": "bytesAvailable", "fields": [{"type": "boolean"}]}
                  ]}
                ]
                """);

        assertEquals(
                List.of("int", "boolean", "list<int:[int, string, boolean]>"),
                generator.alwaysSentSignature(blockOfRows));
        assertEquals(List.of("int", "string", "boolean"), generator.alwaysSentSignature(blockInsideABlock));
    }

    @Test
    void keepsABlockThatAFlagControlsOrThatIsNotTheLastField() {
        PacketContractCatalogGenerator generator = new PacketContractCatalogGenerator(
                Path.of("..").toAbsolutePath().normalize());
        List<JsonObject> blockUnderAFlag = fields("""
                [
                  {"type": "int"},
                  {"type": "optional", "controller": "hasFigure", "fields": [{"type": "string"}]}
                ]
                """);
        List<JsonObject> blockInTheMiddle = fields("""
                [
                  {"type": "optional", "controller": "bytesAvailable", "fields": [{"type": "string"}]},
                  {"type": "int"}
                ]
                """);

        assertEquals(List.of("int", "optional<hasFigure:[string]>"), generator.alwaysSentSignature(blockUnderAFlag));
        assertEquals(
                List.of("optional<bytesAvailable:[string]>", "int"), generator.alwaysSentSignature(blockInTheMiddle));
    }

    private static List<JsonObject> fields(String json) {
        List<JsonObject> result = new ArrayList<>();
        JsonParser.parseString(json).getAsJsonArray().forEach(field -> result.add(field.getAsJsonObject()));
        return result;
    }

    @Test
    void writesNestedTypeScriptFieldsInTheJavaSignatureText() {
        PacketContractCatalogGenerator generator = new PacketContractCatalogGenerator(
                Path.of("..").toAbsolutePath().normalize());

        // An optional in the middle of a packet (HOUSEKEEPING_SEND_HOTEL_ALERT) used to be compared as raw JSON
        // against Java's optional<...> text, so the packet was reported as a wire mismatch.
        assertEquals(
                generator.signature(new OptionalSchema("recipient", List.of(new ScalarSchema("string", "recipient")))),
                generator.signature(JsonParser.parseString("{\"type\":\"optional\",\"controller\":\"recipient\","
                                + "\"fields\":[{\"type\":\"string\",\"name\":\"recipient\"}]}")
                        .getAsJsonObject()));
        assertEquals(
                generator.signature(new ListSchema("int", List.of(new ScalarSchema("int", "id")))),
                generator.signature(JsonParser.parseString(
                                "{\"type\":\"list\",\"countType\":\"int\",\"item\":[{\"type\":\"int\",\"name\":\"x\"}]}")
                        .getAsJsonObject()));
        assertEquals(
                generator.signature(new VariantSchema(
                        "kind",
                        Map.of(
                                "1", List.of(new ScalarSchema("int", "a")),
                                "2", List.of(new ScalarSchema("string", "b"))))),
                generator.signature(JsonParser.parseString("{\"type\":\"variant\",\"discriminator\":\"kind\","
                                + "\"branches\":{\"2\":[{\"type\":\"string\"}],\"1\":[{\"type\":\"int\"}]}}")
                        .getAsJsonObject()));
    }

    @Test
    void extractsTheCompleteJavaPacketInventory() throws Exception {
        Path repositoryRoot = Path.of("..").toAbsolutePath().normalize();
        PacketContractCatalogGenerator generator = new PacketContractCatalogGenerator(repositoryRoot);

        var inventory = generator.javaInventory();

        assertTrue(inventory.size() > 800);
        assertTrue(inventory.stream().anyMatch(packet -> packet.header() == 412));
        assertTrue(inventory.stream().anyMatch(packet -> !packet.fields().isEmpty()));
        assertTrue(inventory.stream().anyMatch(packet -> packet.unsupportedReason() != null));

        String destination = System.getenv("PACKET_CONTRACT_JAVA_INVENTORY");
        if (destination != null && !destination.isBlank()) {
            generator.writeJavaInventory(Path.of(destination));
        }

        String typescriptInventory = System.getenv("PACKET_CONTRACT_TYPESCRIPT_INVENTORY");
        if (typescriptInventory != null && !typescriptInventory.isBlank()) {
            String json = generator.generate(Path.of(typescriptInventory));
            PacketContractManifest manifest = new PacketContractManifestLoader().parse(json);
            assertTrue(manifest.contracts().size() > 500);
            assertTrue(manifest.unpaired().size() > 100);
            assertTrue(manifest.exemptions().size() > 250);

            String emulatorManifest = System.getenv("PACKET_CONTRACT_EMULATOR_MANIFEST");
            String rendererManifest = System.getenv("PACKET_CONTRACT_RENDERER_MANIFEST");
            if (emulatorManifest != null && rendererManifest != null) {
                generator.writeManifest(
                        Path.of(typescriptInventory), Path.of(emulatorManifest), Path.of(rendererManifest));
            }
        }
    }
}
