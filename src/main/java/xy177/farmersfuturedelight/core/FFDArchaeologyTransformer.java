package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDArchaeologyTransformer {
    private static final String DESERT_WELLS = "net/minecraft/world/gen/feature/WorldGenDesertWells";
    private static final String DESERT_PYRAMID = "net/minecraft/world/gen/structure/ComponentScatteredFeaturePieces$DesertPyramid";
    private static final String ARGUMENTS = "(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;)Z";
    private static final String PIECE_ARGUMENTS = "(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/world/gen/structure/StructureBoundingBox;)Z";
    private static final String HOOKS = "xy177/farmersfuturedelight/common/worldgen/FFDArchaeology";
    private static final String PLACE_PYRAMID = "ffd$placeBasePyramid";

    private FFDArchaeologyTransformer() {
    }

    static boolean handles(String name) {
        return "net.minecraft.world.biome.BiomeDesert".equals(name) || DESERT_PYRAMID.replace('/', '.').equals(name);
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean changed = DESERT_PYRAMID.equals(node.name) ? patchPyramid(node) : patchWells(node);
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean patchPyramid(ClassNode node) {
        if (node.methods.stream().anyMatch(method -> PLACE_PYRAMID.equals(method.name))) return false;
        for (MethodNode method : node.methods) {
            if (!("addComponentParts".equals(method.name) || "func_74875_a".equals(method.name))
                    || !PIECE_ARGUMENTS.equals(method.desc)) continue;
            MethodNode wrapper = new MethodNode(Opcodes.ACC_PUBLIC, method.name, method.desc, null, null);
            method.name = PLACE_PYRAMID;
            method.access = Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC;
            for (int argument = 0; argument < 4; ++argument) {
                wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, argument));
            }
            wrapper.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.name,
                    PLACE_PYRAMID, method.desc, false));
            wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
            wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 3));
            wrapper.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "addPyramidExcavation",
                    "(ZL" + DESERT_PYRAMID + ";Lnet/minecraft/world/World;"
                    + "Lnet/minecraft/world/gen/structure/StructureBoundingBox;)Z", false));
            wrapper.instructions.add(new InsnNode(Opcodes.IRETURN));
            wrapper.maxStack = 4;
            wrapper.maxLocals = 4;
            node.methods.add(wrapper);
            return true;
        }
        return false;
    }

    private static boolean patchWells(ClassNode node) {
        boolean changed = false;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !DESERT_WELLS.equals(call.owner)
                        || !ARGUMENTS.equals(call.desc)
                        || !("generate".equals(call.name) || "func_180709_b".equals(call.name))) continue;
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "generateDesertWell", "(L" + DESERT_WELLS + ";" + ARGUMENTS.substring(1), false));
                changed = true;
            }
        }
        return changed;
    }
}
