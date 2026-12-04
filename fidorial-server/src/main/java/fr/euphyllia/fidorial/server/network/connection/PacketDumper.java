package fr.euphyllia.fidorial.server.network.connection;

import com.google.gson.FormattingStyle;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonWriter;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import fr.euphyllia.fidorial.server.codecs.RegistryOps;
import fr.euphyllia.fidorial.server.network.protocol.packet.ClientboundPacket;
import fr.euphyllia.fidorial.server.registry.RegistryModule;
import fr.fidorial.entity.player.profile.PlayerProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public final class PacketDumper {
    private static final ComponentLogger LOGGER = ComponentLogger.logger(PacketDumper.class);
    private static final @Nullable String DUMPED = System.getProperty("Fidorial.dumpPackets");
    private static final boolean DUMP_ALL = "all".equals(DUMPED);
    private static final Set<Key> DUMPED_KEYS = DUMPED == null || DUMP_ALL ? Set.of() : Arrays.stream(DUMPED.split(","))
            .map(key -> Key.key(key.strip()))
            .collect(Collectors.toUnmodifiableSet());
    private static final boolean ENABLED = DUMP_ALL || !DUMPED_KEYS.isEmpty();

    private static final FormattingStyle INLINE = FormattingStyle.COMPACT.withSpaceAfterSeparators(true);
    private static final TypeAdapter<JsonElement> ELEMENT = new Gson().getAdapter(JsonElement.class);
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(
            Thread.ofVirtual().name("fidorial-packet-dump").factory());

    private final RegistryOps<JsonElement> ops;
    private @Nullable Path file;
    private int sequence;

    public PacketDumper(final RegistryModule registries) {
        this.ops = new RegistryOps<>(JsonOps.INSTANCE, registries);
    }

    public void dump(final ClientboundPacket<?> packet, final ConnectionState state, final @Nullable PlayerProfile profile) {
        if (profile == null || !DUMP_ALL && !DUMPED_KEYS.contains(packet.name())) {
            return;
        }
        if (file == null) {
            file = Path.of("debug", "packets", profile.uuid() + "_" + FILE_TIME.format(LocalDateTime.now()) + ".json");
        }
        final JsonObject entry = new JsonObject();
        entry.addProperty("seq", ++sequence);
        entry.addProperty("state", state.name().toLowerCase(Locale.ROOT));
        entry.addProperty("packet", packet.name().asString());
        dynamic(packet).ifSuccess(data -> entry.add("data", data))
                .ifError(error -> {
                    entry.addProperty("error", error.message());
                    entry.addProperty("raw_data", packet.toString());
                });
        append(file, (sequence == 1 ? "[" : ",") + "\n" + toJson(entry).indent(2).stripTrailing());
    }

    // A dump must never keep the packet from being sent.
    private DataResult<JsonElement> dynamic(final ClientboundPacket<?> packet) {
        try {
            return packet.dynamic(ops);
        } catch (final RuntimeException failure) {
            return DataResult.error(failure::toString);
        }
    }

    private static String toJson(final JsonElement element) {
        final StringWriter text = new StringWriter();
        final JsonWriter out = new JsonWriter(text);
        out.setFormattingStyle(FormattingStyle.PRETTY);
        out.setSerializeNulls(false);
        try {
            write(out, element);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return text.toString();
    }

    private static void write(final JsonWriter out, final JsonElement element) throws IOException {
        switch (element) {
            case final JsonObject object -> {
                out.beginObject();
                for (final Map.Entry<String, JsonElement> field : object.entrySet()) {
                    out.name(field.getKey());
                    write(out, field.getValue());
                }
                out.endObject();
            }
            case final JsonArray array -> {
                out.beginArray();
                final FormattingStyle style = out.getFormattingStyle();
                if (array.asList().stream().allMatch(JsonElement::isJsonPrimitive)) {
                    out.setFormattingStyle(INLINE);
                }
                for (final JsonElement value : array) {
                    write(out, value);
                }
                out.endArray();
                out.setFormattingStyle(style);
            }
            default -> ELEMENT.write(out, element);
        }
    }

    public void close() {
        if (file != null) {
            append(file, "\n]\n");
        }
    }

    private static void append(final Path target, final String text) {
        WRITER.execute(() -> {
            try {
                Files.createDirectories(target.getParent());
                Files.writeString(target, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (final IOException e) {
                LOGGER.warn("Could not dump a packet to {}", target, e);
            }
        });
    }

    public static boolean dumpPackets() {
        return ENABLED;
    }
}
