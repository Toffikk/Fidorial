package fr.euphyllia.fidorial.server.codecs.networking;

import fr.euphyllia.fidorial.server.network.serialization.CodecAwarePacketBuffer;
import fr.euphyllia.fidorial.server.registry.ServerRegistry;
import fr.fidorial.registry.Reference;
import fr.fidorial.registry.RegistryKey;
import fr.fidorial.registry.TypedKey;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;

/**
 * Codecs for registry entries, which need a {@link CodecAwarePacketBuffer}.
 */
public final class RegistryNetworkCodecs {

    private RegistryNetworkCodecs() {
        throw new UnsupportedOperationException("RegistryNetworkCodecs cannot be instantiated.");
    }

    /**
     * An entry of {@code registry} sent as its network ID.
     */
    public static <T> NetworkCodec<CodecAwarePacketBuffer, TypedKey<T>> id(final RegistryKey<T> registry) {
        return NetworkCodec.of(
                buf -> {
                    final int id = buf.readVarInt();
                    final TypedKey<T> key = registryOf(buf, registry).byNetworkId(id);
                    if (key == null) {
                        throw new DecoderException("Unknown " + registry.key().asString() + " network ID " + id);
                    }
                    return key;
                },
                (buf, key) -> {
                    final int id = registryOf(buf, registry).networkId(key);
                    if (id < 0) {
                        throw new EncoderException(key.key().asString() + " is not in " + registry.key().asString());
                    }
                    buf.writeVarInt(id);
                });
    }

    /// A reference to an entry of `registry`: its network ID plus one, or `0` followed by the value inline.
    public static <T> NetworkCodec<CodecAwarePacketBuffer, Reference<T>> reference(final RegistryKey<T> registry, final NetworkCodec<? super CodecAwarePacketBuffer, T> inline) {
        return NetworkCodec.of(
                buf -> {
                    final int raw = buf.readVarInt();
                    if (raw == 0) {
                        return Reference.inline(inline.read(buf));
                    }
                    final TypedKey<T> key = registryOf(buf, registry).byNetworkId(raw - 1);
                    if (key == null) {
                        throw new DecoderException("Unknown " + registry.key().asString() + " network ID " + (raw - 1));
                    }
                    return key;
                },
                (buf, reference) -> {
                    switch (reference) {
                        case final TypedKey<T> key -> {
                            final int raw = registryOf(buf, registry).networkId(key);
                            if (raw < 0) {
                                throw new EncoderException(key.key().asString() + " is not in " + registry.key().asString());
                            }
                            buf.writeVarInt(raw + 1);
                        }
                        case Reference.Inline<T>(final T value) -> {
                            buf.writeVarInt(0);
                            inline.write(buf, value);
                        }
                    }
                });
    }

    private static <T> ServerRegistry<T> registryOf(final CodecAwarePacketBuffer buf, final RegistryKey<T> registry) {
        return buf.registries().registry(registry);
    }
}
