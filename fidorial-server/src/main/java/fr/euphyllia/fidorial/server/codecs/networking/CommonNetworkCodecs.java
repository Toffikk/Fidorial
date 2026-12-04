package fr.euphyllia.fidorial.server.codecs.networking;

import com.google.common.base.Preconditions;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.JsonOps;
import fr.euphyllia.fidorial.server.codecs.CommonCodecs;
import fr.euphyllia.fidorial.server.codecs.adventure.ComponentCodecs;
import fr.euphyllia.fidorial.server.codecs.adventure.NbtCodecs;
import fr.euphyllia.fidorial.server.network.protocol.packet.util.PositionData;
import fr.euphyllia.fidorial.server.network.serialization.PacketBuffer;
import fr.fidorial.math.Position;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

public final class CommonNetworkCodecs {

    private CommonNetworkCodecs() {
        throw new UnsupportedOperationException("CommonNetworkCodecs cannot be instantiated.");
    }

    /**
     * Codecs for protocol primitives and the small composites built from them.
     */
    public static final class PrimitiveCodecs {

        private static final Encoder<byte[]> BYTES = Codec.BYTE_BUFFER.comap(ByteBuffer::wrap);

        public static final NetworkCodec<PacketBuffer, Boolean> BOOL = NetworkCodec.of(PacketBuffer::readBoolean, PacketBuffer::writeBoolean, Codec.BOOL);
        public static final NetworkCodec<PacketBuffer, Byte> BYTE = NetworkCodec.of(PacketBuffer::readByte, PacketBuffer::writeByte, Codec.BYTE);
        public static final NetworkCodec<PacketBuffer, Integer> UNSIGNED_BYTE = NetworkCodec.of(PacketBuffer::readUByte, PacketBuffer::writeByte, Codec.INT);
        public static final NetworkCodec<PacketBuffer, Short> SHORT = NetworkCodec.of(PacketBuffer::readShort, PacketBuffer::writeShort, Codec.SHORT);
        public static final NetworkCodec<PacketBuffer, Integer> UNSIGNED_SHORT = NetworkCodec.of(PacketBuffer::readUShort, PacketBuffer::writeShort, Codec.INT);
        public static final NetworkCodec<PacketBuffer, Integer> INT = NetworkCodec.of(PacketBuffer::readInt, PacketBuffer::writeInt, Codec.INT);
        public static final NetworkCodec<PacketBuffer, Integer> VAR_INT = NetworkCodec.of(PacketBuffer::readVarInt, PacketBuffer::writeVarInt, Codec.INT);
        public static final NetworkCodec<PacketBuffer, Long> LONG = NetworkCodec.of(PacketBuffer::readLong, PacketBuffer::writeLong, Codec.LONG);
        public static final NetworkCodec<PacketBuffer, Long> VAR_LONG = NetworkCodec.of(PacketBuffer::readVarLong, PacketBuffer::writeVarLong, Codec.LONG);
        public static final NetworkCodec<PacketBuffer, Float> FLOAT = NetworkCodec.of(PacketBuffer::readFloat, PacketBuffer::writeFloat, Codec.FLOAT);
        public static final NetworkCodec<PacketBuffer, Double> DOUBLE = NetworkCodec.of(PacketBuffer::readDouble, PacketBuffer::writeDouble, Codec.DOUBLE);
        public static final NetworkCodec<PacketBuffer, UUID> UUID = NetworkCodec.of(PacketBuffer::readUuid, PacketBuffer::writeUuid, CommonCodecs.UUID_STRING_CODEC);

        /**
         * A rotation in degrees, packed into one byte.
         */
        public static final NetworkCodec<PacketBuffer, Float> ANGLE =
                NetworkCodec.of(buf -> buf.readByte() * 360f / 256f, PacketBuffer::writeAngle, Codec.FLOAT);

        /**
         * A VarInt length followed by the bytes.
         */
        public static final NetworkCodec<PacketBuffer, byte[]> BYTE_ARRAY = byteArray(Integer.MAX_VALUE);

        /**
         * Every byte left in the packet, unprefixed; only valid as the last field.
         */
        public static final NetworkCodec<PacketBuffer, byte[]> REMAINING_BYTES =
                NetworkCodec.of(PacketBuffer::readRemainingBytes, PacketBuffer::writeRawBytes, BYTES);

        /**
         * A VarInt size followed by VarInts.
         */
        public static final NetworkCodec<PacketBuffer, int[]> VAR_INT_ARRAY = NetworkCodec.of(
                buf -> {
                    final int[] values = new int[buf.readVarInt()];
                    for (int i = 0; i < values.length; i++) {
                        values[i] = buf.readVarInt();
                    }
                    return values;
                },
                PacketBuffer::writeVarIntArray,
                Codec.INT_STREAM.comap(Arrays::stream));

        /**
         * A VarInt size followed by longs.
         */
        public static final NetworkCodec<PacketBuffer, long[]> LONG_ARRAY = NetworkCodec.of(
                buf -> {
                    final long[] values = new long[buf.readVarInt()];
                    for (int i = 0; i < values.length; i++) {
                        values[i] = buf.readLong();
                    }
                    return values;
                },
                PacketBuffer::writeLongArray,
                Codec.LONG_STREAM.comap(Arrays::stream));

        /**
         * A bit set sent as its longs.
         */
        public static final NetworkCodec<PacketBuffer, BitSet> BIT_SET = NetworkCodec.of(
                PacketBuffer::readBitSet, PacketBuffer::writeBitSet, Codec.LONG_STREAM.comap(bits -> Arrays.stream(bits.toLongArray())));

        /**
         * A network NBT tag.
         */
        public static final NetworkEncoder<PacketBuffer, BinaryTag> NBT =
                NetworkEncoder.member((tag, buf) -> buf.writeNbt(tag), NbtCodecs.BINARY_TAG_CODEC);

        /**
         * A network NBT tag, or an end tag for {@code null}.
         */
        public static final NetworkEncoder<PacketBuffer, @Nullable BinaryTag> OPTIONAL_NBT =
                NetworkEncoder.member((tag, buf) -> buf.writeNbt(tag), DynamicEncoders.nullable(NbtCodecs.BINARY_TAG_CODEC));

        /**
         * A block position packed into one long.
         */
        public static final NetworkCodec<PacketBuffer, Position> BLOCK_POS =
                NetworkCodec.of(PacketBuffer::readPosition, (buf, pos) -> buf.writePosition(pos.blockX(), pos.blockY(), pos.blockZ()),
                        Codec.INT_STREAM.comap(pos -> IntStream.of(pos.blockX(), pos.blockY(), pos.blockZ())));

        /**
         * Three doubles.
         */
        public static final NetworkCodec<PacketBuffer, PositionData.Vec3D> VEC3D =
                NetworkCodec.of(PositionData.Vec3D::readFrom, (buf, vec) -> vec.writeTo(buf), PositionData.Vec3D.CODEC.dynamic());

        private PrimitiveCodecs() {
            throw new UnsupportedOperationException("PrimitiveCodecs cannot be instantiated.");
        }

        public static NetworkCodec<PacketBuffer, byte[]> byteArray(final int maxLength) {
            return NetworkCodec.of(buf -> buf.readByteArray(maxLength), PacketBuffer::writeByteArray, BYTES);
        }

        /**
         * Exactly {@code length} bytes, without a size prefix.
         */
        public static NetworkCodec<PacketBuffer, byte[]> fixedByteArray(final int length) {
            return NetworkCodec.of(buf -> buf.readFixedByteArray(length), (buf, data) -> {
                if (data.length != length) {
                    throw new IllegalArgumentException("Expected " + length + " bytes, got " + data.length);
                }
                buf.writeRawBytes(data);
            }, BYTES);
        }

        /**
         * A VarInt size followed by the elements.
         */
        public static <B extends PacketBuffer, T> NetworkCodec<B, List<T>> prefixedList(final NetworkCodec<B, T> element, final int maxSize) {
            return element.listOf(PacketBuffer::readVarInt, PacketBuffer::writeVarInt, maxSize);
        }

        /**
         * A boolean presence flag followed by the value when it isn't {@code null}.
         */
        public static <B extends PacketBuffer, T> NetworkEncoder<B, @Nullable T> prefixedNullable(final NetworkEncoder<B, T> value) {
            return value.nullable(PacketBuffer::writeBoolean);
        }

        /**
         * A VarInt size followed by the entries, each key followed by its value.
         */
        public static <B extends PacketBuffer, K, V> NetworkEncoder<B, Map<K, V>> prefixedMap(final NetworkEncoder<? super B, K> key, final NetworkEncoder<? super B, V> value) {
            return NetworkEncoder.member((entries, buf) -> {
                buf.writeVarInt(entries.size());
                for (final Map.Entry<K, V> entry : entries.entrySet()) {
                    key.write(buf, entry.getKey());
                    value.write(buf, entry.getValue());
                }
            }, DynamicEncoders.map(key.dynamic(), value.dynamic()));
        }

        /**
         * The value, or nothing when it is {@code null}.
         */
        public static <B extends PacketBuffer, T> NetworkEncoder<B, @Nullable T> unprefixedNullable(final NetworkEncoder<B, T> value) {
            return value.nullable((_, _) -> {
            });
        }

        /**
         * An enum constant sent as its ordinal, in a VarInt.
         */
        public static <E extends Enum<E>> NetworkCodec<PacketBuffer, E> enumByOrdinal(final Class<E> type) {
            final E[] values = type.getEnumConstants();
            Preconditions.checkArgument(values != null, "%s is not an enum", type);
            return VAR_INT.xmap(
                    ordinal -> {
                        if (ordinal < 0 || ordinal >= values.length) {
                            throw new IllegalArgumentException(type.getSimpleName() + " ordinal " + ordinal + " out of range");
                        }
                        return values[ordinal];
                    },
                    Enum::ordinal);
        }

        /**
         * A boolean presence flag followed by the value when present.
         */
        public static <B extends PacketBuffer, T> NetworkCodec<B, Optional<T>> prefixedOptional(final NetworkCodec<B, T> value) {
            return value.optional(PacketBuffer::readBoolean, PacketBuffer::writeBoolean);
        }
    }

    /**
     * Codecs for string-like values, such as {@linkplain String} itself and {@linkplain Key}.
     */
    public static final class StringLikeCodecs {

        /**
         * The protocol's default maximum string length, in characters.
         */
        public static final int MAX_STRING_LENGTH = 32767;

        public static final NetworkCodec<PacketBuffer, String> STRING = string(MAX_STRING_LENGTH);

        /**
         * A key sent as one {@code namespace:value} string.
         */
        public static final NetworkCodec<PacketBuffer, Key> KEY = STRING.xmap(Key::key, Key::asString);

        /**
         * A key sent as two strings, namespace then value.
         */
        public static final NetworkCodec<PacketBuffer, Key> SPLIT_KEY = splitKey(MAX_STRING_LENGTH);

        /**
         * A VarInt size followed by the keys.
         */
        public static final NetworkCodec<PacketBuffer, Key[]> KEY_ARRAY = NetworkCodec.of(
                buf -> {
                    final Key[] keys = new Key[buf.readVarInt()];
                    for (int i = 0; i < keys.length; i++) {
                        keys[i] = buf.readKey();
                    }
                    return keys;
                },
                PacketBuffer::writeKeyArray,
                CommonCodecs.KEY_CODEC.listOf().comap(Arrays::asList));

        private StringLikeCodecs() {
            throw new UnsupportedOperationException("StringLikeCodecs cannot be instantiated.");
        }

        public static NetworkCodec<PacketBuffer, String> string(final int maxLength) {
            return NetworkCodec.of(
                    buf -> buf.readString(maxLength),
                    (buf, value) -> {
                        if (value.length() > maxLength) {
                            throw new IllegalArgumentException("string length " + value.length() + " exceeds " + maxLength);
                        }
                        buf.writeString(value);
                    },
                    Codec.STRING);
        }

        /**
         * A key sent as two strings, namespace then value, each at most {@code maxLength} characters.
         */
        public static NetworkCodec<PacketBuffer, Key> splitKey(final int maxLength) {
            final NetworkCodec<PacketBuffer, String> part = string(maxLength);
            return NetworkCodec.of(
                    buf -> {
                        final String namespace = part.read(buf);
                        final String value = part.read(buf);
                        return Key.key(namespace, value);
                    },
                    (buf, key) -> {
                        part.write(buf, key.namespace());
                        part.write(buf, key.value());
                    },
                    CommonCodecs.KEY_CODEC);
        }

        /**
         * A value sent as a JSON string, at most {@code maxLength} characters, through {@code codec}.
         */
        public static <T> NetworkCodec<PacketBuffer, T> json(final int maxLength, final Codec<T> codec) {
            final NetworkCodec<PacketBuffer, T> text = string(maxLength).xmap(
                    raw -> {
                        final JsonElement json;
                        try {
                            json = JsonParser.parseString(raw);
                        } catch (final JsonParseException e) {
                            throw new DecoderException("Malformed JSON: " + e.getMessage(), e);
                        }
                        return codec.parse(JsonOps.INSTANCE, json)
                                .getOrThrow(msg -> new DecoderException("Failed to decode JSON: " + msg));
                    },
                    value -> codec.encodeStart(JsonOps.INSTANCE, value)
                            .getOrThrow(msg -> new EncoderException("Failed to encode JSON: " + msg))
                            .toString());
            return NetworkCodec.of(text::read, text::write, codec);
        }
    }

    /**
     * Codecs for Adventure text.
     */
    public static final class TextCodecs {

        /**
         * The largest component NBT accepted when reading, in bytes.
         */
        public static final int MAX_COMPONENT_BYTES = 2_097_152;

        /**
         * The largest component JSON accepted, in characters.
         */
        public static final int MAX_COMPONENT_JSON_LENGTH = 262_144;

        /**
         * A component sent as network NBT.
         */
        public static final NetworkCodec<PacketBuffer, Component> COMPONENT =
                NetworkCodec.of(buf -> buf.readComponent(MAX_COMPONENT_BYTES), PacketBuffer::writeComponent, ComponentCodecs.COMPONENT_CODEC);

        /**
         * A component sent as a JSON string.
         */
        public static final NetworkCodec<PacketBuffer, Component> COMPONENT_JSON =
                StringLikeCodecs.json(MAX_COMPONENT_JSON_LENGTH, ComponentCodecs.COMPONENT_CODEC);

        private TextCodecs() {
            throw new UnsupportedOperationException("TextCodecs cannot be instantiated.");
        }
    }
}
