package fr.euphyllia.fidorial.server.network.protocol.packet;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import fr.euphyllia.fidorial.server.codecs.networking.NetworkEncoder;
import fr.euphyllia.fidorial.server.network.serialization.CodecAwarePacketBuffer;
import net.kyori.adventure.key.Key;

/**
 * @param <P> the packet type itself
 */
public interface ClientboundPacket<P extends ClientboundPacket<P>> {

    Key name();

    NetworkEncoder<? super CodecAwarePacketBuffer, P> codec();

    @SuppressWarnings("unchecked")
    default void write(final CodecAwarePacketBuffer buf) {
        codec().write(buf, (P) this);
    }

    /// Encodes the packet using the given [DynamicOps], through the [dynamic form][NetworkEncoder#dynamic()] of its codec.
    @SuppressWarnings("unchecked")
    default <O> DataResult<O> dynamic(final DynamicOps<O> ops) {
        return codec().dynamic().encodeStart(ops, (P) this);
    }
}
