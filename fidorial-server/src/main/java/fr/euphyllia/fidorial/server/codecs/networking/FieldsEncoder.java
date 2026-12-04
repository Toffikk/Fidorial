package fr.euphyllia.fidorial.server.codecs.networking;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.ListBuilder;
import com.mojang.serialization.RecordBuilder;
import fr.euphyllia.fidorial.server.codecs.RecordCodec.KeyStyle;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/// In the dynamic form, a field is named by its key, or else by the next record component.
/// A constant only shows when it has a key. If some field has no name, the form is a list instead of a map
record FieldsEncoder<B, R extends @Nullable Object>(List<Part<? super B, ? super R, ?>> parts) implements NetworkEncoder<B, R> {
    private static final ClassValue<List<@Nullable String>> COMPONENT_KEYS = new ClassValue<>() {
        @Override
        protected List<@Nullable String> computeValue(final Class<?> type) {
            final RecordComponent[] components = type.getRecordComponents();
            return components == null ? List.of() : Arrays.stream(components)
                    .map(component -> KeyStyle.SNAKE_CASE.keyFor(component.getName()))
                    .toList();
        }
    };

    static <B, R extends @Nullable Object> FieldsEncoder<B, R> then(final NetworkEncoder<? super B, ? super R> previous, final Part<? super B, ? super R, ?> part) {
        final List<Part<? super B, ? super R, ?>> parts = new ArrayList<>();
        if (previous instanceof final FieldsEncoder<? super B, ? super R> fields) {
            parts.addAll(fields.parts());
        } else {
            parts.add(new Part<>(Kind.WHOLE, null, previous, Function.identity()));
        }
        parts.add(part);
        return new FieldsEncoder<B, R>(List.copyOf(parts));
    }

    @Override
    public void write(final B buf, final R value) {
        for (final Part<? super B, ? super R, ?> part : parts) {
            part.write(buf, value);
        }
    }

    @Override
    public Encoder<R> dynamic() {
        return this::map;
    }

    private <O> DataResult<O> map(final R input, final DynamicOps<O> ops, final O prefix) {
        final List<@Nullable String> components = input == null ? List.of() : COMPONENT_KEYS.get(input.getClass());
        final RecordBuilder<O> map = ops.mapBuilder();
        int field = 0;
        for (final Part<? super B, ? super R, ?> part : parts) {
            if (part.kind() == Kind.CONSTANT) {
                if (part.key() != null) {
                    map.add(part.key(), part.dynamic(input, ops));
                }
                continue;
            }
            final String name = part.kind() == Kind.WHOLE ? null
                    : part.key() != null ? part.key()
                    : field < components.size() ? components.get(field++) : null;
            if (name == null) {
                return list(input, ops, prefix);
            }
            map.add(name, part.dynamic(input, ops));
        }
        return map.build(prefix);
    }

    private <O> DataResult<O> list(final R input, final DynamicOps<O> ops, final O prefix) {
        final ListBuilder<O> list = ops.listBuilder();
        for (final Part<? super B, ? super R, ?> part : parts) {
            if (part.kind() != Kind.CONSTANT) {
                list.add(part.dynamic(input, ops));
            }
        }
        return list.build(prefix);
    }

    enum Kind {
        FIELD,
        CONSTANT,
        WHOLE
    }

    record Part<B, R extends @Nullable Object, A extends @Nullable Object>(Kind kind, @Nullable String key, NetworkEncoder<? super B, A> encoder, Function<? super R, ? extends A> getter) {
        static <B, R extends @Nullable Object, A extends @Nullable Object> Part<B, R, A> field(final @Nullable String key, final NetworkEncoder<? super B, A> encoder, final Function<? super R, ? extends A> getter) {
            return new Part<>(Kind.FIELD, key, encoder, getter);
        }

        static <B, R extends @Nullable Object, A extends @Nullable Object> Part<B, R, A> constant(final @Nullable String key, final NetworkEncoder<? super B, A> encoder, final A value) {
            return new Part<>(Kind.CONSTANT, key, encoder, _ -> value);
        }

        void write(final B buf, final R value) {
            encoder.write(buf, getter.apply(value));
        }

        <O> DataResult<O> dynamic(final R value, final DynamicOps<O> ops) {
            return encoder.dynamic().encodeStart(ops, getter.apply(value));
        }
    }
}
