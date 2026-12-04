package fr.euphyllia.fidorial.server.network.protocol.packet.util;

import com.mojang.serialization.Codec;
import fr.euphyllia.fidorial.server.codecs.networking.CommonNetworkCodecs.PrimitiveCodecs;
import fr.euphyllia.fidorial.server.codecs.networking.NetworkEncoder;
import fr.euphyllia.fidorial.server.network.serialization.PacketBuffer;

import java.util.Arrays;
import java.util.List;

public record LightData(long[] skyMask, long[] blockMask, long[] emptySkyMask, long[] emptyBlockMask, List<byte[]> skyLight, List<byte[]> blockLight) {

    private static final NetworkEncoder<PacketBuffer, long[]> MASK = NetworkEncoder.member((words, buf) -> buf.writeBitSet(words), Codec.LONG_STREAM.comap(Arrays::stream));

    public static final NetworkEncoder<PacketBuffer, LightData> CODEC = NetworkEncoder
            .field(MASK, LightData::skyMask)
            .then(MASK, LightData::blockMask)
            .then(MASK, LightData::emptySkyMask)
            .then(MASK, LightData::emptyBlockMask)
            .then(PrimitiveCodecs.BYTE_ARRAY.listOf(PacketBuffer::writeVarInt), LightData::skyLight)
            .then(PrimitiveCodecs.BYTE_ARRAY.listOf(PacketBuffer::writeVarInt), LightData::blockLight);
}
