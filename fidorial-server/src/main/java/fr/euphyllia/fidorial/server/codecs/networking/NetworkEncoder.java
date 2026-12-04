package fr.euphyllia.fidorial.server.codecs.networking;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;

/**
 * Writes values of type {@code T} to a buffer of type {@code B}; the write half of a {@link NetworkCodec}.
 * <p>
 * Records are composed field by field, in wire order:
 * <pre>
 * {@code
 * NetworkEncoder.field(PrimitiveCodecs.VAR_INT, Packet::entityId)
 *         .then(PrimitiveCodecs.BOOL, Packet::onGround);
 * }
 * </pre>
 */
// NullAway loses the nullness of type arguments through wildcards and lambdas
@SuppressWarnings("NullAway")
@FunctionalInterface
public interface NetworkEncoder<B, T extends @Nullable Object> {

    void write(B buf, T value);

    /// The returned encoder writes values for a [DynamicOps] instance.
    /// Doesn't support encoders that only write to buffers.
    default Encoder<T> dynamic() {
        return DynamicEncoders.none();
    }

    /// The encoder writes nothing, and its [dynamic form][#dynamic()] is an empty map.
    static <B, R> NetworkEncoder<B, R> unit() {
        return new FieldsEncoder<>(List.of());
    }

    /**
     * One field of {@code R}.
     */
    static <B, R, A extends @Nullable Object> NetworkEncoder<B, R> field(final NetworkEncoder<? super B, A> encoder, final Function<? super R, ? extends A> getter) {
        return new FieldsEncoder<>(List.of(FieldsEncoder.Part.field(null, encoder, getter)));
    }

    static <B, R, A extends @Nullable Object> NetworkEncoder<B, R> field(final String key, final NetworkEncoder<? super B, A> encoder, final Function<? super R, ? extends A> getter) {
        return new FieldsEncoder<>(List.of(FieldsEncoder.Part.field(key, encoder, getter)));
    }

    /**
     * Writes {@code constant} whatever the value.
     */
    static <B, R, A extends @Nullable Object> NetworkEncoder<B, R> constant(final NetworkEncoder<? super B, A> encoder, final A constant) {
        return new FieldsEncoder<>(List.of(FieldsEncoder.Part.constant(null, encoder, constant)));
    }

    static <B, R, A extends @Nullable Object> NetworkEncoder<B, R> constant(final String key, final NetworkEncoder<? super B, A> encoder, final A constant) {
        return new FieldsEncoder<>(List.of(FieldsEncoder.Part.constant(key, encoder, constant)));
    }

    /**
     * Delegates to a write method of the value, for shapes that don't compose field by field.
     */
    static <B, R> NetworkEncoder<B, R> member(final BiConsumer<? super R, ? super B> writer) {
        return (buf, value) -> writer.accept(value, buf);
    }

    static <B, R> NetworkEncoder<B, R> member(final BiConsumer<? super R, ? super B> writer, final Encoder<R> dynamic) {
        return new NetworkEncoder<>() {
            @Override
            public void write(final B buf, final R value) {
                writer.accept(value, buf);
            }

            @Override
            public Encoder<R> dynamic() {
                return dynamic;
            }
        };
    }

    /// The encoder writes each value with the encoder {@code encoder} picks for it.
    static <B, T> NetworkEncoder<B, T> dispatch(final Function<? super T, ? extends NetworkEncoder<? super B, ? extends T>> encoder) {
        return member((value, buf) -> picked(encoder, value).write(buf, value), new Encoder<>() {
            @Override
            public <O> DataResult<O> encode(final T input, final DynamicOps<O> ops, final O prefix) {
                return picked(encoder, input).dynamic().encode(input, ops, prefix);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <B, T> NetworkEncoder<? super B, T> picked(final Function<? super T, ? extends NetworkEncoder<? super B, ? extends T>> encoder, final T value) {
        return (NetworkEncoder<? super B, T>) encoder.apply(value);
    }

    /**
     * This, then one more field of {@code R}, which may narrow {@code T}, e.g. after {@link #constant}.
     */
    default <R extends T, S extends B, A extends @Nullable Object> NetworkEncoder<S, R> then(final NetworkEncoder<? super S, A> encoder, final Function<? super R, ? extends A> getter) {
        return FieldsEncoder.then(this, FieldsEncoder.Part.field(null, encoder, getter));
    }

    default <R extends T, S extends B, A extends @Nullable Object> NetworkEncoder<S, R> then(final String key, final NetworkEncoder<? super S, A> encoder, final Function<? super R, ? extends A> getter) {
        return FieldsEncoder.then(this, FieldsEncoder.Part.field(key, encoder, getter));
    }

    /**
     * This, then {@code constant}.
     */
    default <S extends B, A extends @Nullable Object> NetworkEncoder<S, T> thenConstant(final NetworkEncoder<? super S, A> encoder, final A constant) {
        return FieldsEncoder.then(this, FieldsEncoder.Part.constant(null, encoder, constant));
    }

    default <S extends B, A extends @Nullable Object> NetworkEncoder<S, T> thenConstant(final String key, final NetworkEncoder<? super S, A> encoder, final A constant) {
        return FieldsEncoder.then(this, FieldsEncoder.Part.constant(key, encoder, constant));
    }

    default <U extends @Nullable Object> NetworkEncoder<B, U> comap(final Function<? super U, ? extends T> from) {
        return new NetworkEncoder<>() {
            @Override
            public void write(final B buf, final U value) {
                NetworkEncoder.this.write(buf, from.apply(value));
            }

            @Override
            public Encoder<U> dynamic() {
                return NetworkEncoder.this.dynamic().comap(from);
            }
        };
    }

    /**
     * A presence flag followed by the value when it isn't {@code null}.
     */
    default NetworkEncoder<B, @Nullable T> nullable(final BiConsumer<? super B, Boolean> writePresent) {
        return new NetworkEncoder<>() {
            @Override
            public void write(final B buf, final @Nullable T value) {
                writePresent.accept(buf, value != null);
                if (value != null) {
                    NetworkEncoder.this.write(buf, value);
                }
            }

            @Override
            public Encoder<@Nullable T> dynamic() {
                return DynamicEncoders.nullable(NetworkEncoder.this.dynamic());
            }
        };
    }

    /**
     * A size followed by the elements.
     */
    default NetworkEncoder<B, List<T>> listOf(final ObjIntConsumer<? super B> writeSize) {
        return new NetworkEncoder<>() {
            @Override
            public void write(final B buf, final List<T> values) {
                writeSize.accept(buf, values.size());
                for (final T value : values) {
                    NetworkEncoder.this.write(buf, value);
                }
            }

            @Override
            public Encoder<List<T>> dynamic() {
                return DynamicEncoders.list(NetworkEncoder.this.dynamic());
            }
        };
    }
}
