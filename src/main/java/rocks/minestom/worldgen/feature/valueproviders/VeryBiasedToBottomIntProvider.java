package rocks.minestom.worldgen.feature.valueproviders;

import net.kyori.adventure.key.Key;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import rocks.minestom.worldgen.random.RandomSource;

public record VeryBiasedToBottomIntProvider(int minValue, int maxValue) implements IntProvider {
    public static final Codec<VeryBiasedToBottomIntProvider> CODEC = StructCodec.struct(
            "min_inclusive", Codec.INT, VeryBiasedToBottomIntProvider::minValue,
            "max_inclusive", Codec.INT, VeryBiasedToBottomIntProvider::maxValue,
            VeryBiasedToBottomIntProvider::new);

    public VeryBiasedToBottomIntProvider {
        if (maxValue < minValue) throw new IllegalArgumentException("Max must be at least min");
    }

    @Override
    public Key type() {
        return Key.key("minecraft:very_biased_to_bottom");
    }

    @Override
    public int sample(RandomSource random) {
        return this.minValue + random.nextInt(random.nextInt(random.nextInt(this.maxValue - this.minValue + 1) + 1) + 1);
    }
}
