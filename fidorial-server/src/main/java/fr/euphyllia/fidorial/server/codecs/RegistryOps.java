package fr.euphyllia.fidorial.server.codecs;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import fr.euphyllia.fidorial.server.registry.RegistryModule;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/// Ops that write as {@code ops} does and give codecs the registries, so that they can write entries by name rather than by network id.
public final class RegistryOps<T> implements DynamicOps<T> {

    private final DynamicOps<T> ops;
    private final RegistryModule registries;

    public RegistryOps(final DynamicOps<T> ops, final RegistryModule registries) {
        this.ops = ops;
        this.registries = registries;
    }

    public RegistryModule registries() {
        return registries;
    }

    @Override
    public T empty() {
        return ops.empty();
    }

    @Override
    public T emptyMap() {
        return ops.emptyMap();
    }

    @Override
    public T emptyList() {
        return ops.emptyList();
    }

    @Override
    public <U> U convertTo(final DynamicOps<U> outOps, final T input) {
        return ops.convertTo(outOps, input);
    }

    @Override
    public DataResult<Number> getNumberValue(final T input) {
        return ops.getNumberValue(input);
    }

    @Override
    public T createNumeric(final Number value) {
        return ops.createNumeric(value);
    }

    @Override
    public T createByte(final byte value) {
        return ops.createByte(value);
    }

    @Override
    public T createShort(final short value) {
        return ops.createShort(value);
    }

    @Override
    public T createInt(final int value) {
        return ops.createInt(value);
    }

    @Override
    public T createLong(final long value) {
        return ops.createLong(value);
    }

    @Override
    public T createFloat(final float value) {
        return ops.createFloat(value);
    }

    @Override
    public T createDouble(final double value) {
        return ops.createDouble(value);
    }

    @Override
    public DataResult<Boolean> getBooleanValue(final T input) {
        return ops.getBooleanValue(input);
    }

    @Override
    public T createBoolean(final boolean value) {
        return ops.createBoolean(value);
    }

    @Override
    public DataResult<String> getStringValue(final T input) {
        return ops.getStringValue(input);
    }

    @Override
    public T createString(final String value) {
        return ops.createString(value);
    }

    @Override
    public DataResult<T> mergeToList(final T list, final T value) {
        return ops.mergeToList(list, value);
    }

    @Override
    public DataResult<T> mergeToList(final T list, final List<T> values) {
        return ops.mergeToList(list, values);
    }

    @Override
    public DataResult<T> mergeToMap(final T map, final T key, final T value) {
        return ops.mergeToMap(map, key, value);
    }

    @Override
    public DataResult<T> mergeToMap(final T map, final Map<T, T> values) {
        return ops.mergeToMap(map, values);
    }

    @Override
    public DataResult<T> mergeToMap(final T map, final MapLike<T> values) {
        return ops.mergeToMap(map, values);
    }

    @Override
    public DataResult<T> mergeToPrimitive(final T prefix, final T value) {
        return ops.mergeToPrimitive(prefix, value);
    }

    @Override
    public DataResult<Stream<Pair<T, T>>> getMapValues(final T input) {
        return ops.getMapValues(input);
    }

    @Override
    public DataResult<Consumer<BiConsumer<T, T>>> getMapEntries(final T input) {
        return ops.getMapEntries(input);
    }

    @Override
    public T createMap(final Stream<Pair<T, T>> entries) {
        return ops.createMap(entries);
    }

    @Override
    public T createMap(final Map<T, T> entries) {
        return ops.createMap(entries);
    }

    @Override
    public DataResult<MapLike<T>> getMap(final T input) {
        return ops.getMap(input);
    }

    @Override
    public DataResult<Stream<T>> getStream(final T input) {
        return ops.getStream(input);
    }

    @Override
    public DataResult<Consumer<Consumer<T>>> getList(final T input) {
        return ops.getList(input);
    }

    @Override
    public T createList(final Stream<T> values) {
        return ops.createList(values);
    }

    @Override
    public DataResult<ByteBuffer> getByteBuffer(final T input) {
        return ops.getByteBuffer(input);
    }

    @Override
    public T createByteList(final ByteBuffer values) {
        return ops.createByteList(values);
    }

    @Override
    public DataResult<IntStream> getIntStream(final T input) {
        return ops.getIntStream(input);
    }

    @Override
    public T createIntList(final IntStream values) {
        return ops.createIntList(values);
    }

    @Override
    public DataResult<LongStream> getLongStream(final T input) {
        return ops.getLongStream(input);
    }

    @Override
    public T createLongList(final LongStream values) {
        return ops.createLongList(values);
    }

    @Override
    public T remove(final T input, final String key) {
        return ops.remove(input, key);
    }

    @Override
    public boolean compressMaps() {
        return ops.compressMaps();
    }

    @Override
    public String toString() {
        return "Registry[" + ops + "]";
    }
}
