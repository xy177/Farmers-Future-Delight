package xy177.farmersfuturedelight.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class FFDWallTransformer implements IClassTransformer {
    private static final Logger LOGGER = LogManager.getLogger("FFD Wall Core");
    private static final String HOOK = "xy177/farmersfuturedelight/common/block/FFDLegacyWall";
    private static final String MODEL_HOOK = "xy177/farmersfuturedelight/client/model/LegacyWallModels";
    private static final String STATE = "Lnet/minecraft/block/state/IBlockState;";
    private static final String ACCESS = "Lnet/minecraft/world/IBlockAccess;";
    private static final String WORLD = "Lnet/minecraft/world/World;";
    private static final String POS = "Lnet/minecraft/util/math/BlockPos;";
    private static final String FACING = "Lnet/minecraft/util/EnumFacing;";
    private static final String BOX = "Lnet/minecraft/util/math/AxisAlignedBB;";
    private static final String MODEL = "Lnet/minecraft/client/renderer/block/model/IBakedModel;";
    private static final String VEC = "Lnet/minecraft/util/math/Vec3d;";
    private static final String TRACE = "Lnet/minecraft/util/math/RayTraceResult;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) return null;
        String target = transformedName == null ? name : transformedName;
        boolean wall = "net.minecraft.block.BlockWall".equals(target);
        boolean pane = "net.minecraft.block.BlockPane".equals(target);
        boolean dispatcher = "net.minecraft.client.renderer.BlockRendererDispatcher".equals(target);
        boolean renderGlobal = "net.minecraft.client.renderer.RenderGlobal".equals(target);
        if (!wall && !pane && !dispatcher && !renderGlobal) return bytes;

        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        if (dispatcher) {
            patchRenderer(node);
        } else if (renderGlobal) {
            patchRenderUpdates(node);
        } else {
            patchConnections(node, wall ? "canWallConnectTo" : "canPaneConnectTo");
            if (wall) patchWallShape(node);
        }
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        LOGGER.info("Patched {} for scoped wall connections", target);
        return writer.toByteArray();
    }

    private static void patchRenderUpdates(ClassNode node) {
        MethodNode notify = find(node, "notifyBlockUpdate", "func_184376_a",
                "(" + WORLD + POS + STATE + STATE + "I)V");
        InsnList hook = load(0, 1, 2);
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MODEL_HOOK, "refreshStackedWalls",
                "(Lnet/minecraft/client/renderer/RenderGlobal;" + WORLD + POS + ")V", false));
        notify.instructions.insert(hook);
    }

    private static void patchConnections(ClassNode node, String methodName) {
        MethodNode method = find(node, methodName, methodName, "(" + ACCESS + POS + FACING + ")Z");
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            InsnList hook = load(0, 1, 2, 3);
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "connects",
                    "(ZLnet/minecraft/block/Block;" + ACCESS + POS + FACING + ")Z", false));
            method.instructions.insertBefore(instruction, hook);
        }
    }

    private static void patchWallShape(ClassNode node) {
        String bounds = "(" + STATE + ACCESS + POS + ")" + BOX;
        MethodNode outline = find(node, "getBoundingBox", "func_185496_a", bounds);
        MethodNode collision = find(node, "getCollisionBoundingBox", "func_180646_a", bounds);
        addBoundsHook(outline, false);
        addBoundsHook(collision, true);

        MethodNode boxes = find(node, "addCollisionBoxToList", "func_185477_a",
                "(" + STATE + WORLD + POS + BOX + "Ljava/util/List;Lnet/minecraft/entity/Entity;Z)V");
        InsnList hook = load(1, 2, 3, 4, 5);
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "addCollisionBoxes",
                "(" + STATE + WORLD + POS + BOX + "Ljava/util/List;)Z", false));
        LabelNode original = new LabelNode();
        hook.add(new JumpInsnNode(Opcodes.IFEQ, original));
        hook.add(new InsnNode(Opcodes.RETURN));
        hook.add(original);
        hook.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        boxes.instructions.insert(hook);

        String traceName = "getBoundingBox".equals(outline.name) ? "collisionRayTrace" : "func_180636_a";
        String traceDesc = "(" + STATE + WORLD + POS + VEC + VEC + ")" + TRACE;
        MethodNode rayTrace = new MethodNode(Opcodes.ACC_PUBLIC, traceName, traceDesc, null, null);
        LabelNode superclass = new LabelNode();
        rayTrace.instructions.add(load(0));
        rayTrace.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "isLegacyWall",
                "(Lnet/minecraft/block/Block;)Z", false));
        rayTrace.instructions.add(new JumpInsnNode(Opcodes.IFEQ, superclass));
        rayTrace.instructions.add(load(1, 2, 3, 4, 5));
        rayTrace.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "rayTrace", traceDesc, false));
        rayTrace.instructions.add(new InsnNode(Opcodes.ARETURN));
        rayTrace.instructions.add(superclass);
        rayTrace.instructions.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        rayTrace.instructions.add(load(0, 1, 2, 3, 4, 5));
        rayTrace.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName,
                traceName, traceDesc, false));
        rayTrace.instructions.add(new InsnNode(Opcodes.ARETURN));
        node.methods.add(rayTrace);
    }

    private static void addBoundsHook(MethodNode method, boolean collision) {
        InsnList hook = load(0);
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "isLegacyWall",
                "(Lnet/minecraft/block/Block;)Z", false));
        LabelNode original = new LabelNode();
        hook.add(new JumpInsnNode(Opcodes.IFEQ, original));
        hook.add(load(1, 2, 3));
        hook.add(new InsnNode(collision ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "bounds",
                "(" + STATE + ACCESS + POS + "Z)" + BOX, false));
        hook.add(new InsnNode(Opcodes.ARETURN));
        hook.add(original);
        hook.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(hook);
    }

    private static void patchRenderer(ClassNode node) {
        MethodNode render = find(node, "renderBlock", "func_175018_a",
                "(" + STATE + POS + ACCESS + "Lnet/minecraft/client/renderer/BufferBuilder;)Z");
        for (AbstractInsnNode instruction : render.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!node.name.equals(call.owner) || !("(" + STATE + ")" + MODEL).equals(call.desc)) continue;
            if (!"getModelForState".equals(call.name) && !"func_184389_a".equals(call.name)) continue;
            InsnList hook = load(1, 3, 2);
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MODEL_HOOK, "select",
                    "(" + MODEL + STATE + ACCESS + POS + ")" + MODEL, false));
            render.instructions.insert(call, hook);
            return;
        }
        throw new IllegalStateException("Missing world block model selection in " + node.name);
    }

    private static MethodNode find(ClassNode node, String mcp, String srg, String descriptor) {
        for (MethodNode method : node.methods) {
            if ((mcp.equals(method.name) || srg.equals(method.name)) && descriptor.equals(method.desc)) return method;
        }
        throw new IllegalStateException("Missing " + mcp + " in " + node.name);
    }

    private static InsnList load(int... variables) {
        InsnList instructions = new InsnList();
        for (int variable : variables) instructions.add(new VarInsnNode(Opcodes.ALOAD, variable));
        return instructions;
    }
}
