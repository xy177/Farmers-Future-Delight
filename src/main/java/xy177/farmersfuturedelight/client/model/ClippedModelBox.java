package xy177.farmersfuturedelight.client.model;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;

public final class ClippedModelBox extends ModelBox {
    private final List<TexturedQuad> faces = new ArrayList<>();

    public ClippedModelBox(ModelRenderer part, ModelBox source, float cut, boolean lower, boolean closeCut) {
        super(part, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        try {
            Field geometry = null;
            for (Class<?> type = source.getClass(); type != null && geometry == null; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (field.getType() == TexturedQuad[].class) {
                        geometry = field;
                        break;
                    }
                }
            }
            if (geometry == null) throw new IllegalStateException("Missing model box faces " + source.getClass());
            geometry.setAccessible(true);
            TexturedQuad[] originalFaces = (TexturedQuad[]) geometry.get(source);
            float minY = Float.POSITIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            for (TexturedQuad face : originalFaces) {
                if (face == null) continue;
                for (PositionTextureVertex vertex : face.vertexPositions) {
                    minY = Math.min(minY, (float) vertex.vector3D.y);
                    maxY = Math.max(maxY, (float) vertex.vector3D.y);
                }
                clipIntoFaces(face, cut, lower);
            }
            if (closeCut && minY < cut && maxY > cut) {
                float capY = lower ? minY : maxY;
                for (TexturedQuad face : originalFaces) {
                    if (face == null) continue;
                    boolean cap = true;
                    for (PositionTextureVertex vertex : face.vertexPositions) {
                        cap &= vertex.vector3D.y == capY;
                    }
                    if (!cap) continue;
                    PositionTextureVertex[] vertices = new PositionTextureVertex[face.vertexPositions.length];
                    for (int index = 0; index < vertices.length; index++) {
                        PositionTextureVertex vertex = face.vertexPositions[index];
                        vertices[index] = new PositionTextureVertex((float) vertex.vector3D.x, cut,
                                (float) vertex.vector3D.z, vertex.texturePositionX, vertex.texturePositionY);
                    }
                    faces.add(new TexturedQuad(vertices));
                }
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to clip model box geometry", exception);
        }
        ModelBoxGeometry.setFaces(this, faces.toArray(new TexturedQuad[0]));
    }

    public void clip(TexturedQuad face, float cut, boolean lower) {
        clipIntoFaces(face, cut, lower);
        ModelBoxGeometry.setFaces(this, faces.toArray(new TexturedQuad[0]));
    }

    private void clipIntoFaces(TexturedQuad face, float cut, boolean lower) {
        List<PositionTextureVertex> polygon = new ArrayList<>();
        PositionTextureVertex previous = face.vertexPositions[face.vertexPositions.length - 1];
        for (PositionTextureVertex vertex : face.vertexPositions) {
            boolean currentInside = lower ? vertex.vector3D.y >= cut : vertex.vector3D.y <= cut;
            boolean previousInside = lower ? previous.vector3D.y >= cut : previous.vector3D.y <= cut;
            if (currentInside != previousInside) {
                double fraction = (cut - previous.vector3D.y) / (vertex.vector3D.y - previous.vector3D.y);
                polygon.add(new PositionTextureVertex(
                        (float) (previous.vector3D.x + (vertex.vector3D.x - previous.vector3D.x) * fraction), cut,
                        (float) (previous.vector3D.z + (vertex.vector3D.z - previous.vector3D.z) * fraction),
                        (float) (previous.texturePositionX + (vertex.texturePositionX - previous.texturePositionX) * fraction),
                        (float) (previous.texturePositionY + (vertex.texturePositionY - previous.texturePositionY) * fraction)));
            }
            if (currentInside) polygon.add(vertex);
            previous = vertex;
        }
        if (polygon.size() == 4) faces.add(new TexturedQuad(polygon.toArray(new PositionTextureVertex[0])));
        else {
            for (int index = 1; index + 1 < polygon.size(); index++) {
                faces.add(new TexturedQuad(new PositionTextureVertex[] {polygon.get(0), polygon.get(index),
                        polygon.get(index + 1), polygon.get(index + 1)}));
            }
        }
    }

}
