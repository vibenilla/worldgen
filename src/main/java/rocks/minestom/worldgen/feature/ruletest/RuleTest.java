package rocks.minestom.worldgen.feature.ruletest;

import com.google.gson.JsonElement;
import net.kyori.adventure.key.Key;
import net.minestom.server.codec.Transcoder;
import net.minestom.server.instance.block.Block;
import rocks.minestom.worldgen.BlockCodec;
import rocks.minestom.worldgen.random.RandomSource;
import rocks.minestom.worldgen.structure.context.BlockTagManager;

import java.util.ArrayList;
import java.util.Set;

public interface RuleTest {
    boolean test(Block block, RandomSource random);

    default boolean test(Block block, int height, RandomSource random) {
        return this.test(block, random);
    }

    static RuleTest fromJson(JsonElement json, BlockTagManager blockTags) {
        if (!json.isJsonObject()) {
            throw new IllegalArgumentException("RuleTest must be a JSON object");
        }

        var obj = json.getAsJsonObject();
        var typeStr = obj.get("predicate_type").getAsString();

        return switch (typeStr) {
            case "minecraft:always_true" -> new AlwaysTrueTest();
            case "minecraft:height_match" -> {
                var minimum = obj.get("min_inclusive").getAsInt();
                var maximum = obj.get("max_inclusive").getAsInt();
                yield (Positioned) (block, height, random) -> minimum <= height && height <= maximum;
            }
            case "minecraft:all_of", "minecraft:any_of" -> {
                var rules = new ArrayList<RuleTest>();
                var all = typeStr.equals("minecraft:all_of");

                for (var rule : obj.getAsJsonArray("rules")) {
                    rules.add(fromJson(rule, blockTags));
                }

                yield (Positioned) (block, height, random) -> {
                    for (var rule : rules) {
                        if (rule.test(block, height, random) != all) return !all;
                    }

                    return all;
                };
            }
            case "minecraft:block_match" -> {
                var block = parseBlock(obj.get("block").getAsString());
                yield new BlockMatchTest(block);
            }
            case "minecraft:blockstate_match" -> {
                var state = BlockCodec.CODEC.decode(Transcoder.JSON, obj.get("block_state")).orElseThrow();
                yield new BlockStateMatchTest(state);
            }
            case "minecraft:tag_match" -> {
                var tag = Key.key(obj.get("tag").getAsString());
                yield new TagMatchTest(tag, resolveTag(tag, blockTags));
            }
            case "minecraft:random_block_match" -> {
                var block = parseBlock(obj.get("block").getAsString());
                var probability = obj.get("probability").getAsFloat();
                yield new RandomBlockMatchTest(block, probability);
            }
            case "minecraft:random_blockstate_match" -> {
                var state = BlockCodec.CODEC.decode(Transcoder.JSON, obj.get("block_state")).orElseThrow();
                var probability = obj.get("probability").getAsFloat();
                yield new RandomBlockStateMatchTest(state, probability);
            }
            default -> throw new IllegalArgumentException("Unknown rule test type: " + typeStr);
        };
    }

    private static Block parseBlock(String name) {
        var block = Block.fromKey(Key.key(name));
        if (block == null) {
            throw new IllegalStateException("Unknown block key: " + name);
        }

        return block;
    }

    private static Set<Key> resolveTag(Key tag, BlockTagManager blockTags) {
        if (blockTags == null) {
            return Set.of();
        }

        synchronized (blockTags) {
            return blockTags.blocks(tag);
        }
    }

    interface Positioned extends RuleTest {
        @Override
        boolean test(Block block, int height, RandomSource random);

        @Override
        default boolean test(Block block, RandomSource random) {
            throw new IllegalArgumentException("A block height is required for this rule");
        }
    }

    record AlwaysTrueTest() implements RuleTest {
        @Override
        public boolean test(Block block, RandomSource random) {
            return true;
        }
    }

    record BlockMatchTest(Block block) implements RuleTest {
        @Override
        public boolean test(Block block, RandomSource random) {
            return block.compare(this.block);
        }
    }

    record BlockStateMatchTest(Block state) implements RuleTest {
        @Override
        public boolean test(Block block, RandomSource random) {
            return block.compare(this.state, Block.Comparator.STATE);
        }
    }

    record TagMatchTest(Key tag, Set<Key> blocks) implements RuleTest {
        @Override
        public boolean test(Block block, RandomSource random) {
            return this.blocks.contains(block.key());
        }
    }

    record RandomBlockMatchTest(Block block, float probability) implements RuleTest {
        @Override
        public boolean test(Block block, RandomSource random) {
            return block.compare(this.block) && random.nextFloat() < this.probability;
        }
    }

    record RandomBlockStateMatchTest(Block state, float probability) implements RuleTest {
        @Override
        public boolean test(Block block, RandomSource random) {
            return block.compare(this.state, Block.Comparator.STATE) && random.nextFloat() < this.probability;
        }
    }
}
