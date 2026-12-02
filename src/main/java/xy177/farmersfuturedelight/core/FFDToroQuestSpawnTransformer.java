package xy177.farmersfuturedelight.core;

import net.minecraft.launchwrapper.IClassTransformer;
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

public final class FFDToroQuestSpawnTransformer implements IClassTransformer {
    private static final String TARGET = "net.torocraft.toroquest.EventHandlers";
    private static final String JOIN_EVENT = "(Lnet/minecraftforge/event/entity/EntityJoinWorldEvent;)";
    private static final String HOOKS = "xy177/farmersfuturedelight/common/raid/FFDRaidCaptains";
    private static volatile boolean active;

    public static boolean isActive() {
        return active;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || !TARGET.equals(transformedName == null ? name : transformedName)) return basicClass;

        ClassReader reader = new ClassReader(basicClass);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!"onEntitySpawn".equals(method.name) || !(JOIN_EVENT + "V").equals(method.desc)
                    || !checksVillageSpawnDistance(method)) continue;

            LabelNode originalStart = new LabelNode();
            InsnList guard = new InsnList();
            guard.add(new VarInsnNode(Opcodes.ALOAD, 1));
            guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isToroQuestRaidOrPatrol", JOIN_EVENT + "Z", false));
            guard.add(new JumpInsnNode(Opcodes.IFEQ, originalStart));
            guard.add(new InsnNode(Opcodes.RETURN));
            guard.add(originalStart);
            guard.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            method.instructions.insert(guard);

            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            byte[] patched = writer.toByteArray();
            active = true;
            return patched;
        }
        return basicClass;
    }

    private static boolean checksVillageSpawnDistance(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.GETSTATIC) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if ("net/torocraft/toroquest/config/ToroQuestConfiguration".equals(field.owner)
                    && "disableMobSpawningNearVillage".equals(field.name) && "I".equals(field.desc)) return true;
        }
        return false;
    }
}
