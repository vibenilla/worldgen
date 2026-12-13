package rocks.minestom.worldgen;

import net.kyori.adventure.key.Key;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.block.Block;
import net.minestom.server.world.DimensionType;
import org.junit.jupiter.api.Test;
import rocks.minestom.worldgen.carver.CarverLoader;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class VanillaDataPackTest {
    @Test
    void generatesAllThreeDimensionsFromVanillaData() {
        MinecraftServer.init();
        var generators = new WorldGenerators(Path.of("."), 123456789L);
        var features = generators.featureLoader();
        var carvers = new CarverLoader(features.dataPack(), features.blockTags());

        for (var carver : List.of("cave", "cave_extra_underground", "canyon", "nether_cave")) {
            assertNotNull(carvers.configuredCarver(Key.key(carver)), carver);
        }

        for (var feature : List.of("ore_diamond_small", "oak", "spring_water")) {
            assertNotNull(features.getConfiguredFeature(Key.key(feature)), feature);
        }

        assertTrue(generators.overworldBiomes().possibleBiomes().contains(Key.key("ice_caves")));
        var dimensions = Map.of(DimensionType.OVERWORLD, generators.overworld(),
                DimensionType.THE_NETHER, generators.nether(), DimensionType.THE_END, generators.end());

        for (var dimension : dimensions.entrySet()) {
            var instance = MinecraftServer.getInstanceManager().createInstanceContainer(dimension.getKey());
            instance.setGenerator(dimension.getValue());
            instance.loadChunk(0, 0).join();
            var bottom = instance.getCachedDimensionType().minY();

            if (dimension.getKey().equals(DimensionType.THE_END)) {
                assertTrue(instance.getBlock(0, 60, 0).compare(Block.END_STONE));
            } else {
                assertTrue(instance.getBlock(0, bottom, 0).compare(Block.BEDROCK));
            }
        }
    }
}
