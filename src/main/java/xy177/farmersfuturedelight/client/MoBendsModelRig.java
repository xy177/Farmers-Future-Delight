package xy177.farmersfuturedelight.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Quaternion;
import org.lwjgl.util.vector.Vector3f;
import xy177.farmersfuturedelight.client.model.ClippedModelBox;

final class MoBendsModelRig {
    private static final Map<ModelBase, Rig> RIGS = new WeakHashMap<>();

    private MoBendsModelRig() {
    }

    static void install(ModelBase model, boolean baby, boolean armor) {
        Rig previous = RIGS.get(model);
        if (previous != null && previous.parts[0] == parts(model)[0]) return;
        Rig rig = new Rig(model, baby, armor);
        RIGS.put(model, rig);
        if (model instanceof ModelVillager) {
            ModelVillager villager = (ModelVillager) model;
            villager.villagerHead = rig.parts[0];
            villager.villagerBody = rig.parts[1];
            villager.villagerArms = rig.parts[2];
            villager.rightVillagerLeg = rig.parts[4];
            villager.leftVillagerLeg = rig.parts[5];
            villager.villagerNose = rig.parts[6];
        } else {
            ModelBiped biped = (ModelBiped) model;
            biped.bipedHead = rig.parts[0];
            biped.bipedBody = rig.parts[1];
            biped.bipedRightArm = rig.parts[2];
            biped.bipedLeftArm = rig.parts[3];
            biped.bipedRightLeg = rig.parts[4];
            biped.bipedLeftLeg = rig.parts[5];
            biped.bipedHeadwear = overlay(model, biped.bipedHeadwear, 0);
        }
    }

    static ModelRenderer overlay(ModelBase model, ModelRenderer part, int bone) {
        Rig rig = RIGS.get(model);
        return rig == null || part instanceof Part ? part : new Part(model, part, rig, bone);
    }

    static void apply(ModelBase model, Pose pose) {
        Rig rig = RIGS.get(model);
        if (rig != null) rig.pose = pose;
    }

    public static ModelRenderer[] parts(ModelBase model) {
        if (model instanceof ModelVillager) {
            ModelVillager villager = (ModelVillager) model;
            return new ModelRenderer[] {villager.villagerHead, villager.villagerBody,
                    villager.villagerArms, null, villager.rightVillagerLeg,
                    villager.leftVillagerLeg, villager.villagerNose};
        }
        ModelBiped biped = (ModelBiped) model;
        return new ModelRenderer[] {biped.bipedHead, biped.bipedBody, biped.bipedRightArm,
                biped.bipedLeftArm, biped.bipedRightLeg, biped.bipedLeftLeg, null};
    }

    static final class Pose {
        private final Bone[] bones = new Bone[11];
        private final boolean villager;
        private Quaternion rightItem;
        private Quaternion leftItem;

        private Pose(boolean villager) {
            this.villager = villager;
        }
    }

    static final class Api {
        private final Class<?> modelPart;
        private final Method parent;
        private final Method position;
        private final Method offset;
        private final Method globalOffset;
        private final Method scale;
        private final Method offsetScale;
        private final Method rotation;
        private final Method smooth;
        private final Method localRotation;
        private final Method inheritsRotation;
        private final Class<?> quaternion;
        private final boolean modern;
        private final Object database;
        private final Method entityData;
        private final Method namedPart;

        Api(boolean modern) throws ReflectiveOperationException {
            this.modern = modern;
            modelPart = Class.forName("goblinbob.mobends.core.client.model.IModelPart");
            parent = modelPart.getMethod("getParent");
            position = modelPart.getMethod("getPosition");
            offset = modelPart.getMethod("getOffset");
            globalOffset = modelPart.getMethod("getGlobalOffset");
            scale = modelPart.getMethod("getScale");
            offsetScale = modelPart.getMethod("getOffsetScale");
            rotation = modelPart.getMethod("getRotation");
            smooth = rotation.getReturnType().getMethod("getSmooth");
            quaternion = smooth.getReturnType();
            localRotation = modern ? modelPart.getMethod("getLocalRotation", quaternion) : null;
            inheritsRotation = modern ? modelPart.getMethod("inheritsRotation") : null;
            Class<?> databaseType = Class.forName("goblinbob.mobends.core.data.EntityDatabase");
            database = databaseType.getField("instance").get(null);
            entityData = databaseType.getMethod("get", EntityLivingBase.class);
            namedPart = Class.forName("goblinbob.mobends.core.data.EntityData")
                    .getMethod("getPartForName", String.class);
        }

        Pose capture(ModelBase model, EntityLivingBase entity) throws ReflectiveOperationException {
            ModelRenderer[] sources = parts(model);
            if (!modelPart.isInstance(unwrap(sources[1]))) return null;
            Pose pose = new Pose(model instanceof ModelVillager);
            Object data = entityData.invoke(database, entity);
            if (data != null) {
                pose.rightItem = itemRotation(data, modern ? "rightHeldItem" : "renderRightItemRotation");
                pose.leftItem = itemRotation(data, modern ? "leftHeldItem" : "renderLeftItemRotation");
            }
            Map<Object, Bone> captured = new IdentityHashMap<>();
            for (int index = 0; index < sources.length; index++) {
                Object source = unwrap(sources[index]);
                if (modelPart.isInstance(source)) {
                    Bone bone = capture(source, captured);
                    bone.index = index;
                    if (modern && pose.villager && index == 2) {
                        Object orientation = smooth.invoke(rotation.invoke(source));
                        bone.rotation = new Quaternion(component(orientation, "x"), component(orientation, "y"),
                                component(orientation, "z"), component(orientation, "w"));
                    }
                    pose.bones[index] = bone;
                    if (index >= 2 && index <= 5 && !(pose.villager && index == 2)) {
                        Object lower = lower(source);
                        if (lower != null) {
                            Bone joint = capture(lower, captured);
                            joint.index = index + 5;
                            pose.bones[index + 5] = joint;
                        }
                    }
                }
            }
            return pose;
        }

        public Quaternion itemRotation(Object data, String name) throws ReflectiveOperationException {
            Object part = namedPart.invoke(data, name);
            if (part == null || !smooth.getDeclaringClass().isInstance(part)) return null;
            Object orientation = smooth.invoke(part);
            return new Quaternion(component(orientation, "x"), component(orientation, "y"),
                    component(orientation, "z"), component(orientation, "w"));
        }

        public Object unwrap(Object part) throws ReflectiveOperationException {
            if (part != null && part.getClass().getName().endsWith(".DefinedStandIn")) {
                Field bone = part.getClass().getDeclaredField("bone");
                bone.setAccessible(true);
                return bone.get(part);
            }
            return part;
        }

        public Object lower(Object part) throws ReflectiveOperationException {
            String fieldName = modern ? "segments" : "extension";
            for (Class<?> type = part.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    Field field = type.getDeclaredField(fieldName);
                    field.setAccessible(true);
                    Object result = field.get(part);
                    if (!modern) return result;
                    List<?> segments = (List<?>) result;
                    return segments.isEmpty() ? null : segments.get(0);
                } catch (NoSuchFieldException ignored) {
                }
            }
            return null;
        }

        public Bone capture(Object source, Map<Object, Bone> captured) throws ReflectiveOperationException {
            Bone existing = captured.get(source);
            if (existing != null) return existing;
            Bone bone = new Bone();
            captured.put(source, bone);
            Object ancestor = parent.invoke(source);
            bone.parent = ancestor == null ? null : capture(ancestor, captured);
            bone.position = vector(position.invoke(source));
            bone.offset = vector(offset.invoke(source));
            bone.globalOffset = vector(globalOffset.invoke(source));
            bone.scale = vector(scale.invoke(source));
            bone.offsetScale = ((Number) offsetScale.invoke(source)).floatValue();
            Object orientation;
            if (modern) {
                orientation = quaternion.getConstructor().newInstance();
                localRotation.invoke(source, orientation);
            } else {
                orientation = smooth.invoke(rotation.invoke(source));
            }
            bone.rotation = new Quaternion(component(orientation, "x"), component(orientation, "y"),
                    component(orientation, "z"), component(orientation, "w"));
            bone.inheritsRotation = !modern || Boolean.TRUE.equals(inheritsRotation.invoke(source));
            return bone;
        }

        public Vector3f vector(Object source) throws ReflectiveOperationException {
            return new Vector3f(component(source, "x"), component(source, "y"), component(source, "z"));
        }

        public float component(Object source, String name) throws ReflectiveOperationException {
            return ((Number) source.getClass().getField(name).get(source)).floatValue();
        }
    }

    private static final class Bone {
        private int index = -1;
        private Bone parent;
        private Vector3f position;
        private Vector3f offset;
        private Vector3f globalOffset;
        private Vector3f scale;
        private Quaternion rotation;
        private float offsetScale;
        private boolean inheritsRotation;

        public Quaternion modelRotation() {
            return parent != null && inheritsRotation
                    ? Quaternion.mul(parent.modelRotation(), rotation, null) : new Quaternion(rotation);
        }
    }

    private static final class Rig {
        private final Part[] parts = new Part[7];
        private final Vector3f[] anchors = new Vector3f[11];
        private final boolean baby;
        private final boolean armor;
        private final float armsRestRotation;
        private Pose pose;

        private Rig(ModelBase model, boolean baby, boolean armor) {
            this.baby = baby;
            this.armor = armor;
            ModelRenderer[] originals = parts(model);
            armsRestRotation = model instanceof ModelVillager ? originals[2].rotateAngleX : 0;
            for (int index = 0; index < originals.length; index++) {
                ModelRenderer original = originals[index];
                if (original != null) anchors[index] = new Vector3f(original.rotationPointX,
                        original.rotationPointY, original.rotationPointZ);
            }
            if (!(model instanceof ModelVillager)) anchors[1].y = anchors[4].y;
            if (originals[6] != null) {
                anchors[6] = Vector3f.add(anchors[0], new Vector3f(0, baby ? -2 : -3,
                        baby ? -3.5F : -4), null);
            }
            for (int index = 2; index <= 5; index++) {
                if (originals[index] == null || model instanceof ModelVillager && index == 2) continue;
                float jointY = index < 4 ? 4.0F : 6.0F;
                float jointZ = index < 4 ? 2.0F : -2.0F;
                if (baby) {
                    boolean piglin = model instanceof xy177.farmersfuturedelight.client.model.ModelPiglin
                            || model instanceof xy177.farmersfuturedelight.client.model.ModelPiglinBabyArmor;
                    jointY = index < 4 ? (piglin ? 2.5F : 2.0F) : (piglin ? 2.0F : 1.0F);
                    jointZ = (index < 4 ? 1.0F : -1.0F) * (piglin ? 1.5F : 1.0F);
                }
                anchors[index + 5] = Vector3f.add(anchors[index], new Vector3f(0, jointY, jointZ), null);
            }
            for (int index = 0; index < originals.length; index++) {
                if (originals[index] != null) parts[index] = new Part(model, originals[index], this, index);
            }
            if (originals[6] != null && parts[0].childModels != null) {
                int nose = parts[0].childModels.indexOf(originals[6]);
                if (nose >= 0) parts[0].childModels.set(nose, parts[6]);
            }
        }

        public Vector3f sourceAnchor(int index) {
            if (index >= 7) {
                int upper = index - 5;
                Vector3f root = sourceAnchor(upper);
                return Vector3f.add(root, new Vector3f(0, upper < 4 ? 4 : 6, upper < 4 ? 2 : -2), null);
            }
            if (pose.villager) {
                if (index == 2) return new Vector3f(0, 3, -1);
                if (index == 4 || index == 5) return new Vector3f(index == 4 ? -2 : 2, 12, 0);
                if (index == 6) return new Vector3f(0, -3, -4);
                return new Vector3f();
            }
            if (index == 1 || index == 4 || index == 5) return new Vector3f(0, 12, 0);
            if (index == 2 || index == 3) return new Vector3f(index == 2 ? -5 : 5, 2, 0);
            return new Vector3f();
        }

        public Matrix4f transform(Bone bone) {
            Matrix4f result = bone.parent == null ? new Matrix4f() : transform(bone.parent);
            float proportion = baby ? 0.5F : 1.0F;
            Vector3f global = new Vector3f(bone.globalOffset);
            global.scale(proportion);
            if (bone.parent == null) result.translate(global);
            else {
                Matrix4f translation = new Matrix4f();
                translation.translate(global);
                Matrix4f.mul(translation, result, result);
            }
            Vector3f original = sourceAnchor(bone.index);
            Vector3f target = new Vector3f(anchors[bone.index]);
            if (bone.parent != null) {
                Vector3f.sub(original, sourceAnchor(bone.parent.index), original);
                Vector3f.sub(target, anchors[bone.parent.index], target);
            }
            target.x += (bone.position.x - original.x + bone.offset.x) * proportion;
            target.y += (bone.position.y - original.y + bone.offset.y) * proportion;
            target.z += (bone.position.z - original.z + bone.offset.z) * proportion;
            target.scale(bone.offsetScale);
            result.translate(target);
            if (!bone.inheritsRotation && bone.parent != null) {
                Quaternion inverse = new Quaternion(bone.parent.modelRotation());
                inverse.x = -inverse.x;
                inverse.y = -inverse.y;
                inverse.z = -inverse.z;
                Matrix4f.mul(result, rotation(inverse), result);
            }
            if (pose.villager && bone.index == 2) {
                result.rotate(armsRestRotation, new Vector3f(1, 0, 0));
            }
            Matrix4f.mul(result, rotation(bone.rotation), result);
            result.scale(bone.scale);
            return result;
        }
    }

    public static Matrix4f rotation(Quaternion q) {
        Matrix4f matrix = new Matrix4f();
        matrix.m00 = 1 - 2 * (q.y * q.y + q.z * q.z);
        matrix.m01 = 2 * (q.x * q.y + q.z * q.w);
        matrix.m02 = 2 * (q.x * q.z - q.y * q.w);
        matrix.m10 = 2 * (q.x * q.y - q.z * q.w);
        matrix.m11 = 1 - 2 * (q.x * q.x + q.z * q.z);
        matrix.m12 = 2 * (q.y * q.z + q.x * q.w);
        matrix.m20 = 2 * (q.x * q.z + q.y * q.w);
        matrix.m21 = 2 * (q.y * q.z - q.x * q.w);
        matrix.m22 = 1 - 2 * (q.x * q.x + q.y * q.y);
        return matrix;
    }

    private static final class Part extends ModelRenderer {
        private final Rig rig;
        private final int bone;
        private final Vector3f origin;
        private final ModelRenderer upper;
        private final ModelRenderer lower;
        private final FloatBuffer matrix = GLAllocation.createDirectFloatBuffer(16);

        private Part(ModelBase model, ModelRenderer original, Rig rig, int bone) {
            super(model);
            this.rig = rig;
            this.bone = bone;
            origin = new Vector3f(original.rotationPointX, original.rotationPointY, original.rotationPointZ);
            if (bone == 6) Vector3f.add(origin, rig.anchors[0], origin);
            ModelBase.copyModelAngles(original, this);
            offsetX = original.offsetX;
            offsetY = original.offsetY;
            offsetZ = original.offsetZ;
            showModel = original.showModel;
            isHidden = original.isHidden;
            mirror = original.mirror;
            cubeList.addAll(original.cubeList);
            childModels = original.childModels == null ? null : new ArrayList<>(original.childModels);
            upper = new ModelRenderer(model);
            lower = new ModelRenderer(model);
            if (bone >= 2 && bone <= 5 && rig.anchors[bone + 5] != null) {
                float cut = rig.anchors[bone + 5].y - origin.y;
                boolean closeCut = !rig.armor || bone >= 4;
                for (ModelBox box : cubeList) {
                    upper.cubeList.add(new ClippedModelBox(upper, box, cut, false, closeCut));
                    lower.cubeList.add(new ClippedModelBox(lower, box, cut, true, closeCut));
                }
            } else {
                upper.cubeList.addAll(cubeList);
            }
        }

        public Bone animatedBone() {
            return rig.pose == null ? null : rig.pose.bones[bone];
        }

        @Override
        public void render(float scale) {
            Bone animated = animatedBone();
            if (animated == null) {
                super.render(scale);
                return;
            }
            if (isHidden || !showModel) return;
            GlStateManager.pushMatrix();
            multiply(animated, scale);
            upper.render(scale);
            if (childModels != null) {
                for (ModelRenderer child : childModels) {
                    if (child instanceof Part) {
                        GlStateManager.pushMatrix();
                        Matrix4f inverse = Matrix4f.invert(meshTransform(animated), null);
                        multiply(inverse, scale);
                        child.render(scale);
                        GlStateManager.popMatrix();
                    } else child.render(scale);
                }
            }
            GlStateManager.popMatrix();
            if (bone >= 2 && bone <= 5 && rig.pose.bones[bone + 5] != null) {
                GlStateManager.pushMatrix();
                multiply(rig.pose.bones[bone + 5], scale);
                lower.render(scale);
                GlStateManager.popMatrix();
            }
        }

        @Override
        public void renderWithRotation(float scale) {
            render(scale);
        }

        @Override
        public void postRender(float scale) {
            Bone animated = animatedBone();
            if (animated == null) {
                super.postRender(scale);
                return;
            }
            Bone lowerBone = bone >= 2 && bone <= 5 ? rig.pose.bones[bone + 5] : null;
            multiply(lowerBone == null ? animated : lowerBone, scale);
            Quaternion item = bone == 2 ? rig.pose.rightItem : bone == 3 ? rig.pose.leftItem : null;
            if (item != null) {
                float pivot = rig.baby ? 0.25F : 0.5F;
                GlStateManager.translate(0, pivot, 0);
                multiply(rotation(item), scale);
                GlStateManager.translate(0, -pivot, 0);
            }
        }

        public Matrix4f meshTransform(Bone animated) {
            Matrix4f transform = rig.transform(animated);
            Vector3f shift = Vector3f.sub(origin, rig.anchors[animated.index], null);
            transform.translate(shift);
            return transform;
        }

        public void multiply(Bone animated, float scale) {
            multiply(meshTransform(animated), scale);
        }

        public void multiply(Matrix4f transform, float scale) {
            transform = new Matrix4f(transform);
            transform.m30 *= scale;
            transform.m31 *= scale;
            transform.m32 *= scale;
            matrix.clear();
            transform.store(matrix);
            matrix.flip();
            GlStateManager.multMatrix(matrix);
        }
    }
}
