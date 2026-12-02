package xy177.farmersfuturedelight.core;

import java.util.Arrays;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class FFDMansionAllayTransformer implements IClassTransformer {
    private static final String TARGET_CLASS =
            "net.minecraft.world.gen.structure.WoodlandMansionPieces$MansionTemplate";
    private static final String TEMPLATE_CLASS = "net.minecraft.world.gen.structure.StructureComponentTemplate";
    private static final String TARGET_METHOD_DESCRIPTOR =
            "(Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/World;"
                    + "Ljava/util/Random;Lnet/minecraft/world/gen/structure/StructureBoundingBox;)V";
    private static final String HOOK_OWNER =
            "xy177/farmersfuturedelight/common/worldgen/FFDMansionAllayHooks";
    private static final String HOOK_NAME = "onDataMarker";
    private static final String HOOK_DESCRIPTOR =
            "(Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/World;"
                    + "Ljava/util/Random;)V";
    private static final String PLACE_DESCRIPTOR = "(Lnet/minecraft/world/World;Ljava/util/Random;"
            + "Lnet/minecraft/world/gen/structure/StructureBoundingBox;)Z";
    private static final String PLACE_HOOK = "onTemplatePlaced";
    private static final String TEMPLATE_TYPE = "Lnet/minecraft/world/gen/structure/template/Template;";
    private static final String POSITION_TYPE = "Lnet/minecraft/util/math/BlockPos;";
    private static final String SETTINGS_TYPE = "Lnet/minecraft/world/gen/structure/template/PlacementSettings;";
    private static final String PLACE_HOOK_DESCRIPTOR = "(Lnet/minecraft/world/gen/structure/StructureComponentTemplate;"
            + "Lnet/minecraft/world/World;Lnet/minecraft/world/gen/structure/StructureBoundingBox;"
            + TEMPLATE_TYPE + POSITION_TYPE + SETTINGS_TYPE + ")V";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || !TARGET_CLASS.equals(transformedName) && !TEMPLATE_CLASS.equals(transformedName)) {
            return basicClass;
        }

        ClassNode node = new ClassNode();
        new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
        boolean patched = TEMPLATE_CLASS.equals(transformedName) ? patchPlacement(node) : patchMarker(node);
        if (!patched) {
            return basicClass;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean patchMarker(ClassNode node) {
        for (MethodNode method : node.methods) {
            if (!TARGET_METHOD_DESCRIPTOR.equals(method.desc)) {
                continue;
            }
            if (hasHook(method, HOOK_NAME)) {
                return false;
            }

            InsnList hook = new InsnList();
            hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 3));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 4));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_NAME,
                    HOOK_DESCRIPTOR, false));
            method.instructions.insert(hook);
            return true;
        }
        return false;
    }

    private static boolean patchPlacement(ClassNode node) {
        FieldNode template = fieldOfType(node, TEMPLATE_TYPE);
        FieldNode position = fieldOfType(node, POSITION_TYPE);
        FieldNode settings = fieldOfType(node, SETTINGS_TYPE);
        if (template == null || position == null || settings == null) {
            return false;
        }
        for (MethodNode method : node.methods) {
            if (!PLACE_DESCRIPTOR.equals(method.desc) || hasHook(method, PLACE_HOOK)) {
                continue;
            }
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.IRETURN || instruction.getPrevious() == null
                        || instruction.getPrevious().getOpcode() != Opcodes.ICONST_1) {
                    continue;
                }
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
                hook.add(new VarInsnNode(Opcodes.ALOAD, 3));
                loadField(hook, node, template);
                loadField(hook, node, position);
                loadField(hook, node, settings);
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, PLACE_HOOK,
                        PLACE_HOOK_DESCRIPTOR, false));
                for (AbstractInsnNode cursor = instruction.getPrevious().getPrevious(); cursor != null
                        && cursor.getOpcode() < 0; cursor = cursor.getPrevious()) {
                    if (cursor instanceof FrameNode) {
                        ((FrameNode) cursor).local = Arrays.asList(node.name, "net/minecraft/world/World",
                                "java/util/Random", "net/minecraft/world/gen/structure/StructureBoundingBox");
                    }
                }
                method.instructions.insertBefore(instruction.getPrevious(), hook);
                return true;
            }
        }
        return false;
    }

    private static FieldNode fieldOfType(ClassNode node, String type) {
        for (FieldNode field : node.fields) {
            if (type.equals(field.desc) && (field.access & Opcodes.ACC_STATIC) == 0) {
                return field;
            }
        }
        return null;
    }

    private static void loadField(InsnList instructions, ClassNode node, FieldNode field) {
        instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        instructions.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, field.name, field.desc));
    }

    private static boolean hasHook(MethodNode method, String hook) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (HOOK_OWNER.equals(call.owner) && hook.equals(call.name)) {
                    return true;
                }
            }
        }
        return false;
    }
}
