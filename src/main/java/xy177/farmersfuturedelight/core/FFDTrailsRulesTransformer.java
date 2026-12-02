package xy177.farmersfuturedelight.core;

import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDTrailsRulesTransformer {
    private static final String CART = "net/minecraft/entity/item/EntityMinecart";
    private static final String CONTAINER = "net/minecraft/inventory/ContainerEnchantment";
    private static final String TABLE = "net/minecraft/block/BlockEnchantmentTable";
    private static final String WORLD = "Lnet/minecraft/world/World;";
    private static final String POS = "Lnet/minecraft/util/math/BlockPos;";
    private static final String ITEM = "Lnet/minecraft/item/Item;";
    private static final String DROP = "Lnet/minecraft/entity/item/EntityItem;";
    private static final String POWER = "(" + WORLD + POS + ")F";
    private static final String DISPLAY = "(Lnet/minecraft/block/state/IBlockState;" + WORLD + POS + "Ljava/util/Random;)V";
    private static final String HOOK = "xy177/farmersfuturedelight/core/FFDTrailsRules";

    private FFDTrailsRulesTransformer() {
    }

    static boolean handles(String name) {
        if (name == null) return false;
        switch (name) {
            case "net.minecraft.entity.item.EntityMinecart":
            case "net.minecraft.entity.item.EntityMinecartChest":
            case "net.minecraft.entity.item.EntityMinecartFurnace":
            case "net.minecraft.entity.item.EntityMinecartHopper":
            case "net.minecraft.entity.item.EntityMinecartTNT":
            case "net.minecraft.inventory.ContainerEnchantment":
            case "net.minecraft.block.BlockEnchantmentTable":
                return true;
            default:
                return false;
        }
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            boolean container = CONTAINER.equals(node.name);
            boolean table = TABLE.equals(node.name);
            if (container ? !matches(method, "onCraftMatrixChanged", "func_75130_a",
                    "(Lnet/minecraft/inventory/IInventory;)V")
                    : table ? !matches(method, "randomDisplayTick", "func_180655_c", DISPLAY)
                    : !matches(method, "killMinecart", "func_94095_a", "(Lnet/minecraft/util/DamageSource;)V")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode) insn).owner)) return bytes;
            }
            boolean changed = container ? patchEnchanting(method) : table ? patchParticles(node, method)
                    : patchMinecart(node, method);
            if (!changed) {
                LogManager.getLogger("FFD").warn("Cannot apply modern trails rule to {}.{}", node.name, method.name);
                return bytes;
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        return bytes;
    }

    private static boolean patchMinecart(ClassNode node, MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (CART.equals(node.name)) {
                if (!(insn instanceof FieldInsnNode) || insn.getOpcode() != Opcodes.GETSTATIC) continue;
                FieldInsnNode field = (FieldInsnNode) insn;
                if (!"net/minecraft/init/Items".equals(field.owner) || !ITEM.equals(field.desc)
                        || !("MINECART".equals(field.name) || "field_151143_au".equals(field.name))) continue;
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(call("minecartDrop", "(" + ITEM + "L" + CART + ";)" + ITEM));
                method.instructions.insert(field, hook);
                return true;
            }
            if (!(insn instanceof MethodInsnNode) || insn.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
            MethodInsnNode drop = (MethodInsnNode) insn;
            if (!matches(drop, "entityDropItem", "func_70099_a", "(Lnet/minecraft/item/ItemStack;F)" + DROP)
                    && !matches(drop, "dropItemWithOffset", "func_145778_a", "(" + ITEM + "IF)" + DROP)) continue;
            if (nextCode(drop) == null || nextCode(drop).getOpcode() != Opcodes.POP) continue;
            method.instructions.set(drop, call("dropMinecartBlock", "(L" + CART + ";" + drop.desc.substring(1)));
            return true;
        }
        return false;
    }

    private static boolean patchEnchanting(MethodNode method) {
        List<MethodInsnNode> power = new ArrayList<>();
        List<AbstractInsnNode> gates = new ArrayList<>();
        FieldInsnNode table = null;
        JumpInsnNode reject = null;
        int[] gate = {Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.ALOAD, Opcodes.GETFIELD,
                Opcodes.ILOAD, Opcodes.ICONST_0, Opcodes.ILOAD, Opcodes.INVOKEVIRTUAL, Opcodes.INVOKEVIRTUAL};
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode invoke = (MethodInsnNode) insn;
            if (isPower(invoke)) {
                power.add(invoke);
            } else if (isAir(invoke)) {
                AbstractInsnNode jump = nextCode(insn);
                if (!(jump instanceof JumpInsnNode) || jump.getOpcode() != Opcodes.IFEQ
                        || (reject != null && reject.label != ((JumpInsnNode) jump).label)) return false;
                reject = (JumpInsnNode) jump;
                AbstractInsnNode[] parts = new AbstractInsnNode[gate.length];
                AbstractInsnNode cursor = insn;
                for (int i = gate.length - 1; i >= 0; i--) {
                    int expected = i == 5 && table != null ? Opcodes.ICONST_1 : gate[i];
                    if (cursor == null || cursor.getOpcode() != expected) return false;
                    parts[i] = cursor;
                    cursor = previousCode(cursor);
                }
                FieldInsnNode pos = (FieldInsnNode) parts[3];
                if (((VarInsnNode) parts[0]).var != 0 || ((VarInsnNode) parts[2]).var != 0
                        || !WORLD.equals(((FieldInsnNode) parts[1]).desc) || !POS.equals(pos.desc)
                        || (table != null && (!table.owner.equals(pos.owner) || !table.name.equals(pos.name)))
                        || !matches((MethodInsnNode) parts[7], "add", "func_177982_a", "(III)" + POS)) return false;
                table = pos;
                for (AbstractInsnNode part : parts) gates.add(part);
                gates.add(jump);
            }
        }
        if (table == null || gates.size() != 2 * (gate.length + 1) || power.size() != 6) return false;
        for (AbstractInsnNode insn : gates) method.instructions.remove(insn);
        for (MethodInsnNode invoke : power) {
            InsnList position = new InsnList();
            position.add(new VarInsnNode(Opcodes.ALOAD, 0));
            position.add(new FieldInsnNode(Opcodes.GETFIELD, table.owner, table.name, POS));
            method.instructions.insertBefore(invoke, position);
            method.instructions.set(invoke, call("getEnchantPower", "(" + WORLD + POS + POS + ")F"));
        }
        return true;
    }

    private static boolean patchParticles(ClassNode node, MethodNode method) {
        MethodInsnNode inherited = null;
        int checks = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode invoke = (MethodInsnNode) insn;
            if (invoke.getOpcode() == Opcodes.INVOKESPECIAL && node.superName.equals(invoke.owner)
                    && matches(invoke, "randomDisplayTick", "func_180655_c", DISPLAY)) inherited = invoke;
            if (isPower(invoke)) checks++;
        }
        if (inherited == null || checks != 1 || !method.tryCatchBlocks.isEmpty()) return false;
        while (inherited.getNext() != null) method.instructions.remove(inherited.getNext());
        method.localVariables = null;
        for (int local = 2; local <= 4; local++) method.instructions.add(new VarInsnNode(Opcodes.ALOAD, local));
        method.instructions.add(call("enchantingParticles", "(" + WORLD + POS + "Ljava/util/Random;)V"));
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        return true;
    }

    private static boolean isAir(MethodInsnNode invoke) {
        return "net/minecraft/world/World".equals(invoke.owner)
                && matches(invoke, "isAirBlock", "func_175623_d", "(" + POS + ")Z");
    }

    private static boolean isPower(MethodInsnNode invoke) {
        return "net/minecraftforge/common/ForgeHooks".equals(invoke.owner)
                && matches(invoke, "getEnchantPower", "getEnchantPower", POWER);
    }

    private static AbstractInsnNode previousCode(AbstractInsnNode insn) {
        do { insn = insn.getPrevious(); } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }

    private static AbstractInsnNode nextCode(AbstractInsnNode insn) {
        do { insn = insn.getNext(); } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }

    private static boolean matches(MethodNode method, String mcp, String srg, String desc) {
        return desc.equals(method.desc) && (mcp.equals(method.name) || srg.equals(method.name));
    }

    private static boolean matches(MethodInsnNode method, String mcp, String srg, String desc) {
        return desc.equals(method.desc) && (mcp.equals(method.name) || srg.equals(method.name));
    }

    private static MethodInsnNode call(String name, String desc) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, name, desc, false);
    }
}
