package fr.euphyllia.fidorial.server.network.protocol.packet.util;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.euphyllia.fidorial.server.codecs.BlockStateCodecs;
import fr.euphyllia.fidorial.server.codecs.ReferenceCodecs;
import fr.euphyllia.fidorial.server.codecs.RegistryOps;
import fr.euphyllia.fidorial.server.codecs.networking.CommonNetworkCodecs.PrimitiveCodecs;
import fr.euphyllia.fidorial.server.codecs.networking.NetworkCodec;
import fr.euphyllia.fidorial.server.codecs.networking.NetworkEncoder;
import fr.euphyllia.fidorial.server.codecs.networking.NetworkRecordCodec;
import fr.euphyllia.fidorial.server.codecs.networking.RegistryNetworkCodecs;
import fr.euphyllia.fidorial.server.network.serialization.CodecAwarePacketBuffer;
import fr.euphyllia.fidorial.server.network.serialization.PacketBuffer;
import fr.euphyllia.fidorial.server.world.ChunkNetworkSerializer;
import fr.euphyllia.fidorial.server.world.chunk.BitPacking;
import fr.euphyllia.fidorial.server.world.chunk.ChunkSection;
import fr.euphyllia.fidorial.server.world.chunk.Heightmap;
import fr.fidorial.registry.RegistryKey;
import fr.fidorial.registry.TypedKey;
import fr.fidorial.registry.data.BlockEntityType;
import io.netty.buffer.Unpooled;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.IntStream;

public record ChunkData(Map<Heightmap, PackedHeights> heightmaps, byte[] sections, List<BlockEntityInfo> blockEntities) {

    private static final NetworkEncoder<PacketBuffer, Heightmap> HEIGHTMAP = NetworkEncoder.member(
            (type, buf) -> buf.writeVarInt(type.networkId()), Codec.STRING.comap(Heightmap::name));

    public static final NetworkEncoder<CodecAwarePacketBuffer, ChunkData> CODEC = NetworkEncoder
            .field(PrimitiveCodecs.prefixedMap(HEIGHTMAP, PackedHeights.CODEC), ChunkData::heightmaps)
            .then(Section.BYTES, ChunkData::sections)
            .then(BlockEntityInfo.CODEC.listOf(PacketBuffer::writeVarInt), ChunkData::blockEntities);

    public record PackedHeights(long[] data, int bits, int minY) {
        static final NetworkEncoder<PacketBuffer, PackedHeights> CODEC = NetworkEncoder.member(
                (heights, buf) -> buf.writeLongArray(heights.data), Codec.INT_STREAM.listOf().comap(PackedHeights::rows));

        private List<IntStream> rows() {
            final int[] heights = BitPacking.unpack(data, bits, 256);
            final List<IntStream> rows = new ArrayList<>(16);
            for (int z = 0; z < 16; z++) {
                rows.add(Arrays.stream(heights, z * 16, z * 16 + 16).map(height -> height + minY));
            }
            return rows;
        }
    }

    private record Section(short blockCount, short fluidCount, Container blocks, Container biomes) {
        static final NetworkCodec<PacketBuffer, Section> CODEC = NetworkRecordCodec.builder(Section.class, PacketBuffer.class)
                .required("block_count", Section::blockCount, PrimitiveCodecs.SHORT)
                .required("fluid_count", Section::fluidCount, PrimitiveCodecs.SHORT)
                .required("blocks", Section::blocks, Container.codec(ChunkSection.BLOCK_COUNT,
                        ids(BlockStateCodecs.STATE, (ops, id) -> Optional.of(ops.registries().blockStates().byId(id).data()))))
                .required("biomes", Section::biomes, Container.codec(ChunkSection.BIOME_COUNT,
                        ids(ReferenceCodecs.key(RegistryKey.BIOME), (ops, id) -> Optional.ofNullable(ops.registries().registry(RegistryKey.BIOME).byNetworkId(id)))))
                .build();

        static final NetworkEncoder<PacketBuffer, byte[]> BYTES = NetworkEncoder.member((sections, buf) -> buf.writeByteArray(sections),
                CODEC.listOf(PacketBuffer::writeVarInt).dynamic().comap(Section::read));

        private static List<Section> read(final byte[] sections) {
            final PacketBuffer buf = new PacketBuffer(Unpooled.wrappedBuffer(sections));
            final List<Section> read = new ArrayList<>();
            while (buf.nettyBuf().isReadable()) {
                read.add(CODEC.read(buf));
            }
            return read;
        }

        private static <T> Codec<int[]> ids(final Codec<T> named, final BiFunction<RegistryOps<?>, Integer, Optional<T>> resolve) {
            return Codec.of(new Encoder<>() {
                @Override
                public <O> DataResult<O> encode(final int[] ids, final DynamicOps<O> ops, final O prefix) {
                    if (!(ops instanceof final RegistryOps<?> registryOps)) {
                        return Container.INTS.encode(ids, ops, prefix);
                    }
                    final List<T> entries = new ArrayList<>(ids.length);
                    for (final int id : ids) {
                        final Optional<T> entry = resolve.apply(registryOps, id);
                        if (entry.isEmpty()) {
                            return DataResult.error(() -> "Unknown network id " + id);
                        }
                        entries.add(entry.get());
                    }
                    return named.listOf().encode(entries, ops, prefix);
                }
            }, Container.INTS);
        }
    }

    private record Container(int bits, int[] palette, int[] entries) {
        private static final Codec<int[]> INTS = Codec.INT_STREAM.xmap(IntStream::toArray, Arrays::stream);

        static NetworkCodec<PacketBuffer, Container> codec(final int size, final Codec<int[]> palette) {
            return NetworkCodec.of(buf -> read(buf, size), Container::write, RecordCodecBuilder.create(instance -> instance.group(
                    Codec.INT.fieldOf("bits").forGetter(Container::bits),
                    palette.fieldOf("palette").forGetter(Container::palette),
                    INTS.fieldOf("entries").forGetter(Container::entries)
            ).apply(instance, Container::new)));
        }

        private static Container read(final PacketBuffer buf, final int size) {
            final int bits = buf.readUByte();
            if (bits == 0) {
                return new Container(0, new int[]{buf.readVarInt()}, new int[0]);
            }
            final int[] palette = bits <= ChunkNetworkSerializer.MAX_PALETTE_BITS ? PrimitiveCodecs.VAR_INT_ARRAY.read(buf) : new int[0];
            final int perLong = 64 / bits;
            final long[] data = new long[(size + perLong - 1) / perLong];
            for (int i = 0; i < data.length; i++) {
                data[i] = buf.readLong();
            }
            return new Container(bits, palette, BitPacking.unpack(data, bits, size));
        }

        private static void write(final PacketBuffer buf, final Container container) {
            buf.writeByte(container.bits);
            if (container.bits == 0) {
                buf.writeVarInt(container.palette[0]);
                return;
            }
            if (container.bits <= ChunkNetworkSerializer.MAX_PALETTE_BITS) {
                PrimitiveCodecs.VAR_INT_ARRAY.write(buf, container.palette);
            }
            for (final long word : BitPacking.pack(container.entries, container.bits)) {
                buf.writeLong(word);
            }
        }
    }

    public record BlockEntityInfo(int packedXz, int y, TypedKey<BlockEntityType> type, @Nullable CompoundBinaryTag data) {
        static final NetworkEncoder<CodecAwarePacketBuffer, BlockEntityInfo> CODEC = NetworkEncoder
                .field(PrimitiveCodecs.UNSIGNED_BYTE, BlockEntityInfo::packedXz)
                .then(PrimitiveCodecs.UNSIGNED_SHORT, BlockEntityInfo::y)
                .then(RegistryNetworkCodecs.id(RegistryKey.BLOCK_ENTITY_TYPE), BlockEntityInfo::type)
                .then(PrimitiveCodecs.OPTIONAL_NBT, BlockEntityInfo::data);
    }
}
