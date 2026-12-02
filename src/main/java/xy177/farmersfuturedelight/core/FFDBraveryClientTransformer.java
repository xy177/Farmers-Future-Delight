package xy177.farmersfuturedelight.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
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
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDBraveryClientTransformer {
    private static final String MC = "net/minecraft/client/Minecraft";
    private static final String MENU = "net/minecraft/client/gui/GuiMainMenu";
    private static final String WORLDS = "net/minecraft/client/gui/GuiListWorldSelectionEntry";
    private static final String CONTAINER = "net/minecraft/client/gui/inventory/GuiContainer";
    private static final String CREATIVE = "net/minecraft/client/gui/inventory/GuiContainerCreative";
    private static final String BOOK = "net/minecraft/client/gui/recipebook/GuiRecipeBook";
    private static final String BIPED = "net/minecraft/client/model/ModelBiped";
    private static final String BUILTIN_ITEM = "net/minecraft/client/renderer/tileentity/TileEntityItemStackRenderer";
    private static final String SHIELD = "net/minecraft/client/model/ModelShield";
    private static final String RENDER_ITEM = "net/minecraft/client/renderer/RenderItem";
    private static final String BAKED_MODEL = "Lnet/minecraft/client/renderer/block/model/IBakedModel;";
    private static final String STACK = "Lnet/minecraft/item/ItemStack;";
    private static final String RECIPE = "Lnet/minecraft/item/crafting/IRecipe;";
    private static final String TEXT = "Lnet/minecraft/client/gui/GuiTextField;";
    private static final String SLOT = "Lnet/minecraft/inventory/Slot;";
    private static final String CLICK = "Lnet/minecraft/inventory/ClickType;";
    private static final String HOOKS = "xy177/farmersfuturedelight/client/FFDBraveryClient";
    private static final Set<String> CLASSES = new HashSet<>(Arrays.asList(
            MC, MENU, WORLDS, CONTAINER, CREATIVE, BOOK, BIPED, BUILTIN_ITEM, RENDER_ITEM));

    private FFDBraveryClientTransformer() {
    }

    static boolean handles(String name) {
        return name != null && CLASSES.contains(name.replace('.', '/'));
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        switch (node.name) {
            case MC:
                MethodNode limit = method(node, "getLimitFramerate", "func_90020_K", "()I");
                for (AbstractInsnNode insn : limit.instructions.toArray()) {
                    if (insn.getOpcode() == Opcodes.IRETURN) {
                        limit.instructions.insertBefore(insn, call("limitFramerate", "(I)I"));
                    }
                }
                break;
            case MENU:
                patchSplash(method(node, "drawScreen", "func_73863_a", "(IIF)V"));
                break;
            case WORLDS:
                patchRecovery(node);
                break;
            case CONTAINER:
                MethodNode screen = method(node, "drawScreen", "func_73863_a", "(IIF)V");
                for (AbstractInsnNode insn : screen.instructions.toArray()) {
                    if (insn instanceof LdcInsnNode && Integer.valueOf(0x80FFFFFF).equals(((LdcInsnNode) insn).cst)) {
                        ((LdcInsnNode) insn).cst = 0x48DFE6DB;
                    }
                }
                break;
            case CREATIVE:
                MethodNode click = method(node, "handleMouseClick", "func_184098_a", "(" + SLOT + "II" + CLICK + ")V");
                InsnList throttle = new InsnList();
                throttle.add(new VarInsnNode(Opcodes.ALOAD, 1));
                throttle.add(new VarInsnNode(Opcodes.ILOAD, 2));
                throttle.add(new VarInsnNode(Opcodes.ILOAD, 3));
                throttle.add(new VarInsnNode(Opcodes.ALOAD, 4));
                throttle.add(call("throttleCreativeDrop", "(" + SLOT + "II" + CLICK + ")Z"));
                guard(click, throttle, false);
                break;
            case BOOK:
                patchRecipeBook(node);
                break;
            case RENDER_ITEM:
                MethodNode guiItem = method(node, "renderItemModelIntoGUI", "func_191962_a", "(" + STACK + "II" + BAKED_MODEL + ")V");
                for (AbstractInsnNode insn : guiItem.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode renderCall = (MethodInsnNode) insn;
                    if (RENDER_ITEM.equals(renderCall.owner) && ("renderItem".equals(renderCall.name)
                            || "func_180454_a".equals(renderCall.name)) && ("(" + STACK + BAKED_MODEL + ")V").equals(renderCall.desc)) {
                        guiItem.instructions.set(renderCall, new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/client/BundleClientEvents", "renderBundleGuiModel",
                                "(L" + RENDER_ITEM + ";" + STACK + BAKED_MODEL + ")V", false));
                    }
                }
                break;
            case BIPED:
                MethodNode pose = method(node, "setRotationAngles", "func_78087_a", "(FFFFFFLnet/minecraft/entity/Entity;)V");
                for (AbstractInsnNode insn : pose.instructions.toArray()) {
                    if (insn.getOpcode() != Opcodes.RETURN) continue;
                    InsnList shield = new InsnList();
                    shield.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    shield.add(new VarInsnNode(Opcodes.ALOAD, 7));
                    shield.add(call("poseShield", "(L" + BIPED + ";Lnet/minecraft/entity/Entity;)V"));
                    pose.instructions.insertBefore(insn, shield);
                }
                break;
            case BUILTIN_ITEM:
                MethodNode render = method(node, "renderByItem", "func_192838_a", "(" + STACK + "F)V");
                for (AbstractInsnNode insn : render.instructions.toArray()) {
                    if (insn instanceof MethodInsnNode && SHIELD.equals(((MethodInsnNode) insn).owner)
                            && "()V".equals(((MethodInsnNode) insn).desc)) {
                        render.instructions.insertBefore(insn, new VarInsnNode(Opcodes.ALOAD, 1));
                        render.instructions.set(insn, call("renderShield", "(L" + SHIELD + ";" + STACK + ")V"));
                        break;
                    }
                }
                break;
            default:
                return bytes;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void patchSplash(MethodNode draw) {
        FieldInsnNode lastRead = null;
        for (AbstractInsnNode insn : draw.instructions.toArray()) {
            if (insn instanceof FieldInsnNode && insn.getOpcode() == Opcodes.GETFIELD) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if ("splashText".equals(field.name) || "field_73975_c".equals(field.name)) lastRead = field;
            }
        }
        if (lastRead != null) draw.instructions.insert(lastRead, call("splash", "(Ljava/lang/String;)Ljava/lang/String;"));
    }

    private static void patchRecovery(ClassNode node) {
        MethodNode join = method(node, "joinWorld", "func_186774_a", "()V");
        String summary = "Lnet/minecraft/world/storage/WorldSummary;";
        String screen = "Lnet/minecraft/client/gui/GuiWorldSelection;";
        InsnList recovery = new InsnList();
        recovery.add(new VarInsnNode(Opcodes.ALOAD, 0));
        recovery.add(new VarInsnNode(Opcodes.ALOAD, 0));
        recovery.add(field(node, "worldSummary", "field_186786_g", summary));
        recovery.add(new VarInsnNode(Opcodes.ALOAD, 0));
        recovery.add(field(node, "worldSelScreen", "field_186785_f", screen));
        recovery.add(call("openRecovery", "(L" + WORLDS + ";" + summary + screen + ")Z"));
        guard(join, recovery, false);
    }

    private static void patchRecipeBook(ClassNode node) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!("()" + RECIPE).equals(call.desc)
                        || !"net/minecraft/client/gui/recipebook/RecipeBookPage".equals(call.owner)) continue;
                InsnList remember = new InsnList();
                remember.add(new InsnNode(Opcodes.DUP));
                remember.add(new VarInsnNode(Opcodes.ALOAD, 0));
                remember.add(new InsnNode(Opcodes.SWAP));
                remember.add(call("rememberRecipe", "(L" + BOOK + ";" + RECIPE + ")V"));
                method.instructions.insert(insn, remember);
            }
        }
        MethodNode key = null;
        for (MethodNode method : node.methods) {
            if ("(CI)Z".equals(method.desc)) { key = method; break; }
        }
        if (key == null) throw new IllegalStateException("Missing recipe book keyboard handler");
        InsnList repeat = new InsnList();
        repeat.add(new VarInsnNode(Opcodes.ALOAD, 0));
        repeat.add(new VarInsnNode(Opcodes.ALOAD, 0));
        repeat.add(field(node, "searchBar", "field_193962_q", TEXT));
        repeat.add(new VarInsnNode(Opcodes.ILOAD, 2));
        repeat.add(call("repeatRecipe", "(L" + BOOK + ";" + TEXT + "I)Z"));
        guard(key, repeat, true);
    }

    private static void guard(MethodNode method, InsnList check, boolean returnBoolean) {
        LabelNode proceed = new LabelNode();
        check.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
        if (returnBoolean) check.add(new InsnNode(Opcodes.ICONST_1));
        check.add(new InsnNode(returnBoolean ? Opcodes.IRETURN : Opcodes.RETURN));
        check.add(proceed);
        check.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(check);
    }

    private static FieldInsnNode field(ClassNode node, String name, String srg, String descriptor) {
        return node.fields.stream().filter(field -> descriptor.equals(field.desc)
                && (name.equals(field.name) || srg.equals(field.name)))
                .findFirst().map(field -> new FieldInsnNode(Opcodes.GETFIELD, node.name, field.name, field.desc))
                .orElseThrow(() -> new IllegalStateException("Missing field " + node.name + "." + name));
    }

    private static MethodNode method(ClassNode node, String name, String srg, String descriptor) {
        for (MethodNode method : node.methods) {
            if (method.desc.equals(descriptor) && (name.equals(method.name) || srg.equals(method.name))) return method;
        }
        throw new IllegalStateException("Missing method " + node.name + "." + name + descriptor);
    }

    private static MethodInsnNode call(String name, String descriptor) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, name, descriptor, false);
    }
}
