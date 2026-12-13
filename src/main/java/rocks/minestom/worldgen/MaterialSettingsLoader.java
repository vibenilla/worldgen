package rocks.minestom.worldgen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.minestom.server.codec.Transcoder;
import net.minestom.server.instance.block.Block;
import rocks.minestom.worldgen.biome.ClimateSampler;
import rocks.minestom.worldgen.datapack.DataPack;
import rocks.minestom.worldgen.density.DensityFunction;
import rocks.minestom.worldgen.density.DensityFunctions;
import rocks.minestom.worldgen.surface.SurfaceRules;
import rocks.minestom.worldgen.surface.SurfaceSystem;

import java.util.ArrayList;

final class MaterialSettingsLoader {
    private static final DensityFunction ZERO = new DensityFunctions.Constant(0.0);

    private final DataPack dataPack;
    private final JsonObject settings;
    private final RandomState randomState;
    private final DensityFunctionResolver resolver;

    MaterialSettingsLoader(DataPack dataPack, JsonObject settings, long seed) {
        this.dataPack = dataPack;
        this.settings = settings;
        this.randomState = new RandomState(dataPack, seed, settings.get("legacy_random_source").getAsBoolean());
        this.resolver = new DensityFunctionResolver(dataPack, this.randomState);
    }

    NoiseGeneratorSettingsRuntime load() {
        var noise = this.settings.getAsJsonObject("noise");
        var router = this.settings.getAsJsonObject("noise_router");
        var aquifers = this.settings.getAsJsonObject("aquifers");
        var seaLevel = this.settings.get("sea_level").getAsInt();
        var fluid = block(this.settings.get("default_fluid"));
        var density = this.resolver.decode(router.get("final_density"));
        var climate = new ClimateSampler(
                this.resolver.decode(router.get("temperature")), this.resolver.decode(router.get("vegetation")),
                this.resolver.decode(router.get("continents")), this.resolver.decode(router.get("erosion")),
                this.resolver.decode(router.get("depth")), this.resolver.decode(router.get("ridges")));
        var material = this.settings.get("material_rule");
        var root = material.isJsonPrimitive() ? this.dataPack.readMaterialRule(Key.key(material.getAsString())) : material;
        var base = baseBlock(root.getAsJsonObject());
        var surface = new SurfaceSystem(this.randomState, base, seaLevel, this.randomState.random());
        var cell = cellSize(density);

        return new NoiseGeneratorSettingsRuntime(noise.get("min_y").getAsInt(), noise.get("height").getAsInt(),
                cell.x().size(), cell.y().size(), seaLevel, aquifers != null, false, base, fluid, density,
                aquifers == null ? ZERO : this.resolver.decode(aquifers.get("barrier")),
                aquifers == null ? ZERO : this.resolver.decode(aquifers.get("fluid_level_floodedness")),
                aquifers == null ? ZERO : this.resolver.decode(aquifers.get("fluid_level_spread")),
                aquifers == null ? ZERO : this.resolver.decode(aquifers.get("lava")),
                this.resolver.decode(aquifers == null ? router.get("chunk_surface_level") : aquifers.get("surface_level")),
                ZERO, ZERO, ZERO, climate, this.randomState, surface, this.rule(root));
    }

    private static DensityFunctions.Upscale cellSize(DensityFunction density) {
        return switch (density) {
            case DensityFunctions.Upscale upscale -> upscale;
            case DensityFunctions.Add(var left, var right) -> cellSize(left);
            case DensityFunctions.Min(var left, var right) -> cellSize(left);
            case DensityFunctions.Mapped(var type, var input) -> cellSize(input);
            default -> throw new IllegalArgumentException("Missing terrain interpolation cell");
        };
    }

    private static Block block(JsonElement state) {
        return BlockCodec.CODEC.decode(Transcoder.JSON, state).orElseThrow();
    }

    private static Block baseBlock(JsonObject rule) {
        if (rule.has("sequence")) {
            var sequence = rule.getAsJsonArray("sequence");
            return baseBlock(sequence.get(sequence.size() - 1).getAsJsonObject());
        }

        return block(rule.get("result_state"));
    }

    private SurfaceRules.RuleSource rule(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return this.rule(this.dataPack.readMaterialRule(Key.key(element.getAsString())));
        }

        var rule = element.getAsJsonObject();

        return switch (rule.get("type").getAsString()) {
            case "minecraft:sequence" -> {
                var sequence = new ArrayList<SurfaceRules.RuleSource>();

                for (var child : rule.getAsJsonArray("sequence")) {
                    sequence.add(this.rule(child));
                }

                yield context -> {
                    for (var child : sequence) {
                        var result = child.tryApply(context);

                        if (result != null) return result;
                    }

                    return null;
                };
            }
            case "minecraft:condition" -> {
                var condition = this.condition(rule.get("if_true"));
                var result = this.rule(rule.get("then_run"));
                yield context -> condition.test(context) ? result.tryApply(context) : null;
            }
            case "minecraft:ore_vein" -> this.oreVein(rule);
            default -> SurfaceRules.CODEC.decode(Transcoder.JSON, rule).orElseThrow();
        };
    }

    private SurfaceRules.ConditionSource condition(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return this.condition(this.dataPack.readMaterialCondition(Key.key(element.getAsString())));
        }

        var condition = element.getAsJsonObject();

        if (condition.has("invert")) {
            var inverted = this.condition(condition.get("invert"));
            return context -> !inverted.test(context);
        }

        return SurfaceRules.CONDITION_CODEC.decode(Transcoder.JSON, element).orElseThrow();
    }

    private SurfaceRules.RuleSource oreVein(JsonObject rule) {
        var ore = block(rule.get("ore_block"));
        var rawOre = block(rule.get("raw_ore_block"));
        var filler = block(rule.get("filler_block"));
        var rawChance = rule.get("raw_ore_chance").getAsFloat();
        var density = this.resolver.decode(rule.get("density"));
        var richness = this.resolver.decode(rule.get("richness"));
        var gap = this.resolver.decode(rule.get("filler_gap"));
        var factory = this.randomState.oreRandom();

        return context -> {
            var value = (float) density.compute(context);

            if (value <= 0.0F) return null;

            var random = factory.at(context.blockX(), context.blockY(), context.blockZ());

            if (random.nextFloat() > value) return null;

            if (random.nextFloat() < (float) richness.compute(context) && (float) gap.compute(context) < 0.0F) {
                return random.nextFloat() < rawChance ? rawOre : ore;
            }

            return filler;
        };
    }
}
