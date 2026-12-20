package xy177.farmersfuturedelight.core;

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

final class FFDTreeGenerationTransformer {
    private static final String HOOKS =
            "xy177/farmersfuturedelight/common/worldgen/BeeNestTreeGeneration";
    private static final String TREE_ARGUMENTS =
            "(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;)Z";

    private FFDTreeGenerationTransformer() {
    }

    static boolean handles(String name) {
        return "net.minecraft.world.gen.feature.WorldGenerator".equals(name)
                || "net.minecraft.world.biome.BiomeDecorator".equals(name)
                || "net.minecraft.world.biome.BiomeForest".equals(name)
                || "net.minecraft.block.BlockSapling".equals(name)
                || "net.minecraft.block.BlockCactus".equals(name)
                || "net.minecraft.client.multiplayer.WorldClient".equals(name)
                || "net.minecraft.world.gen.feature.WorldGenCactus".equals(name);
    }

    public static boolean hookDisplayTick(MethodNode method) {
        String args = "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                + "Lnet/minecraft/util/math/BlockPos;Ljava/util/Random;)V";
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/block/Block".equals(call.owner) || !args.equals(call.desc)
                    || !("randomDisplayTick".equals(call.name) || "func_180655_c".equals(call.name))) {
                continue;
            }
            int first = method.maxLocals;
            method.maxLocals += 5;
            InsnList before = new InsnList();
            InsnList after = new InsnList();
            for (int local = first + 4; local >= first; local--) {
                before.add(new VarInsnNode(Opcodes.ASTORE, local));
            }
            for (int local = first; local < first + 5; local++) {
                before.add(new VarInsnNode(Opcodes.ALOAD, local));
                after.add(new VarInsnNode(Opcodes.ALOAD, local));
            }
            after.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/client/SpringEnvironmentEffects", "afterDisplayTick",
                    "(Lnet/minecraft/block/Block;" + args.substring(1), false));
            method.instructions.insertBefore(call, before);
            method.instructions.insert(call, after);
            return true;
        }
        return false;
    }

    public static boolean hookCactus(MethodNode method) {
        if (!("updateTick".equals(method.name) || "func_180650_b".equals(method.name))
                || !method.desc.equals("(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V")) {
            return false;
        }
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/World".equals(call.owner)
                    || !"(Lnet/minecraft/util/math/BlockPos;)Z".equals(call.desc)
                    || !("isAirBlock".equals(call.name) || "func_175623_d".equals(call.name))) {
                continue;
            }
            int above = method.maxLocals++;
            InsnList before = new InsnList();
            before.add(new InsnNode(Opcodes.DUP));
            before.add(new VarInsnNode(Opcodes.ASTORE, above));
            method.instructions.insertBefore(call, before);
            InsnList arguments = new InsnList();
            arguments.add(new VarInsnNode(Opcodes.ALOAD, 1));
            arguments.add(new VarInsnNode(Opcodes.ALOAD, above));
            arguments.add(new VarInsnNode(Opcodes.ALOAD, 2));
            arguments.add(new VarInsnNode(Opcodes.ALOAD, 3));
            arguments.add(new VarInsnNode(Opcodes.ALOAD, 4));
            arguments.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/worldgen/WorldGenSpringPlants", "allowCactusGrowth",
                    "(ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                            + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;"
                            + "Ljava/util/Random;)Z", false));
            method.instructions.insert(call, arguments);
            return true;
        }
        return false;
    }

    public static boolean hookNaturalCactus(MethodNode method) {
        if (!TREE_ARGUMENTS.equals(method.desc)) {
            return false;
        }
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/World".equals(call.owner)
                    || !("setBlockState".equals(call.name) || "func_180501_a".equals(call.name))
                    || !"(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z".equals(call.desc)) {
                continue;
            }
            int flags = method.maxLocals++;
            int state = method.maxLocals++;
            int pos = method.maxLocals++;
            InsnList before = new InsnList();
            before.add(new VarInsnNode(Opcodes.ISTORE, flags));
            before.add(new VarInsnNode(Opcodes.ASTORE, state));
            before.add(new InsnNode(Opcodes.DUP));
            before.add(new VarInsnNode(Opcodes.ASTORE, pos));
            before.add(new VarInsnNode(Opcodes.ALOAD, state));
            before.add(new VarInsnNode(Opcodes.ILOAD, flags));
            method.instructions.insertBefore(call, before);
            InsnList arguments = new InsnList();
            arguments.add(new VarInsnNode(Opcodes.ALOAD, 1));
            arguments.add(new VarInsnNode(Opcodes.ALOAD, pos));
            arguments.add(new VarInsnNode(Opcodes.ILOAD, 6));
            arguments.add(new VarInsnNode(Opcodes.ILOAD, 7));
            arguments.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/worldgen/WorldGenSpringPlants", "afterNaturalCactusPlacement",
                    "(ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;II)Z", false));
            method.instructions.insert(call, arguments);
            return true;
        }
        return false;
    }

    static byte[] transform(String name, byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if ("net.minecraft.client.multiplayer.WorldClient".equals(name)) {
                changed |= hookDisplayTick(method);
                continue;
            }
            if ("net.minecraft.block.BlockCactus".equals(name)) {
                changed |= hookCactus(method);
                continue;
            }
            if ("net.minecraft.world.gen.feature.WorldGenCactus".equals(name)) {
                changed |= hookNaturalCactus(method);
                continue;
            }
            if ("net.minecraft.world.gen.feature.WorldGenerator".equals(name)) {
                if (("setBlockAndNotifyAdequately".equals(method.name)
                        || "func_175903_a".equals(method.name))
                        && method.desc.equals("(Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V")) {
                    for (AbstractInsnNode instruction : method.instructions.toArray()) {
                        if (instruction.getOpcode() != Opcodes.RETURN) continue;
                        InsnList record = new InsnList();
                        record.add(new VarInsnNode(Opcodes.ALOAD, 1));
                        record.add(new VarInsnNode(Opcodes.ALOAD, 2));
                        record.add(new VarInsnNode(Opcodes.ALOAD, 3));
                        record.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                "recordPlacement", method.desc, false));
                        method.instructions.insertBefore(instruction, record);
                        changed = true;
                    }
                }
                continue;
            }
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !TREE_ARGUMENTS.equals(call.desc)
                        || !("generate".equals(call.name) || "func_180709_b".equals(call.name))) continue;
                boolean sapling = "net.minecraft.block.BlockSapling".equals(name);
                if (!("net/minecraft/world/gen/feature/WorldGenAbstractTree".equals(call.owner)
                        || sapling && "net/minecraft/world/gen/feature/WorldGenerator".equals(call.owner))) continue;
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        sapling ? "generateSapling" : "generateNatural",
                        "(Lnet/minecraft/world/gen/feature/WorldGenerator;" + TREE_ARGUMENTS.substring(1), false));
                changed = true;
            }
        }
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
