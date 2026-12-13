package rocks.minestom.worldgen.carver;

import rocks.minestom.worldgen.feature.valueproviders.FloatProvider;
import rocks.minestom.worldgen.feature.valueproviders.IntProvider;
import org.jspecify.annotations.Nullable;

public record CaveCarverConfiguration(
        CarverConfiguration base,
        FloatProvider horizontalRadiusMultiplier,
        FloatProvider verticalRadiusMultiplier,
        FloatProvider floorLevel,
        @Nullable Tunnels tunnels) {
    public CaveCarverConfiguration(CarverConfiguration base, FloatProvider horizontalRadiusMultiplier,
            FloatProvider verticalRadiusMultiplier, FloatProvider floorLevel) {
        this(base, horizontalRadiusMultiplier, verticalRadiusMultiplier, floorLevel, null);
    }

    public record Tunnels(IntProvider count, FloatProvider thickness, FloatProvider startVerticalRadiusMultiplier,
                          boolean weirdThicknessBias) {
    }
}
