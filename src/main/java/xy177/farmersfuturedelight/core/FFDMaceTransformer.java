package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDMaceTransformer {
    private static final String PLAYER = "net/minecraft/entity/player/EntityPlayer";
    private static final String ENTITY = "net/minecraft/entity/Entity";
    private static final String LIVING = "net/minecraft/entity/EntityLivingBase";
    private static final String DAMAGE_SOURCE = "net/minecraft/util/DamageSource";
    private static final String ENCHANTMENT = "net/minecraft/enchantment/Enchantment";
    private static final String SPECIAL_ARMOR = "net/minecraftforge/common/ISpecialArmor$ArmorProperties";
    private static final String RLCOMBAT_HELPERS = "bettercombat/mod/util/Helpers";
    private static final String HOOK = "xy177/farmersfuturedelight/common/item/ItemMace";

    private FFDMaceTransformer() {
    }

    static boolean handles(String name) {
        return "net.minecraft.entity.player.EntityPlayer".equals(name)
                || "net.minecraft.entity.EntityLivingBase".equals(name)
                || "net.minecraft.enchantment.Enchantment".equals(name)
                || "net.minecraftforge.common.ISpecialArmor$ArmorProperties".equals(name)
                || "bettercombat.mod.util.Helpers".equals(name);
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        switch (node.name) {
            case PLAYER:
                patchAttack(node);
                break;
            case LIVING:
                patchArmor(node, "applyArmorCalculations", "func_70655_b", "(L" + DAMAGE_SOURCE + ";F)F", 1);
                break;
            case SPECIAL_ARMOR:
                patchArmor(node, "applyArmor", "applyArmor",
                        "(L" + LIVING + ";Lnet/minecraft/util/NonNullList;L" + DAMAGE_SOURCE + ";D)F", 2);
                break;
            case RLCOMBAT_HELPERS:
                patchRLCombatAttack(node);
                break;
            case ENCHANTMENT:
                patchEnchantments(node);
                break;
            default:
                return bytes;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static void patchAttack(ClassNode node) {
        MethodNode method = method(node, "attackTargetEntityWithCurrentItem", "func_71059_n",
                "(Lnet/minecraft/entity/Entity;)V");
        int storesAfterCooldown = 0;
        boolean patchedDamage = false;
        boolean patchedSource = false;
        boolean patchedTarget = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (storesAfterCooldown > 0 && instruction.getOpcode() == Opcodes.FSTORE
                    && ++storesAfterCooldown == 3) {
                method.instructions.insertBefore(instruction, new VarInsnNode(Opcodes.ALOAD, 0));
                method.instructions.insertBefore(instruction, hook("addSmashDamage", "(FL" + PLAYER + ";)F"));
                storesAfterCooldown = 0;
                patchedDamage = true;
            }
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (PLAYER.equals(call.owner) && "(F)F".equals(call.desc)
                    && named(call.name, "getCooledAttackStrength", "func_184825_o")) {
                storesAfterCooldown = 1;
            }
            if (DAMAGE_SOURCE.equals(call.owner) && named(call.name, "causePlayerDamage", "func_76365_a")) {
                patchAttackSource(method, call, false);
                patchedSource = true;
            }
            if (patchedSource && !patchedTarget && ENTITY.equals(call.owner)
                    && ("(L" + DAMAGE_SOURCE + ";F)Z").equals(call.desc)
                    && named(call.name, "attackEntityFrom", "func_70097_a")) {
                patchDamageCall(method, call, false);
                patchedTarget = true;
            }
        }
        if (!patchedDamage || !patchedSource || !patchedTarget) {
            throw new IllegalStateException("Missing mace player attack hooks");
        }
    }

    public static void patchRLCombatAttack(ClassNode node) {
        MethodNode method = method(node, "attackTargetEntityItem", "attackTargetEntityItem",
                "(L" + PLAYER + ";L" + ENTITY + ";ZDDD)V");
        boolean patchedSource = false;
        boolean patchedTarget = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!patchedSource && DAMAGE_SOURCE.equals(call.owner)
                    && named(call.name, "causePlayerDamage", "func_76365_a")
                    && ("(L" + PLAYER + ";)L" + DAMAGE_SOURCE + ";").equals(call.desc)) {
                patchAttackSource(method, call, true);
                patchedSource = true;
            } else if (!patchedTarget && ENTITY.equals(call.owner)
                    && ("(L" + DAMAGE_SOURCE + ";F)Z").equals(call.desc)
                    && named(call.name, "attackEntityFrom", "func_70097_a")) {
                patchDamageCall(method, call, true);
                patchedTarget = true;
            }
        }
        if (!patchedSource || !patchedTarget) {
            throw new IllegalStateException("Missing RLCombat attack hooks in " + node.name
                    + ": source=" + patchedSource + ", target=" + patchedTarget);
        }
    }

    public static void patchAttackSource(MethodNode method, MethodInsnNode call, boolean rlCombat) {
        InsnList adjust = new InsnList();
        adjust.add(new VarInsnNode(Opcodes.ALOAD, 0));
        adjust.add(rlCombat ? new VarInsnNode(Opcodes.ILOAD, 2) : new InsnNode(Opcodes.ICONST_0));
        adjust.add(hook("applyMaceDamageSource",
                "(L" + DAMAGE_SOURCE + ";L" + PLAYER + ";Z)L" + DAMAGE_SOURCE + ";"));
        method.instructions.insert(call, adjust);
    }

    public static void patchDamageCall(MethodNode method, MethodInsnNode call, boolean rlCombat) {
        int target = method.maxLocals++;
        int source = method.maxLocals++;
        int damage = method.maxLocals++;
        InsnList before = new InsnList();
        if (rlCombat) {
            before.add(new VarInsnNode(Opcodes.ALOAD, 0));
            before.add(new VarInsnNode(Opcodes.ILOAD, 2));
            before.add(hook("addSmashDamageForHand", "(FL" + PLAYER + ";Z)F"));
        }
        before.add(new VarInsnNode(Opcodes.FSTORE, damage));
        before.add(new VarInsnNode(Opcodes.ASTORE, source));
        before.add(new InsnNode(Opcodes.DUP));
        before.add(new VarInsnNode(Opcodes.ASTORE, target));
        before.add(new VarInsnNode(Opcodes.ALOAD, source));
        before.add(new VarInsnNode(Opcodes.FLOAD, damage));
        method.instructions.insertBefore(call, before);

        InsnList after = new InsnList();
        after.add(new VarInsnNode(Opcodes.ALOAD, target));
        after.add(new VarInsnNode(Opcodes.ALOAD, source));
        after.add(new VarInsnNode(Opcodes.FLOAD, damage));
        after.add(hook("onAttackResult", "(ZL" + ENTITY + ";L" + DAMAGE_SOURCE + ";F)Z"));
        method.instructions.insert(call, after);
    }

    public static void patchArmor(ClassNode node, String name, String srg, String desc, int sourceSlot) {
        MethodNode method = method(node, name, srg, desc);
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/util/CombatRules".equals(call.owner) && "(FFF)F".equals(call.desc)
                    && named(call.name, "getDamageAfterAbsorb", "func_189427_a")) {
                int damageSlot = method.maxLocals++;
                int armorSlot = method.maxLocals++;
                int toughnessSlot = method.maxLocals++;
                InsnList arguments = new InsnList();
                arguments.add(new VarInsnNode(Opcodes.FSTORE, toughnessSlot));
                arguments.add(new VarInsnNode(Opcodes.FSTORE, armorSlot));
                arguments.add(new VarInsnNode(Opcodes.FSTORE, damageSlot));
                arguments.add(new VarInsnNode(Opcodes.FLOAD, damageSlot));
                arguments.add(new VarInsnNode(Opcodes.FLOAD, armorSlot));
                arguments.add(new VarInsnNode(Opcodes.FLOAD, toughnessSlot));
                method.instructions.insertBefore(call, arguments);

                InsnList breach = new InsnList();
                breach.add(new VarInsnNode(Opcodes.FLOAD, damageSlot));
                breach.add(new VarInsnNode(Opcodes.ALOAD, sourceSlot));
                breach.add(hook("applyBreachAfterArmor", "(FFL" + DAMAGE_SOURCE + ";)F"));
                method.instructions.insert(call, breach);
                return;
            }
        }
        throw new IllegalStateException("Missing mace armor calculation in " + node.name);
    }

    public static void patchEnchantments(ClassNode node) {
        String item = "Lnet/minecraft/item/ItemStack;";
        MethodNode method = method(node, "canApply", "func_92089_a", "(" + item + ")Z");
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            method.instructions.insertBefore(instruction, new VarInsnNode(Opcodes.ALOAD, 0));
            method.instructions.insertBefore(instruction, new VarInsnNode(Opcodes.ALOAD, 1));
            method.instructions.insertBefore(instruction,
                    hook("canApplyEnchantment", "(ZL" + ENCHANTMENT + ";" + item + ")Z"));
        }
    }

    static void patchClientEvent(MethodNode method) {
        LabelNode next = new LabelNode();
        InsnList instructions = new InsnList();
        instructions.add(new VarInsnNode(Opcodes.ILOAD, 2));
        instructions.add(new VarInsnNode(Opcodes.ALOAD, 3));
        instructions.add(new VarInsnNode(Opcodes.ILOAD, 4));
        instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/client/particle/ParticleMaceSmash",
                "handleEvent", "(ILnet/minecraft/util/math/BlockPos;I)Z", false));
        instructions.add(new JumpInsnNode(Opcodes.IFEQ, next));
        instructions.add(new InsnNode(Opcodes.RETURN));
        instructions.add(next);
        instructions.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(instructions);
    }

    public static MethodInsnNode hook(String name, String desc) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, name, desc, false);
    }

    public static MethodNode method(ClassNode node, String name, String srg, String desc) {
        for (MethodNode method : node.methods) {
            if (desc.equals(method.desc) && named(method.name, name, srg)) return method;
        }
        throw new IllegalStateException("Missing " + name + desc + " in " + node.name);
    }

    public static boolean named(String name, String mcp, String srg) {
        return mcp.equals(name) || srg.equals(name);
    }
}
