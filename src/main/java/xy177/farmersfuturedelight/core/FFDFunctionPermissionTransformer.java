package xy177.farmersfuturedelight.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class FFDFunctionPermissionTransformer implements IClassTransformer {
    private static final Logger LOGGER = LogManager.getLogger("FFD Function Permission Core");
    private static final String TARGET_CLASS = "net.minecraft.advancements.FunctionManager$1";
    private static final String CONFIG_CLASS = "xy177/farmersfuturedelight/common/FFDConfig";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) {
            return null;
        }
        String className = transformedName == null ? name : transformedName;
        if (!TARGET_CLASS.equals(className)) {
            return basicClass;
        }
        ClassReader reader = new ClassReader(basicClass);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        boolean patched = false;
        for (MethodNode method : node.methods) {
            if (!"(ILjava/lang/String;)Z".equals(method.desc)
                    || !("canUseCommand".equals(method.name)
                    || "func_70003_b".equals(method.name))) {
                continue;
            }
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.IF_ICMPGT) continue;
                AbstractInsnNode limit = instruction.getPrevious();
                while (limit != null && limit.getOpcode() < 0) limit = limit.getPrevious();
                if (limit == null || limit.getOpcode() != Opcodes.ICONST_2) continue;
                method.instructions.insert(limit, new MethodInsnNode(Opcodes.INVOKESTATIC, CONFIG_CLASS,
                        "functionPermissionLimit", "(I)I", false));
                patched = true;
                break;
            }
        }
        if (!patched) {
            LOGGER.warn("Could not find FunctionManager function permission check in {}", className);
            return basicClass;
        }
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
