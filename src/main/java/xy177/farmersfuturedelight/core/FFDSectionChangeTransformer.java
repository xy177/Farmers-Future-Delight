package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDSectionChangeTransformer {
    private static final String TRACKER = "xy177/farmersfuturedelight/core/FFDSectionChanges";
    private static final String FIELD = "ffd$columns";

    private FFDSectionChangeTransformer() {
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (node.interfaces.contains(TRACKER + "$Access")) return bytes;
        boolean found = false;
        for (MethodNode method : node.methods) {
            if ((method.access & Opcodes.ACC_STATIC) != 0) continue;
            boolean set = "(ILnet/minecraft/block/state/IBlockState;)V".equals(method.desc)
                    && ("set".equals(method.name) || "func_186014_b".equals(method.name));
            boolean read = "(Lnet/minecraft/network/PacketBuffer;)V".equals(method.desc)
                    && ("read".equals(method.name) || "func_186010_a".equals(method.name));
            if (!set && !read) continue;
            found |= set;
            InsnList track = new InsnList();
            track.add(new VarInsnNode(Opcodes.ALOAD, 0));
            track.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, FIELD, "[Z"));
            track.add(set ? new VarInsnNode(Opcodes.ILOAD, 1) : new InsnNode(Opcodes.ICONST_M1));
            track.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TRACKER, "changed", "([ZI)V", false));
            method.instructions.insert(track);
        }
        if (!found) return bytes;
        node.interfaces.add(TRACKER + "$Access");
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT, FIELD, "[Z", null, null));
        MethodNode swap = new MethodNode(Opcodes.ACC_PUBLIC, "ffd$swapColumns", "([Z)[Z", null, null);
        swap.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        swap.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, FIELD, "[Z"));
        swap.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        swap.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        swap.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, FIELD, "[Z"));
        swap.instructions.add(new InsnNode(Opcodes.ARETURN));
        node.methods.add(swap);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
