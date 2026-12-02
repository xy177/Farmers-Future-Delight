package xy177.farmersfuturedelight.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class FFDArmorTrimTransformer implements IClassTransformer {
    private static final String MODEL = "net/minecraft/client/model/ModelBase";
    private static final String SLOT = "Lnet/minecraft/inventory/EntityEquipmentSlot;";
    private static final String RENDER = "(Lnet/minecraft/entity/Entity;FFFFFF)V";
    private static final String HOOK = "xy177/farmersfuturedelight/client/render/ArmorTrimRenderer";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraft.client.renderer.entity.layers.LayerArmorBase".equals(
                transformedName == null ? name : transformedName)) return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!("(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF" + SLOT + ")V").equals(method.desc)) continue;
            MethodInsnNode lastRender = null;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (HOOK.equals(call.owner)) return bytes;
                if (MODEL.equals(call.owner) && RENDER.equals(call.desc)
                        && ("render".equals(call.name) || "func_78088_a".equals(call.name))) {
                    lastRender = call;
                }
            }
            if (lastRender == null) continue;
            VarInsnNode[] args = new VarInsnNode[8];
            AbstractInsnNode previous = lastRender;
            for (int i = args.length - 1; i >= 0; --i) {
                do {
                    previous = previous.getPrevious();
                } while (previous != null && previous.getOpcode() < 0);
                if (!(previous instanceof VarInsnNode)
                        || previous.getOpcode() != (i < 2 ? Opcodes.ALOAD : Opcodes.FLOAD)) break;
                args[i] = (VarInsnNode) previous;
            }
            if (args[0] == null) continue;
            InsnList overlay = new InsnList();
            overlay.add(new VarInsnNode(Opcodes.ALOAD, 9));
            for (VarInsnNode arg : args) overlay.add(new VarInsnNode(arg.getOpcode(), arg.var));
            overlay.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "render",
                    "(" + SLOT + "L" + MODEL + ";" + RENDER.substring(1), false));
            method.instructions.insert(lastRender, overlay);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        LogManager.getLogger("FFD").warn("No compatible humanoid armor layer for armor trim rendering");
        return bytes;
    }
}
