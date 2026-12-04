package fr.euphyllia.fidorial.server.codecs.networking;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.ListBuilder;
import com.mojang.serialization.RecordBuilder;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/// Dynamic forms of network codecs that have no DFU equivalent.
final class DynamicEncoders {

    private static final Encoder<?> NONE = Encoder.error("No dynamic form for");

    private DynamicEncoders() {
    }

    @SuppressWarnings("unchecked")
    static <T extends @Nullable Object> Encoder<T> none() {
        return (Encoder<T>) NONE;
    }

    static <T extends @Nullable Object> Encoder<List<T>> list(final Encoder<T> element) {
        return new Encoder<>() {
            @Override
            public <O> DataResult<O> encode(final List<T> input, final DynamicOps<O> ops, final O prefix) {
                final ListBuilder<O> builder = ops.listBuilder();
                for (final T value : input) {
                    builder.add(value, element);
                }
                return builder.build(prefix);
            }
        };
    }

    static <K, V> Encoder<Map<K, V>> map(final Encoder<K> key, final Encoder<V> value) {
        return new Encoder<>() {
            @Override
            public <O> DataResult<O> encode(final Map<K, V> input, final DynamicOps<O> ops, final O prefix) {
                final RecordBuilder<O> builder = ops.mapBuilder();
                for (final Map.Entry<K, V> entry : input.entrySet()) {
                    builder.add(key.encodeStart(ops, entry.getKey()), value.encodeStart(ops, entry.getValue()));
                }
                return builder.build(prefix);
            }
        };
    }

    /// An absent value is {@link DynamicOps#empty()}.
    static <T> Encoder<Optional<T>> optional(final Encoder<T> value) {
        return nullable(value).comap(optional -> optional.orElse(null));
    }

    /// A {@code null} value is {@link DynamicOps#empty()}.
    static <T> Encoder<@Nullable T> nullable(final Encoder<T> value) {
        return new Encoder<>() {
            @Override
            public <O> DataResult<O> encode(final @Nullable T input, final DynamicOps<O> ops, final O prefix) {
                return input == null ? DataResult.success(ops.empty()) : value.encode(input, ops, prefix);
            }
        };
    }
}
