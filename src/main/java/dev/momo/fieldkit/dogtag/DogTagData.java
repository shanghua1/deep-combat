package dev.momo.fieldkit.dogtag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Engraved battlefield identification record stored on a {@link DogTagItem}.
 * Carried exclusively by real players and human-like AI players ({@code AiFaction.AI_PLAYER}).
 */
public record DogTagData(
    String ownerName,
    String factionId,
    int level,
    boolean fallen,
    String killerName,
    String weaponName,
    float distanceMeters,
    long fallenEpochSec
) {
    public static final DogTagData EMPTY = new DogTagData("", "as_defense", 1, false, "", "", 0.0f, 0L);

    public static final Codec<DogTagData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
        Codec.STRING.optionalFieldOf("owner", "").forGetter(DogTagData::ownerName),
        Codec.STRING.optionalFieldOf("faction", "as_defense").forGetter(DogTagData::factionId),
        Codec.INT.optionalFieldOf("level", 1).forGetter(DogTagData::level),
        Codec.BOOL.optionalFieldOf("fallen", false).forGetter(DogTagData::fallen),
        Codec.STRING.optionalFieldOf("killer", "").forGetter(DogTagData::killerName),
        Codec.STRING.optionalFieldOf("weapon", "").forGetter(DogTagData::weaponName),
        Codec.FLOAT.optionalFieldOf("distance", 0.0f).forGetter(DogTagData::distanceMeters),
        Codec.LONG.optionalFieldOf("time", 0L).forGetter(DogTagData::fallenEpochSec)
    ).apply(inst, DogTagData::new));

    public static final StreamCodec<ByteBuf, DogTagData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DogTagData decode(ByteBuf buf) {
            return new DogTagData(
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.VAR_LONG.decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, DogTagData d) {
            ByteBufCodecs.STRING_UTF8.encode(buf, d.ownerName);
            ByteBufCodecs.STRING_UTF8.encode(buf, d.factionId);
            ByteBufCodecs.VAR_INT.encode(buf, d.level);
            ByteBufCodecs.BOOL.encode(buf, d.fallen);
            ByteBufCodecs.STRING_UTF8.encode(buf, d.killerName);
            ByteBufCodecs.STRING_UTF8.encode(buf, d.weaponName);
            ByteBufCodecs.FLOAT.encode(buf, d.distanceMeters);
            ByteBufCodecs.VAR_LONG.encode(buf, d.fallenEpochSec);
        }
    };

    public static DogTagData alive(String ownerName, String factionId, int level) {
        return new DogTagData(ownerName, factionId, Math.max(1, level), false, "", "", 0.0f, 0L);
    }

    public static DogTagData fallen(String ownerName, String factionId, int level,
                                    String killerName, String weaponName, float distanceMeters, long epochSec) {
        return new DogTagData(
            ownerName, factionId, Math.max(1, level), true,
            killerName == null ? "" : killerName,
            weaponName == null ? "" : weaponName,
            Math.max(0.0f, distanceMeters),
            epochSec
        );
    }
}
