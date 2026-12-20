package xy177.farmersfuturedelight.client.render;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

final class ArmorTrimUv {
    private static final ModelBiped STANDARD = new ModelBiped(0);
    private static final java.lang.reflect.Field QUADS = ObfuscationReflectionHelper.findField(
            ModelBox.class, "field_78254_i");
    private final List<Face> faces = new ArrayList<>();
    final Map<List<ResourceLocation>, ResourceLocation> textures = new HashMap<>();
    private boolean standard = true;

    ArmorTrimUv(ModelBiped model, EntityEquipmentSlot slot) {
        switch (slot) {
            case HEAD:
                collect(model.bipedHead, STANDARD.bipedHead);
                collect(model.bipedHeadwear, STANDARD.bipedHeadwear);
                break;
            case CHEST:
                collect(model.bipedBody, STANDARD.bipedBody);
                collect(model.bipedRightArm, STANDARD.bipedRightArm);
                collect(model.bipedLeftArm, STANDARD.bipedLeftArm);
                break;
            case LEGS:
                collect(model.bipedBody, STANDARD.bipedBody);
                collect(model.bipedRightLeg, STANDARD.bipedRightLeg);
                collect(model.bipedLeftLeg, STANDARD.bipedLeftLeg);
                break;
            case FEET:
                collect(model.bipedRightLeg, STANDARD.bipedRightLeg);
                collect(model.bipedLeftLeg, STANDARD.bipedLeftLeg);
                break;
            default:
                break;
        }
    }

    boolean isStandard() {
        return standard;
    }

    boolean isEmpty() {
        return faces.isEmpty();
    }

    public void collect(ModelRenderer part, ModelRenderer template) {
        standard &= part.cubeList.size() == 1 && (part.childModels == null || part.childModels.isEmpty());
        collect(part, template.cubeList.get(0));
    }

    public void collect(ModelRenderer part, ModelBox template) {
        TexturedQuad[] source = quads(template);
        for (ModelBox box : part.cubeList) {
            if (!sameBox(box, template)) {
                standard = false;
                continue;
            }
            TexturedQuad[] targets = quads(box);
            if (targets.length == 0) standard = false;
            for (TexturedQuad target : targets) {
                Vec3d normal = normal(target);
                boolean matched = false;
                for (TexturedQuad reference : source) {
                    if (normal.dotProduct(normal(reference)) > 0.99) {
                        Face face = new Face(target, reference);
                        standard &= face.isIdentity();
                        if (face.isMapped()) faces.add(face);
                        matched = true;
                        break;
                    }
                }
                standard &= matched;
            }
        }
        if (part.childModels == null) return;
        for (ModelRenderer child : part.childModels) {
            if (child.rotateAngleX == 0 && child.rotateAngleY == 0 && child.rotateAngleZ == 0
                    && child.rotationPointX == 0 && child.rotationPointY == 0 && child.rotationPointZ == 0) {
                collect(child, template);
            }
        }
    }

    public static boolean sameBox(ModelBox box, ModelBox template) {
        return box.posX1 == template.posX1 && box.posY1 == template.posY1 && box.posZ1 == template.posZ1
                && box.posX2 == template.posX2 && box.posY2 == template.posY2 && box.posZ2 == template.posZ2;
    }

    public static TexturedQuad[] quads(ModelBox box) {
        try {
            return (TexturedQuad[]) QUADS.get(box);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot read armor box UVs", exception);
        }
    }

    public static Vec3d normal(TexturedQuad face) {
        Vec3d origin = face.vertexPositions[0].vector3D;
        return face.vertexPositions[1].vector3D.subtract(origin)
                .crossProduct(face.vertexPositions[3].vector3D.subtract(origin)).normalize();
    }

    BufferedImage project(BufferedImage trim, BufferedImage base, BufferedImage overlay) {
        int width = base.getWidth(), height = base.getHeight();
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (Face face : faces) {
            for (int y = Math.max(0, Math.round(face.minV * height));
                    y < Math.min(height, Math.round(face.maxV * height)); y++) {
                for (int x = Math.max(0, Math.round(face.minU * width));
                        x < Math.min(width, Math.round(face.maxU * width)); x++) {
                    float u = (x + 0.5F) / width, v = (y + 0.5F) / height;
                    if (base.getRGB(x, y) >>> 24 == 0 && (overlay == null || overlay.getRGB(
                            (int) (u * overlay.getWidth()), (int) (v * overlay.getHeight())) >>> 24 == 0)) continue;
                    int color = face.sample(trim, u, v);
                    if (color >>> 24 != 0) result.setRGB(x, y, color);
                }
            }
        }
        return result;
    }

    private static final class Face {
        private final PositionTextureVertex[] target = new PositionTextureVertex[3];
        private final PositionTextureVertex[] source = new PositionTextureVertex[3];
        private final float minU, maxU, minV, maxV;

        Face(TexturedQuad face, TexturedQuad template) {
            PositionTextureVertex[] vertices = face.vertexPositions;
            Vec3d center = vertices[0].vector3D.add(vertices[2].vector3D).scale(0.5);
            Vec3d sourceCenter = template.vertexPositions[0].vector3D.add(template.vertexPositions[2].vector3D)
                    .scale(0.5);
            for (int i = 0; i < target.length; i++) {
                target[i] = vertices[i == 2 ? 3 : i];
                int corner = corner(target[i].vector3D, center);
                for (PositionTextureVertex point : template.vertexPositions) {
                    if (corner(point.vector3D, sourceCenter) == corner) {
                        source[i] = point;
                        break;
                    }
                }
            }
            minU = Math.min(vertices[0].texturePositionX, vertices[2].texturePositionX);
            maxU = Math.max(vertices[0].texturePositionX, vertices[2].texturePositionX);
            minV = Math.min(vertices[0].texturePositionY, vertices[2].texturePositionY);
            maxV = Math.max(vertices[0].texturePositionY, vertices[2].texturePositionY);
        }

        public static int corner(Vec3d point, Vec3d center) {
            return (point.x > center.x ? 1 : 0) | (point.y > center.y ? 2 : 0) | (point.z > center.z ? 4 : 0);
        }

        boolean isIdentity() {
            for (int i = 0; i < target.length; i++) {
                if (source[i] == null || target[i].texturePositionX != source[i].texturePositionX
                        || target[i].texturePositionY != source[i].texturePositionY) return false;
            }
            return true;
        }

        boolean isMapped() {
            return source[0] != null && source[1] != null && source[2] != null && minU < maxU && minV < maxV;
        }

        int sample(BufferedImage image, float u, float v) {
            float a = fraction(target[0], target[1], u, v);
            float b = fraction(target[0], target[2], u, v);
            int x = (int) ((source[0].texturePositionX + a * (source[1].texturePositionX - source[0].texturePositionX)
                    + b * (source[2].texturePositionX - source[0].texturePositionX)) * image.getWidth());
            int y = (int) ((source[0].texturePositionY + a * (source[1].texturePositionY - source[0].texturePositionY)
                    + b * (source[2].texturePositionY - source[0].texturePositionY)) * image.getHeight());
            return x >= 0 && x < image.getWidth() && y >= 0 && y < image.getHeight() ? image.getRGB(x, y) : 0;
        }

        public static float fraction(PositionTextureVertex start, PositionTextureVertex end, float u, float v) {
            float du = end.texturePositionX - start.texturePositionX;
            float dv = end.texturePositionY - start.texturePositionY;
            return du == 0 ? (v - start.texturePositionY) / dv : (u - start.texturePositionX) / du;
        }
    }
}
