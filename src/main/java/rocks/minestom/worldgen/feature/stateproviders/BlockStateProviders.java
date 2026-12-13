package rocks.minestom.worldgen.feature.stateproviders;

import com.google.gson.JsonElement;
import net.minestom.server.codec.Codec;
import net.minestom.server.codec.Result;
import net.minestom.server.codec.Transcoder;
import rocks.minestom.worldgen.BlockCodec;
import rocks.minestom.worldgen.feature.Features;

public final class BlockStateProviders {
    private BlockStateProviders() {
    }

    public static final Codec<BlockStateProvider> CODEC = new Codec<>() {
        @Override
        public <D> Result<D> encode(Transcoder<D> coder, BlockStateProvider value) {
            return new Result.Error<>("Encoding is not supported");
        }

        @Override
        public <D> Result<BlockStateProvider> decode(Transcoder<D> coder, D value) {
            var mapResult = coder.getMap(value);

            if (!(mapResult instanceof Result.Ok<Transcoder.MapLike<D>>(var map))) {
                var loader = Features.currentLoader();

                if (loader == null) return new Result.Error<>("Missing provider registry");

                var key = Codec.KEY.decode(coder, value).orElseThrow();
                return this.decode(Transcoder.JSON, loader.dataPack().readBlockStateProvider(key));
            }

            if (!map.hasValue("type")) {
                return BlockCodec.CODEC.decode(coder, value).mapResult(SimpleStateProvider::new);
            }

            var type = Codec.STRING.decode(coder, map.getValue("type").orElseThrow()).orElseThrow();
            return switch (type) {
                case "minecraft:simple_state_provider" ->
                    SimpleStateProvider.CODEC.decode(coder, value).mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:weighted", "minecraft:weighted_state_provider" -> WeightedStateProvider.CODEC.decode(coder, value)
                        .mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:randomized_int", "minecraft:randomized_int_state_provider" -> RandomizedIntStateProvider.CODEC.decode(coder, value)
                        .mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:rotated", "minecraft:rotated_block_provider" -> RotatedBlockProvider.CODEC.decode(coder, value)
                        .mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:noise_provider" -> NoiseProvider.CODEC.decode(coder, value)
                        .mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:noise_threshold_provider" -> NoiseThresholdProvider.CODEC.decode(coder, value)
                        .mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:dual_noise_provider" -> DualNoiseProvider.CODEC.decode(coder, value)
                        .mapResult(provider -> (BlockStateProvider) provider);
                case "minecraft:rule_based", "minecraft:rule_based_state_provider" -> {
                    var raw = Codec.RAW_VALUE.decode(coder, value).orElseThrow();
                    var json = raw.convertTo(Transcoder.JSON).orElseThrow();
                    yield new Result.Ok<>(RuleBasedStateProvider.fromJson(json.getAsJsonObject()));
                }
                default -> new Result.Error<>("Unknown block state provider type: " + type);
            };
        }
    };

    public static BlockStateProvider fromJson(JsonElement json) {
        return CODEC.decode(Transcoder.JSON, json).orElseThrow();
    }
}
