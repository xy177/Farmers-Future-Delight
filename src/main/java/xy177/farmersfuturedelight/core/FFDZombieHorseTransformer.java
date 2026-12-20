package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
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

final class FFDZombieHorseTransformer implements Opcodes {
    private static final String HOOK = "xy177/farmersfuturedelight/common/entity/FFDZombieHorseBehavior";
    private static final String HORSE = "Lnet/minecraft/entity/passive/EntityZombieHorse;";
    private static final String PLAYER = "Lnet/minecraft/entity/player/EntityPlayer;";
    private static final String HAND = "Lnet/minecraft/util/EnumHand;";
    private static final String SPAWN_DATA = "Lnet/minecraft/entity/IEntityLivingData;";
    private static final String NBT = "(Lnet/minecraft/nbt/NBTTagCompound;)V";

    private FFDZombieHorseTransformer() {
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean srg = node.methods.stream().anyMatch(method -> "func_110147_ax".equals(method.name));
        String interact = srg ? "func_184645_a" : "processInteract";
        for (MethodNode method : node.methods) {
            if (method.name.equals(srg ? "func_110147_ax" : "applyEntityAttributes") && "()V".equals(method.desc)) {
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() == RETURN) {
                        InsnList apply = new InsnList();
                        apply.add(new VarInsnNode(ALOAD, 0));
                        apply.add(hook("applyAttributes", "(" + HORSE + ")V"));
                        method.instructions.insertBefore(instruction, apply);
                    }
                }
            }
            if (interact.equals(method.name) && ("(" + PLAYER + HAND + ")Z").equals(method.desc)) {
                LabelNode legacy = new LabelNode();
                InsnList interactHook = new InsnList();
                interactHook.add(new VarInsnNode(ALOAD, 1));
                interactHook.add(new VarInsnNode(ALOAD, 2));
                interactHook.add(hook("isSpawnEgg", "(" + PLAYER + HAND + ")Z"));
                interactHook.add(new JumpInsnNode(IFNE, legacy));
                interactHook.add(new VarInsnNode(ALOAD, 0));
                interactHook.add(new VarInsnNode(ALOAD, 1));
                interactHook.add(new VarInsnNode(ALOAD, 2));
                interactHook.add(hook("interact", "(" + HORSE + PLAYER + HAND + ")Z"));
                interactHook.add(new InsnNode(IRETURN));
                interactHook.add(legacy);
                interactHook.add(new FrameNode(F_SAME, 0, null, 0, null));
                method.instructions.insert(interactHook);
            }
        }
        forward(node, ACC_PUBLIC, srg ? "func_70601_bi" : "getCanSpawnHere", "()Z", "canSpawn");
        forward(node, ACC_PUBLIC, "isCreatureType", "(Lnet/minecraft/entity/EnumCreatureType;Z)Z", "isMonster");
        forward(node, ACC_PROTECTED, srg ? "func_70692_ba" : "canDespawn", "()Z", "canDespawn");
        forward(node, ACC_PUBLIC, srg ? "func_184652_a" : "canBeLeashedTo", "(" + PLAYER + ")Z", "canLeash");
        forward(node, ACC_PUBLIC, srg ? "func_184179_bs" : "getControllingPassenger", "()Lnet/minecraft/entity/Entity;",
                "controllingPassenger");
        forward(node, ACC_PROTECTED, srg ? "func_175447_b" : "createNavigator",
                "(Lnet/minecraft/world/World;)Lnet/minecraft/pathfinding/PathNavigate;", "createNavigator");
        String travelName = srg ? "func_191986_a" : "travel";
        MethodNode travel = method(node, ACC_PUBLIC, travelName, "(FFF)V");
        travel.instructions.add(new VarInsnNode(ALOAD, 0));
        travel.instructions.add(new VarInsnNode(ALOAD, 0));
        travel.instructions.add(new VarInsnNode(FLOAD, 1));
        travel.instructions.add(hook("spearMovementInput", "(" + HORSE + "F)F"));
        travel.instructions.add(new VarInsnNode(FLOAD, 2));
        travel.instructions.add(new VarInsnNode(ALOAD, 0));
        travel.instructions.add(new VarInsnNode(FLOAD, 3));
        travel.instructions.add(hook("spearMovementInput", "(" + HORSE + "F)F"));
        travel.instructions.add(new MethodInsnNode(INVOKESPECIAL, node.superName, travelName, "(FFF)V", false));
        travel.instructions.add(new InsnNode(RETURN));
        forward(node, ACC_PUBLIC, srg ? "func_70042_X" : "getMountedYOffset", "()D", "mountedYOffset");
        constant(node, ACC_PUBLIC, srg ? "func_70878_b" : "canMateWith", "(Lnet/minecraft/entity/passive/EntityAnimal;)Z", ICONST_0);
        constant(node, ACC_PUBLIC, srg ? "func_190684_dE" : "canEatGrass", "()Z", ICONST_0);
        constant(node, ACC_PUBLIC, srg ? "func_70877_b" : "isBreedingItem", "(Lnet/minecraft/item/ItemStack;)Z", ICONST_0);
        constant(node, ACC_PUBLIC, srg ? "func_70641_bl" : "getMaxSpawnedInChunk", "()I", ICONST_1);
        constant(node, ACC_PUBLIC, srg ? "func_190677_dK" : "wearsArmor", "()Z", ICONST_1);
        forward(node, ACC_PUBLIC, srg ? "func_190682_f" : "isArmor", "(Lnet/minecraft/item/ItemStack;)Z", "isArmor");
        afterSuper(node, ACC_PROTECTED, srg ? "func_70088_a" : "entityInit", "()V", "registerArmor");
        afterSuper(node, ACC_PROTECTED, srg ? "func_110232_cE" : "updateHorseSlots", "()V", "updateArmor");
        afterSuper(node, ACC_PUBLIC, srg ? "func_70037_a" : "readEntityFromNBT", NBT, "readArmor");
        afterSuper(node, ACC_PUBLIC, srg ? "func_70014_b" : "writeEntityToNBT", NBT, "writeArmor");
        afterSuper(node, ACC_PUBLIC, srg ? "func_70636_d" : "onLivingUpdate", "()V", "checkSunlight");

        String initAI = srg ? "func_184651_r" : "initEntityAI";
        afterSuper(node, ACC_PROTECTED, initAI, "()V", "addGoals");

        String initSpawn = srg ? "func_180482_a" : "onInitialSpawn";
        String spawnDesc = "(Lnet/minecraft/world/DifficultyInstance;" + SPAWN_DATA + ")" + SPAWN_DATA;
        MethodNode spawn = method(node, ACC_PUBLIC, initSpawn, spawnDesc);
        spawn.instructions.add(new VarInsnNode(ALOAD, 0));
        spawn.instructions.add(new VarInsnNode(ALOAD, 1));
        spawn.instructions.add(new VarInsnNode(ALOAD, 2));
        spawn.instructions.add(new MethodInsnNode(INVOKESPECIAL, node.superName, initSpawn, spawnDesc, false));
        spawn.instructions.add(new VarInsnNode(ALOAD, 0));
        spawn.instructions.add(new InsnNode(ICONST_0));
        spawn.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, node.name, srg ? "func_70873_a" : "setGrowingAge", "(I)V", false));
        spawn.instructions.add(new InsnNode(ARETURN));

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static MethodNode method(ClassNode owner, int access, String name, String desc) {
        MethodNode method = new MethodNode(access, name, desc, null, null);
        owner.methods.add(method);
        return method;
    }

    public static void forward(ClassNode owner, int access, String name, String desc, String target) {
        MethodNode method = method(owner, access, name, desc);
        loadArguments(method, desc);
        method.instructions.add(hook(target, "(" + HORSE + desc.substring(1)));
        method.instructions.add(new InsnNode(Type.getReturnType(desc).getOpcode(IRETURN)));
    }

    public static void afterSuper(ClassNode owner, int access, String name, String desc, String target) {
        MethodNode method = method(owner, access, name, desc);
        loadArguments(method, desc);
        method.instructions.add(new MethodInsnNode(INVOKESPECIAL, owner.superName, name, desc, false));
        loadArguments(method, desc);
        method.instructions.add(hook(target, "(" + HORSE + desc.substring(1)));
        method.instructions.add(new InsnNode(RETURN));
    }

    public static void loadArguments(MethodNode method, String desc) {
        method.instructions.add(new VarInsnNode(ALOAD, 0));
        int slot = 1;
        for (Type argument : Type.getArgumentTypes(desc)) {
            method.instructions.add(new VarInsnNode(argument.getOpcode(ILOAD), slot));
            slot += argument.getSize();
        }
    }

    public static MethodInsnNode hook(String name, String desc) {
        return new MethodInsnNode(INVOKESTATIC, HOOK, name, desc, false);
    }

    public static void constant(ClassNode owner, int access, String name, String desc, int opcode) {
        MethodNode method = method(owner, access, name, desc);
        method.instructions.add(new InsnNode(opcode));
        method.instructions.add(new InsnNode(IRETURN));
    }
}
