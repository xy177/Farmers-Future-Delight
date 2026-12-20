package xy177.farmersfuturedelight.client.model;

import java.lang.reflect.Field;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.TexturedQuad;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

public final class ModelBoxGeometry {
    private static final Field QUADS = ObfuscationReflectionHelper.findField(ModelBox.class, "field_78254_i");

    private ModelBoxGeometry() {
    }

    public static void setFaces(ModelBox box, TexturedQuad[] faces) {
        try {
            QUADS.set(box, faces);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot set model box faces", exception);
        }
    }
}
