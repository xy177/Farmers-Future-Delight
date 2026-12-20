package xy177.farmersfuturedelight.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class FFDArmorTrimTransformer implements IClassTransformer {
    private static final String MODEL = "net/minecraft/client/model/ModelBase";
    private static final String SLOT = "Lnet/minecraft/inventory/EntityEquipmentSlot;";
    private static final String RENDER = "(Lnet/minecraft/entity/Entity;FFFFFF)V";
    private static final String HOOK = "xy177/farmersfuturedelight/client/render/ArmorTrimRenderer";
    private static final String LAYER = "Lnet/minecraft/client/renderer/entity/layers/LayerArmorBase;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraft.client.renderer.entity.layers.LayerArmorBase".equals(
                transformedName == null ? name : transformedName)) return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!("(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF" + SLOT + ")V").equals(method.desc)) continue;
            boolean patched = false;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode) instruction).owner)) {
                    return bytes;
                }
                if (instruction instanceof FieldInsnNode && instruction.getOpcode() == Opcodes.GETFIELD
                        && isGlintFlag(node.name, (FieldInsnNode) instruction)) {
                    patched |= insertAfterArmorRender(method, instruction);
                }
            }
            if (!patched) continue;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        LogManager.getLogger("FFD").warn("No compatible humanoid armor layer for armor trim rendering");
        return bytes;
    }

    public static boolean isGlintFlag(String owner, FieldInsnNode field) {
        return owner.equals(field.owner) && "Z".equals(field.desc)
                && ("skipRenderGlint".equals(field.name) || "field_177193_i".equals(field.name));
    }

    public static boolean insertAfterArmorRender(MethodNode method, AbstractInsnNode flag) {
        AbstractInsnNode receiver = previousInstruction(flag);
        if (!(receiver instanceof VarInsnNode) || receiver.getOpcode() != Opcodes.ALOAD
                || ((VarInsnNode) receiver).var != 0) return false;
        AbstractInsnNode render = previousInstruction(receiver);
        if (!(render instanceof MethodInsnNode) || render.getOpcode() != Opcodes.INVOKEVIRTUAL) return false;
        MethodInsnNode call = (MethodInsnNode) render;
        if (!MODEL.equals(call.owner) || !RENDER.equals(call.desc)
                || !("render".equals(call.name) || "func_78088_a".equals(call.name))) return false;

        VarInsnNode[] args = new VarInsnNode[8];
        AbstractInsnNode previous = render;
        for (int i = args.length - 1; i >= 0; --i) {
            previous = previousInstruction(previous);
            if (!(previous instanceof VarInsnNode)
                    || previous.getOpcode() != (i < 2 ? Opcodes.ALOAD : Opcodes.FLOAD)) return false;
            args[i] = (VarInsnNode) previous;
        }
        InsnList overlay = new InsnList();
        overlay.add(new VarInsnNode(Opcodes.ALOAD, 0));
        overlay.add(new VarInsnNode(Opcodes.ALOAD, 9));
        for (VarInsnNode arg : args) overlay.add(new VarInsnNode(arg.getOpcode(), arg.var));
        overlay.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "render",
                "(" + LAYER + SLOT + "L" + MODEL + ";" + RENDER.substring(1), false));
        method.instructions.insert(render, overlay);
        return true;
    }

    public static AbstractInsnNode previousInstruction(AbstractInsnNode instruction) {
        do {
            instruction = instruction.getPrevious();
        } while (instruction != null && instruction.getOpcode() < 0);
        return instruction;
    }
}
