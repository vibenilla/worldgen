package rocks.minestom.worldgen.biome;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class CachedBiomeSourceTest {
    @Test
    void preservesBiomeCoordinatesAcrossChunkAndSectionBoundaries() {
        var source = new BiomeSource() {
            @Override
            public Key biome(int quartX, int quartY, int quartZ) {
                return Key.key("test", quartX + "/" + quartY + "/" + quartZ);
            }

            @Override
            public List<Key> possibleBiomes() {
                throw new UnsupportedOperationException();
            }
        };
        var cached = new CachedBiomeSource(source, -16, 32);

        for (var quartX : List.of(-1, 0, 3, 4, -1)) {
            for (var quartZ : List.of(4, -5, -4, 4)) {
                for (var quartY = -5; quartY <= 4; quartY++) {
                    assertEquals(source.biome(quartX, quartY, quartZ), cached.biome(quartX, quartY, quartZ));
                }
            }
        }
    }
}
