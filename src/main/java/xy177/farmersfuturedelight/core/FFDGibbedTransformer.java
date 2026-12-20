package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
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
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDGibbedTransformer {
    private static final String CONFIG = "fonnymunkey.gibbed.config.ConfigHandler";
    private static final String GENERATOR = "fonnymunkey.gibbed.client.gib.GibGenerator";
    private static final String ENTITY = "Lnet/minecraft/entity/EntityLivingBase;";
    private static final String RENDERER = "net/minecraft/client/renderer/entity/RenderLivingBase";
    private static final String MODEL = "Lnet/minecraft/client/model/ModelBase;";
    private static final String HOOKS = "xy177/farmersfuturedelight/client/model/GibbedCompatibility";

    private FFDGibbedTransformer() {
    }

    static boolean handles(String name) {
        return CONFIG.equals(name) || GENERATOR.equals(name);
    }

    static byte[] transform(String name, byte[] bytes) {
        return CONFIG.equals(name) ? patchEligibility(bytes) : patchFragmentCache(bytes);
    }

    private static byte[] patchEligibility(byte[] bytes) {
        ClassNode node = FFDHeightTransformer.read(bytes);
        MethodNode method = FFDHeightTransformer.findMethod(node, "shouldEntityBeGibbed", "shouldEntityBeGibbed",
                "(" + ENTITY + "Z)Z");
        if (hasHook(method, "keepsOriginalDeathRender")) return bytes;
        LabelNode original = new LabelNode();
        InsnList guard = new InsnList();
        guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                "keepsOriginalDeathRender", "(" + ENTITY + ")Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFEQ, original));
        guard.add(new InsnNode(Opcodes.ICONST_0));
        guard.add(new InsnNode(Opcodes.IRETURN));
        guard.add(original);
        guard.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(guard);
        return FFDHeightTransformer.write(node);
    }

    private static byte[] patchFragmentCache(byte[] bytes) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        MethodNode method = FFDHeightTransformer.findMethod(node, "getCachedGibsFromEntity", "getCachedGibsFromEntity",
                "(" + ENTITY + ")Ljava/util/List;");
        if (hasHook(method, "fragmentCacheKey")) return bytes;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.CHECKCAST || !RENDERER.equals(((TypeInsnNode) insn).desc)) continue;
            AbstractInsnNode store = FFDHeightTransformer.nextReal(insn);
            if (store == null || store.getOpcode() != Opcodes.ASTORE) continue;
            int rendererSlot = ((VarInsnNode) store).var;
            int patched = 0;
            for (AbstractInsnNode access = store.getNext(); access != null && access.getOpcode() != Opcodes.ARETURN;
                    access = access.getNext()) {
                if (access.getOpcode() != Opcodes.GETSTATIC) continue;
                FieldInsnNode field = (FieldInsnNode) access;
                if (!node.name.equals(field.owner) || !"cachedGibs".equals(field.name)
                        || !"Ljava/util/Map;".equals(field.desc)) continue;
                AbstractInsnNode key = FFDHeightTransformer.nextReal(access);
                if (key == null || key.getOpcode() != Opcodes.ALOAD || ((VarInsnNode) key).var != rendererSlot) continue;
                InsnList lookup = new InsnList();
                lookup.add(new VarInsnNode(Opcodes.ALOAD, 0));
                lookup.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "fragmentCacheKey", "(L" + RENDERER + ";" + ENTITY + ")Ljava/lang/Object;", false));
                method.instructions.insert(key, lookup);
                patched++;
            }
            FFDHeightTransformer.require(patched == 3, "Expected three Gibbed renderer cache accesses, patched " + patched);
            patchFragmentModel(node, method, rendererSlot);
            patchFragmentGuard(node);
            return FFDHeightTransformer.write(node);
        }
        throw new IllegalStateException("Gibbed renderer cache branch was not found");
    }

    private static void patchFragmentModel(ClassNode node, MethodNode cache, int rendererSlot) {
        String original = "(L" + RENDERER + ";FF)Ljava/util/List;";
        MethodNode generator = FFDHeightTransformer.findMethod(node, "generateGibs", "generateGibs", original);
        AbstractInsnNode load = generator.instructions.getFirst();
        if (load.getOpcode() < 0) load = FFDHeightTransformer.nextReal(load);
        AbstractInsnNode getter = FFDHeightTransformer.nextReal(load);
        FFDHeightTransformer.require(load instanceof VarInsnNode && load.getOpcode() == Opcodes.ALOAD
                && ((VarInsnNode) load).var == 0 && getter instanceof MethodInsnNode
                && RENDERER.equals(((MethodInsnNode) getter).owner)
                && ("()" + MODEL).equals(((MethodInsnNode) getter).desc), "Gibbed main model lookup was not found");
        generator.instructions.set(load, new VarInsnNode(Opcodes.ALOAD, 3));
        generator.instructions.remove(getter);
        generator.desc = "(L" + RENDERER + ";FF" + MODEL + ")Ljava/util/List;";
        generator.signature = null;
        for (AbstractInsnNode instruction : cache.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!node.name.equals(call.owner) || !"generateGibs".equals(call.name) || !original.equals(call.desc)) continue;
            InsnList select = new InsnList();
            select.add(new VarInsnNode(Opcodes.ALOAD, rendererSlot));
            select.add(new VarInsnNode(Opcodes.ALOAD, 0));
            select.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                    "modelForFragments", "(L" + RENDERER + ";" + ENTITY + ")" + MODEL, false));
            cache.instructions.insertBefore(call, select);
            call.desc = generator.desc;
            return;
        }
        throw new IllegalStateException("Gibbed fragment generation call was not found");
    }

    private static void patchFragmentGuard(ClassNode node) {
        MethodNode method = FFDHeightTransformer.findMethod(node, "getGibsFromEntity", "getGibsFromEntity",
                "(" + ENTITY + ")Ljava/util/Map;");
        LabelNode original = new LabelNode();
        InsnList guard = new InsnList();
        guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                "keepsOriginalDeathRender", "(" + ENTITY + ")Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFEQ, original));
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/util/Collections", "emptyMap", "()Ljava/util/Map;", false));
        guard.add(new InsnNode(Opcodes.ARETURN));
        guard.add(original);
        guard.add(new FrameNode(Opcodes.F_NEW, 1, new Object[] {"net/minecraft/entity/EntityLivingBase"}, 0, new Object[0]));
        method.instructions.insert(guard);
    }

    private static boolean hasHook(MethodNode method, String name) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (HOOKS.equals(call.owner) && name.equals(call.name)) return true;
        }
        return false;
    }
}
