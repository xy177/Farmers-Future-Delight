package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDEnderPearlTransformer {
    private static final String PEARL = "net/minecraft/entity/item/EntityEnderPearl";
    private static final String PLAYER = "net/minecraft/entity/player/EntityPlayerMP";
    private static final String LIVING = "Lnet/minecraft/entity/EntityLivingBase;";
    private static final String NBT = "Lnet/minecraft/nbt/NBTTagCompound;";
    private static final String HIT = "Lnet/minecraft/util/math/RayTraceResult;";
    private static final String HOOK = "xy177/farmersfuturedelight/common/entity/FFDEnderPearls";

    private FFDEnderPearlTransformer() {
    }

    static boolean handles(String name) {
        return "net.minecraft.entity.item.EntityEnderPearl".equals(name)
                || "net.minecraft.entity.player.EntityPlayerMP".equals(name);
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (PEARL.equals(node.name)) patchPearl(node);
        else if (PLAYER.equals(node.name)) patchPlayer(node);
        else return bytes;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void patchPearl(ClassNode node) {
        MethodNode update = method(node, "onUpdate", "func_70071_h_", "()V");
        boolean dev = "onUpdate".equals(update.name);
        MethodNode impact = method(node, "onImpact", "func_70184_a", "(" + HIT + ")V");
        MethodNode travel = method(node, "changeDimension", "changeDimension",
                "(ILnet/minecraftforge/common/util/ITeleporter;)Lnet/minecraft/entity/Entity;");
        resolveThrower(update);
        resolveThrower(impact);
        beforeReturns(update, "afterTick", "(L" + PEARL + ";)V", false);
        patchImpact(impact);
        for (AbstractInsnNode insn : travel.instructions.toArray()) {
            if (insn instanceof FieldInsnNode && insn.getOpcode() == Opcodes.GETFIELD) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if ("I".equals(field.desc) && ("dimension".equals(field.name) || "field_71093_bK".equals(field.name))) {
                    travel.instructions.insertBefore(insn, new VarInsnNode(Opcodes.ILOAD, 1));
                    travel.instructions.set(insn, hook("throwerDimension", "(" + LIVING + "I)I"));
                    break;
                }
            }
        }
        addReleaseOverride(node, dev ? "setDead" : "func_70106_y");
        addReleaseOverride(node, "onRemovedFromWorld");
        addChunkSaveOverride(node, dev ? "writeToNBTOptional" : "func_70039_c");
    }

    private static void resolveThrower(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (("getThrower".equals(call.name) || "func_85052_h".equals(call.name))
                    && ("()" + LIVING).equals(call.desc)) {
                InsnList replacement = new InsnList();
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
                replacement.add(hook("resolveThrower", "(" + LIVING + "L" + PEARL + ";)" + LIVING));
                method.instructions.insert(call, replacement);
                return;
            }
        }
    }

    private static void patchImpact(MethodNode method) {
        LabelNode vanilla = new LabelNode();
        InsnList beginning = new InsnList();
        beginning.add(new VarInsnNode(Opcodes.ALOAD, 0));
        beginning.add(new VarInsnNode(Opcodes.ALOAD, 1));
        beginning.add(hook("crossDimensionImpact", "(L" + PEARL + ";" + HIT + ")Z"));
        beginning.add(new JumpInsnNode(Opcodes.IFEQ, vanilla));
        beginning.add(new InsnNode(Opcodes.RETURN));
        beginning.add(vanilla);
        beginning.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(beginning);
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (("setPositionAndUpdate".equals(call.name) || "func_70634_a".equals(call.name))
                    && "(DDD)V".equals(call.desc)) {
                InsnList sound = new InsnList();
                sound.add(new VarInsnNode(Opcodes.ALOAD, 2));
                sound.add(hook("playTeleportSound", "(" + LIVING + ")V"));
                method.instructions.insert(call, sound);
                return;
            }
        }
    }

    private static void addReleaseOverride(ClassNode node, String name) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, "()V", null, null);
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, name, "()V", false));
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        beforeReturns(method, "release", "(L" + PEARL + ";)V", false);
        node.methods.add(method);
    }

    private static void addChunkSaveOverride(ClassNode node, String name) {
        String descriptor = "(" + NBT + ")Z";
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, descriptor, null, null);
        LabelNode vanilla = new LabelNode();
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(hook("saveWithOwner", "(L" + PEARL + ";)Z"));
        method.instructions.add(new JumpInsnNode(Opcodes.IFEQ, vanilla));
        method.instructions.add(new InsnNode(Opcodes.ICONST_0));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        method.instructions.add(vanilla);
        method.instructions.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, name, descriptor, false));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        node.methods.add(method);
    }

    private static void patchPlayer(ClassNode node) {
        MethodNode save = method(node, "writeEntityToNBT", "func_70014_b", "(" + NBT + ")V");
        beforeReturns(save, "writePlayer", "(L" + PLAYER + ";" + NBT + ")V", true);
    }

    private static void beforeReturns(MethodNode method, String name, String descriptor, boolean secondArgument) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.RETURN) continue;
            InsnList instructions = new InsnList();
            instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            if (secondArgument) instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
            instructions.add(hook(name, descriptor));
            method.instructions.insertBefore(insn, instructions);
        }
    }

    private static MethodNode method(ClassNode node, String name, String srg, String descriptor) {
        for (MethodNode method : node.methods) {
            if (method.desc.equals(descriptor) && (name.equals(method.name) || srg.equals(method.name))) return method;
        }
        throw new IllegalStateException("Missing method " + node.name + "." + name + descriptor);
    }

    private static MethodInsnNode hook(String name, String descriptor) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, name, descriptor, false);
    }
}
