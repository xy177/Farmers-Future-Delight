package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.TexturedQuad;

public final class ModelBoxGeometry {
    private ModelBoxGeometry() {
    }

    public static void setFaces(ModelBox box, TexturedQuad[] faces) {
        box.quadList = faces;
    }
}
