package xy177.farmersfuturedelight.common.block;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraftforge.common.property.ExtendedBlockState.ExtendedStateImplementation;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.CONTAINED_FLUID;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_ABOVE;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_DOWN_VISIBLE;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_EAST_VISIBLE;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_MODEL_OFFSET_X;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_MODEL_OFFSET_Y;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_MODEL_OFFSET_Z;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_NORTH_EAST;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_NORTH_VISIBLE;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_NORTH_WEST;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_SOUTH_EAST;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_SOUTH_VISIBLE;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_SOUTH_WEST;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.WATER_WEST_VISIBLE;
import static xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid.extendedProperties;

final class WaterloggedRenderState {
    private static final IUnlistedProperty<?>[] KEYS = extendedProperties();
    private static final ThreadLocal<LastRender[]> LAST = ThreadLocal.withInitial(() -> new LastRender[1 << 6]);
    private static final Optional<Boolean> TRUE = Optional.of(true);
    private static final Optional<Boolean> FALSE = Optional.of(false);
    private static final Optional<Float> ONE = Optional.of(1.0F);
    private static final Optional<Float> ZERO = Optional.of(0.0F);
    private boolean changed;

    WaterloggedRenderState(IExtendedBlockState state) {
        this.state = state;
        // Never unwrap a CTM state or bypass a mod's withProperty implementation.
        if (state.getClass() == ExtendedStateImplementation.class
            && state.getClean() instanceof IExtendedBlockState) {
            ImmutableMap<IUnlistedProperty<?>, Optional<?>> properties = state.getUnlistedProperties();
            if (properties.size() == KEYS.length) {
                entries = properties.entrySet().asList();
                pending = ImmutableMap.builder();
            }
        }
    }

    private IExtendedBlockState state;
    private ImmutableList<Map.Entry<IUnlistedProperty<?>, Optional<?>>> entries;
    private ImmutableMap.Builder<IUnlistedProperty<?>, Optional<?>> pending;
    private int index;

    static IExtendedBlockState render(IExtendedBlockState source, boolean above,
                                      boolean north, boolean south, boolean west, boolean east, boolean down,
                                      float northWest, float southWest, float southEast, float northEast,
                                      float x, float y, float z, String fluid) {
        int faces = (above ? 1 : 0) | (north ? 2 : 0) | (south ? 4 : 0)
            | (west ? 8 : 0) | (east ? 16 : 0) | (down ? 32 : 0);
        LastRender[] cache = LAST.get();
        LastRender last = cache[faces];
        if (last != null && Objects.equals(last.fluid, fluid)
            && last.northWest == Float.floatToRawIntBits(northWest)
            && last.southWest == Float.floatToRawIntBits(southWest)
            && last.southEast == Float.floatToRawIntBits(southEast)
            && last.northEast == Float.floatToRawIntBits(northEast)
            && last.x == Float.floatToRawIntBits(x)
            && last.y == Float.floatToRawIntBits(y)
            && last.z == Float.floatToRawIntBits(z)) {
            if (source == last.source || source == last.result) return last.result;
            // The unlisted map is independent of the host's listed properties. Keep
            // the host table and clean state when reusing a completed liquid stencil.
            if (source.getClass() == ExtendedStateImplementation.class && source.getClean() == source
                && sameLayout(source.getUnlistedProperties())) {
                IExtendedBlockState result = extend((ExtendedStateImplementation) source, last.result.getUnlistedProperties());
                last.source = source;
                last.result = result;
                return result;
            }
        }
        WaterloggedRenderState builder = new WaterloggedRenderState(source)
            .withProperty(WATER_ABOVE, above)
            .withProperty(WATER_NORTH_VISIBLE, north)
            .withProperty(WATER_SOUTH_VISIBLE, south)
            .withProperty(WATER_WEST_VISIBLE, west)
            .withProperty(WATER_EAST_VISIBLE, east)
            .withProperty(WATER_DOWN_VISIBLE, down)
            .withProperty(WATER_NORTH_WEST, northWest)
            .withProperty(WATER_SOUTH_WEST, southWest)
            .withProperty(WATER_SOUTH_EAST, southEast)
            .withProperty(WATER_NORTH_EAST, northEast)
            .withProperty(WATER_MODEL_OFFSET_X, x)
            .withProperty(WATER_MODEL_OFFSET_Y, y)
            .withProperty(WATER_MODEL_OFFSET_Z, z)
            .withProperty(CONTAINED_FLUID, fluid);
        IExtendedBlockState result = builder.build();
        if (builder.pending != null) {
            if (last == null) cache[faces] = last = new LastRender();
            last.source = (IExtendedBlockState) source.getClean();
            last.result = result;
            last.fluid = fluid;
            last.northWest = Float.floatToRawIntBits(northWest);
            last.southWest = Float.floatToRawIntBits(southWest);
            last.southEast = Float.floatToRawIntBits(southEast);
            last.northEast = Float.floatToRawIntBits(northEast);
            last.x = Float.floatToRawIntBits(x);
            last.y = Float.floatToRawIntBits(y);
            last.z = Float.floatToRawIntBits(z);
        }
        return result;
    }

    private static boolean sameLayout(ImmutableMap<IUnlistedProperty<?>, Optional<?>> properties) {
        if (properties.size() != KEYS.length) return false;
        ImmutableList<IUnlistedProperty<?>> names = properties.keySet().asList();
        for (int i = 0; i < KEYS.length; ++i) {
            if (names.get(i) != KEYS[i]) return false;
        }
        return true;
    }

    private static Optional<?> wrap(Object value) {
        if (value == Boolean.TRUE) return TRUE;
        if (value == Boolean.FALSE) return FALSE;
        if (value instanceof Float) {
            float number = (Float) value;
            if (number == 1.0F) return ONE;
            if (Float.floatToRawIntBits(number) == 0) return ZERO;
        }
        return Optional.of(value);
    }

    private static IExtendedBlockState extend(ExtendedStateImplementation source,
                                              ImmutableMap<IUnlistedProperty<?>, Optional<?>> values) {
        return new ExtendedStateImplementation(source.getBlock(), source.getProperties(), values,
            source.getPropertyValueTable(), source.getClean());
    }

    <T> WaterloggedRenderState withProperty(IUnlistedProperty<T> property, T value) {
        if (pending != null) {
            // Forge preserves iteration order. Require the exact FFD keys in declaration
            // order, otherwise replay the prefix through Forge as well.
            if (index < entries.size()) {
                Map.Entry<IUnlistedProperty<?>, Optional<?>> entry = entries.get(index);
                if (KEYS[index] == property && entry.getKey() == property
                        && value != null && property.isValid(value)) {
                    Optional<?> previous = entry.getValue();
                    if (value.equals(previous.orElse(null))) {
                        pending.put(property, previous);
                    } else {
                        changed = true;
                        pending.put(property, wrap(value));
                    }
                    index++;
                    return this;
                }
            }
            replay(pending.build());
        }
        state = state.withProperty(property, value);
        return this;
    }

    IExtendedBlockState build() {
        if (pending == null) {
            return state;
        }
        if (index == entries.size() && !changed) return state;
        ImmutableMap<IUnlistedProperty<?>, Optional<?>> values = pending.build();
        if (index == entries.size()) return extend((ExtendedStateImplementation) state, values);
        replay(values);
        return state;
    }

    // The dispatcher and the terrain renderer can both extend the same state.
    // Reuse only the immutable Forge result, never a world, position, or wrapper.
    private static final class LastRender {
        IExtendedBlockState source, result;
        String fluid;
        int northWest, southWest, southEast, northEast, x, y, z;
    }

    private void replay(ImmutableMap<IUnlistedProperty<?>, Optional<?>> values) {
        pending = null;
        for (Map.Entry<IUnlistedProperty<?>, Optional<?>> entry : values.entrySet()) {
            apply(entry.getKey(), entry.getValue().get());
        }
    }

    private <T> void apply(IUnlistedProperty<T> property, Object value) {
        state = state.withProperty(property, property.getType().cast(value));
    }
}
