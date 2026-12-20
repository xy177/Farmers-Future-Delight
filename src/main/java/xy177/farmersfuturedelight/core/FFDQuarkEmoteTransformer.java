package xy177.farmersfuturedelight.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class FFDQuarkEmoteTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraft.client.model.ModelBiped".equals(transformedName)) return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!("setRotationAngles".equals(method.name) || "func_78087_a".equals(method.name))
                    || !"(FFFFFFLnet/minecraft/entity/Entity;)V".equals(method.desc)) continue;
            boolean patched = false;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("vazkii/quark/base/asm/ASMHooks".equals(call.owner)
                        && "updateEmotes".equals(call.name)
                        && "(Lnet/minecraft/entity/Entity;)V".equals(call.desc)) {
                    method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                    call.owner = "xy177/farmersfuturedelight/client/FFDClientSwimmingHooks";
                    call.name = "updateQuarkEmotes";
                    call.desc = "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/model/ModelBiped;)V";
                    patched = true;
                }
            }
            if (patched) {
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                return writer.toByteArray();
            }
        }
        return bytes;
    }
}
