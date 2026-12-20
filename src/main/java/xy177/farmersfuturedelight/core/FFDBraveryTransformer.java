package xy177.farmersfuturedelight.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDBraveryTransformer {
    private static final String ENTITY = "net/minecraft/entity/Entity";
    private static final String WOLF = "net/minecraft/entity/passive/EntityWolf";
    private static final String SLIME = "net/minecraft/block/BlockSlime";
    private static final String ITEM = "net/minecraft/item/Item";
    private static final String SPAWNER = "net/minecraft/block/BlockMobSpawner";
    private static final String STACK = "net/minecraft/item/ItemStack";
    private static final String WORLD = "Lnet/minecraft/world/World;";
    private static final String RARITY = "Lnet/minecraft/item/EnumRarity;";
    private static final String RULES = "xy177/farmersfuturedelight/common/FFDBraveryRules";
    private static final Set<String> PROJECTILES = new HashSet<>(Arrays.asList(
            "net/minecraft/entity/projectile/EntityArrow", "net/minecraft/entity/projectile/EntityThrowable",
            "net/minecraft/entity/projectile/EntityFireball", "net/minecraft/entity/projectile/EntityFishHook"));

    private FFDBraveryTransformer() {
    }

    static boolean handles(String name) {
        if (name == null) return false;
        String key = name.replace('.', '/');
        return ENTITY.equals(key) || WOLF.equals(key) || SLIME.equals(key)
                || ITEM.equals(key) || STACK.equals(key) || SPAWNER.equals(key) || PROJECTILES.contains(key);
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        String entity = "L" + ENTITY + ";";
        String stack = "L" + STACK + ";";
        switch (node.name) {
            case WOLF:
                patchWolf(node);
                break;
            case ENTITY:
                injectReturn(method(node, "getPortalCooldown", "func_82147_ab", "()I"), Opcodes.IRETURN,
                        "portalCooldown", "(I" + entity + ")I", 0);
                injectReturn(method(node, "getMaxInPortalTime", "func_82145_z", "()I"), Opcodes.IRETURN,
                        "portalEntryDelay", "(I" + entity + ")I", 0);
                break;
            case SLIME:
                MethodNode fall = method(node, "onFallenUpon", "func_180658_a",
                        "(" + WORLD + "Lnet/minecraft/util/math/BlockPos;" + entity + "F)V");
                for (AbstractInsnNode insn : fall.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (call.getOpcode() == Opcodes.INVOKESPECIAL && fall.desc.equals(call.desc)) {
                        InsnList skipDamage = new InsnList();
                        skipDamage.add(new InsnNode(Opcodes.POP));
                        skipDamage.add(new InsnNode(Opcodes.POP2));
                        skipDamage.add(new InsnNode(Opcodes.POP2));
                        fall.instructions.insertBefore(call, skipDamage);
                        fall.instructions.remove(call);
                        break;
                    }
                }
                break;
            case SPAWNER:
                addSpawnerSounds(node);
                break;
            case ITEM:
                String rarity = "Lnet/minecraftforge/common/IRarity;";
                injectReturn(method(node, "getForgeRarity", "getForgeRarity", "(" + stack + ")" + rarity),
                        Opcodes.ARETURN, "forgeRarity", "(" + rarity + stack + ")" + rarity, 1);
                break;
            case STACK:
                injectReturn(method(node, "getRarity", "func_77953_t", "()" + RARITY), Opcodes.ARETURN,
                        "rarity", "(" + RARITY + stack + ")" + RARITY, 0);
                break;
            default:
                if (!PROJECTILES.contains(node.name)) return bytes;
                MethodNode update = method(node, "onUpdate", "func_70071_h_", "()V");
                InsnList before = new InsnList();
                before.add(new VarInsnNode(Opcodes.ALOAD, 0));
                before.add(hook("beforeProjectileTick", "(" + entity + ")V"));
                update.instructions.insert(before);
                injectReturn(update, Opcodes.RETURN, "afterProjectileTick", "(" + entity + ")V", 0);
                break;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static void addSpawnerSounds(ClassNode node) {
        String soundType = "Lnet/minecraft/block/SoundType;";
        MethodNode sound = new MethodNode(Opcodes.ACC_PUBLIC, "getSoundType",
                "(Lnet/minecraft/block/state/IBlockState;" + WORLD + "Lnet/minecraft/util/math/BlockPos;L"
                        + ENTITY + ";)" + soundType, null, null);
        sound.instructions.add(new org.objectweb.asm.tree.FieldInsnNode(Opcodes.GETSTATIC,
                "xy177/farmersfuturedelight/common/registry/FFDSounds", "SPAWNER", soundType));
        sound.instructions.add(new InsnNode(Opcodes.ARETURN));
        node.methods.add(sound);
    }

    public static void patchWolf(ClassNode node) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("()Z".equals(call.desc) && ("isWolfsFavoriteMeat".equals(call.name)
                        || "func_77845_h".equals(call.name))) {
                    method.instructions.insertBefore(call, new InsnNode(Opcodes.DUP));
                    InsnList result = new InsnList();
                    result.add(new InsnNode(Opcodes.SWAP));
                    result.add(hook("wolfFood", "(ZLnet/minecraft/item/ItemFood;)Z"));
                    method.instructions.insert(call, result);
                }
            }
        }
    }

    public static void injectReturn(MethodNode method, int opcode, String name, String descriptor, int... locals) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != opcode) continue;
            InsnList instructions = new InsnList();
            for (int local : locals) instructions.add(new VarInsnNode(Opcodes.ALOAD, local));
            instructions.add(hook(name, descriptor));
            method.instructions.insertBefore(insn, instructions);
        }
    }

    public static MethodNode method(ClassNode node, String name, String srg, String descriptor) {
        for (MethodNode method : node.methods) {
            if (method.desc.equals(descriptor) && (name.equals(method.name) || srg.equals(method.name))) return method;
        }
        throw new IllegalStateException("Missing method " + node.name + "." + name + descriptor);
    }

    public static MethodInsnNode hook(String name, String descriptor) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, RULES, name, descriptor, false);
    }
}
