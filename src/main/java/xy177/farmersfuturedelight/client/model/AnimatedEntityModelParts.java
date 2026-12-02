package xy177.farmersfuturedelight.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.MathHelper;

final class AnimatedEntityModelParts {
    private static final String ASSETS = "/assets/farmers_future_delight/";
    private static final float DEGREES = 180.0F / (float) Math.PI;
    private final String directory;
    private final Map<String, Part> parts = new LinkedHashMap<>();
    private final Part root;

    AnimatedEntityModelParts(ModelBase model, String name) {
        this(model, "frog", name);
    }

    AnimatedEntityModelParts(ModelBase model, String directory, String name) {
        this.directory = directory;
        root = load(model, "", read("models/entity/" + directory + "/" + name));
    }

    private Part load(ModelBase model, String name, JsonObject geometry) {
        Part part = new Part(model, name, geometry);
        int index = 0;
        for (Map.Entry<String, JsonElement> entry : geometry.getAsJsonObject("children").entrySet()) {
            Part child = load(model, entry.getKey(), entry.getValue().getAsJsonObject());
            part.children[index++] = child;
            parts.put(entry.getKey(), child);
        }
        return part;
    }

    Part part(String name) {
        Part part = parts.get(name);
        if (part == null && "root".equals(name)) return root;
        if (part == null) throw new IllegalArgumentException("Unknown " + directory + " model part: " + name);
        return part;
    }

    void reset() {
        root.reset();
        for (Part part : parts.values()) part.reset();
    }

    void render(float scale) {
        root.render(scale, null);
    }

    void render(float scale, Set<String> meshes) {
        root.render(scale, meshes);
    }

    Animation animation(String name) {
        return new Animation(read("keyframes/entity/" + directory + "/" + name));
    }

    private static JsonObject read(String path) {
        try (InputStream stream = AnimatedEntityModelParts.class.getResourceAsStream(ASSETS + path + ".json")) {
            if (stream == null) throw new IllegalArgumentException("Missing model data: " + path);
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read entity model data: " + path, error);
        }
    }

    private static float[] values(JsonArray array) {
        float[] values = new float[array.size()];
        for (int index = 0; index < values.length; index++) values[index] = array.get(index).getAsFloat();
        return values;
    }

    static final class Part {
        private final String name;
        private final ModelRenderer mesh;
        private final Part[] children;
        private final float[] pose;
        private final float[] transform = new float[9];
        boolean visible = true;

        private Part(ModelBase model, String name, JsonObject data) {
            this.name = name;
            mesh = new ModelRenderer(model);
            if (data.has("cubes")) {
                for (JsonElement cube : data.getAsJsonArray("cubes")) {
                    mesh.cubeList.add(new ModelModernBaby.BakedBox(mesh, cube.getAsJsonArray()));
                }
            }
            if (data.has("boxes")) {
                for (JsonElement boxElement : data.getAsJsonArray("boxes")) {
                    JsonArray box = boxElement.getAsJsonArray();
                    mesh.setTextureOffset(box.get(0).getAsInt(), box.get(1).getAsInt());
                    mesh.mirror = box.get(9).getAsBoolean();
                    mesh.addBox(box.get(2).getAsFloat(), box.get(3).getAsFloat(), box.get(4).getAsFloat(),
                            box.get(5).getAsInt(), box.get(6).getAsInt(), box.get(7).getAsInt(),
                            box.get(8).getAsFloat());
                    mesh.mirror = false;
                }
            }
            children = new Part[data.getAsJsonObject("children").size()];
            pose = values(data.getAsJsonArray("pose"));
            reset();
        }

        private void reset() {
            System.arraycopy(pose, 0, transform, 0, pose.length);
            Arrays.fill(transform, pose.length, transform.length, 1.0F);
        }

        void setYRotation(float angle) {
            transform[4] = angle;
        }

        void setXRotation(float angle) {
            transform[3] = angle;
        }

        void offsetPosition(float x, float y, float z) {
            transform[0] += x;
            transform[1] += y;
            transform[2] += z;
        }

        void addRotation(float pitch, float yaw, float roll) {
            transform[3] += pitch;
            transform[4] += yaw;
            transform[5] += roll;
        }

        void applyTransform(float scale) {
            GlStateManager.translate(transform[0] * scale, transform[1] * scale, transform[2] * scale);
            if (transform[5] != 0.0F) GlStateManager.rotate(transform[5] * DEGREES, 0.0F, 0.0F, 1.0F);
            if (transform[4] != 0.0F) GlStateManager.rotate(transform[4] * DEGREES, 0.0F, 1.0F, 0.0F);
            if (transform[3] != 0.0F) GlStateManager.rotate(transform[3] * DEGREES, 1.0F, 0.0F, 0.0F);
            GlStateManager.scale(transform[6], transform[7], transform[8]);
        }

        private void render(float scale, Set<String> meshes) {
            GlStateManager.pushMatrix();
            applyTransform(scale);
            if (visible && !mesh.cubeList.isEmpty() && (meshes == null || meshes.contains(name))) mesh.render(scale);
            for (Part child : children) child.render(scale, meshes);
            GlStateManager.popMatrix();
        }
    }

    final class Animation {
        private final Channel[] channels;
        private final float duration;
        private final boolean looping;

        private Animation(JsonObject data) {
            JsonArray entries = data.getAsJsonArray("channels");
            channels = new Channel[entries.size()];
            for (int index = 0; index < channels.length; index++) {
                JsonObject entry = entries.get(index).getAsJsonObject();
                channels[index] = new Channel(part(entry.get("part").getAsString()), entry);
            }
            duration = data.get("length").getAsFloat();
            looping = data.get("looping").getAsBoolean();
        }

        void apply(float ticks, float weight) {
            if (weight == 0.0F) return;
            float seconds = (long) (Math.max(0.0F, ticks) * 50.0F) / 1000.0F;
            if (looping) seconds %= duration;
            for (Channel channel : channels) channel.apply(seconds, weight);
        }
    }

    private enum Target {
        POSITION, ROTATION, SCALE
    }

    private static final class Channel {
        private final Part part;
        private final int offset;
        private final Frame[] frames;

        private Channel(Part part, JsonObject data) {
            this.part = part;
            offset = 3 * Target.valueOf(data.get("target").getAsString().toUpperCase(Locale.ROOT)).ordinal();
            JsonArray entries = data.getAsJsonArray("frames");
            frames = new Frame[entries.size()];
            for (int index = 0; index < frames.length; index++) {
                frames[index] = new Frame(entries.get(index).getAsJsonObject());
            }
        }

        private void apply(float time, float weight) {
            int next = 0;
            while (next < frames.length - 1 && time > frames[next].time) next++;
            int previous = time > frames[next].time ? next : Math.max(0, next - 1);
            next = Math.min(frames.length - 1, previous + 1);
            Frame start = frames[previous];
            Frame end = frames[next];
            float span = end.time - start.time;
            float blend = span == 0.0F ? 0.0F : MathHelper.clamp((time - start.time) / span, 0.0F, 1.0F);
            for (int axis = 0; axis < 3; axis++) {
                float from = start.post[axis];
                float to = end.pre[axis];
                float value;
                if (end.cubic) {
                    float before = frames[Math.max(0, previous - 1)].post[axis];
                    float after = frames[Math.min(frames.length - 1, next + 1)].post[axis];
                    to = end.post[axis];
                    value = 0.5F * (2.0F * from + (to - before) * blend
                            + (2.0F * before - 5.0F * from + 4.0F * to - after) * blend * blend
                            + (3.0F * from - before - to * 3.0F + after) * blend * blend * blend);
                } else {
                    value = from + (to - from) * blend;
                }
                part.transform[offset + axis] += weight * value;
            }
        }
    }

    private static final class Frame {
        private final float time;
        private final float[] pre;
        private final float[] post;
        private final boolean cubic;

        private Frame(JsonObject data) {
            time = data.get("time").getAsFloat();
            pre = values(data.getAsJsonArray("pre"));
            post = values(data.getAsJsonArray("post"));
            cubic = data.get("cubic").getAsBoolean();
        }
    }
}
