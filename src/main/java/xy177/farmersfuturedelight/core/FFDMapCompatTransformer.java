package xy177.farmersfuturedelight.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDMapCompatTransformer {
    private static final Logger LOGGER = LogManager.getLogger("FFD Map Compatibility");
    private static final String HOOKS = "xy177/farmersfuturedelight/client/FFDMapCompatHooks";
    private static final String POS = "Lnet/minecraft/util/math/BlockPos;";
    private static final String XAERO_LEGACY = "xaero.common.minimap.render.MinimapRenderer";
    private static final String XAERO_COMPILER = "minimap.info.render.compile.InfoDisplayCompiler";
    private static final String JOURNEY_LAYOUT = "journeymap.client.ui.minimap.DisplayVars";
    private static final String JOURNEY_MINIMAP = "journeymap.client.ui.minimap.MiniMap";
    private static final String JOURNEY_COLOR = "journeymap.client.mod.vanilla.VanillaBlockColorProxy";
    private static final String JOURNEY_PLAYER_INFO = "journeymap.client.ui.fullscreen.layer.BlockInfoLayer$PlayerInfoStep";
    private static final String JOURNEY_LABEL = "journeymap/client/ui/theme/ThemeLabelSource";
    private static final String JOURNEY_SLOT = JOURNEY_LABEL + "$InfoSlot";
    private static final String JOURNEY_VERTICAL = "ffd$verticalBiome";

    private FFDMapCompatTransformer() {
    }

    static boolean handles(String name) {
        return XAERO_LEGACY.equals(name) || isXaeroCompiler(name) || JOURNEY_LAYOUT.equals(name)
                || JOURNEY_MINIMAP.equals(name) || JOURNEY_COLOR.equals(name) || JOURNEY_PLAYER_INFO.equals(name);
    }

    public static boolean isXaeroCompiler(String name) {
        return ("xaero.hud." + XAERO_COMPILER).equals(name)
                || ("xaero.common." + XAERO_COMPILER).equals(name);
    }

    static byte[] transform(String name, byte[] bytes) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            boolean patched;
            if (isXaeroCompiler(name)) {
                patched = patchXaeroCompiler(node);
            } else if (XAERO_LEGACY.equals(name)) {
                patched = patchLegacyXaero(node);
            } else if (JOURNEY_LAYOUT.equals(name)) {
                patched = patchJourneyLayout(node);
            } else if (JOURNEY_MINIMAP.equals(name)) {
                patched = patchJourneyMinimap(node);
            } else if (JOURNEY_PLAYER_INFO.equals(name)) {
                patched = patchJourneyPlayerInfo(node);
            } else {
                patched = patchJourneyColor(node);
            }
            if (patched) {
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                LOGGER.info("Patched {}", name);
                return writer.toByteArray();
            }
            if (!XAERO_LEGACY.equals(name)) {
                LOGGER.warn("No matching map compatibility entry in {}", name);
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("Skipping optional map compatibility for {}", name, exception);
        }
        return bytes;
    }

    public static boolean patchXaeroCompiler(ClassNode node) {
        String root = node.name.substring(0, node.name.indexOf("/info/"));
        String display = "L" + root + "/info/InfoDisplay;";
        String session = "L" + root + "/module/MinimapSession;";
        MethodNode compile = method(node, "compile",
                "(" + display + session + "I" + POS + ")Ljava/util/List;");
        if (compile == null) return false;
        for (AbstractInsnNode insn : compile.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.ARETURN) continue;
            InsnList append = new InsnList();
            append.add(new VarInsnNode(Opcodes.ALOAD, 1));
            append.add(new FieldInsnNode(Opcodes.GETSTATIC, root + "/info/BuiltInInfoDisplays", "BIOME", display));
            append.add(new VarInsnNode(Opcodes.ALOAD, 4));
            append.add(hook("appendXaeroBiome",
                    "(Ljava/util/List;Ljava/lang/Object;Ljava/lang/Object;" + POS + ")Ljava/util/List;"));
            compile.instructions.insertBefore(insn, append);
        }
        return true;
    }

    public static boolean patchLegacyXaero(ClassNode node) {
        MethodNode render = method(node, "renderMinimap",
                "(Lxaero/common/minimap/MinimapProcessor;IIIIIIF)V");
        if (render == null) return false;
        VarInsnNode[] drawArguments = legacyXaeroDrawArguments(render);
        if (drawArguments == null) return false;
        for (AbstractInsnNode insn : render.instructions.toArray()) {
            if (!(insn instanceof FieldInsnNode)) continue;
            FieldInsnNode option = (FieldInsnNode) insn;
            if (!option.owner.equals("xaero/common/settings/ModSettings") || !option.name.equals("showBiome")
                    || !option.desc.equals("Z") || !(nextOpcode(option) instanceof JumpInsnNode)) continue;
            JumpInsnNode condition = (JumpInsnNode) nextOpcode(option);
            if (condition.getOpcode() != Opcodes.IFEQ) return false;
            render.instructions.insert(condition, legacyXaeroLine(node, option, drawArguments, false));
            render.instructions.insertBefore(nextOpcode(condition.label), legacyXaeroLine(node, option, drawArguments, true));
            return true;
        }
        return false;
    }

    public static VarInsnNode[] legacyXaeroDrawArguments(MethodNode render) {
        for (AbstractInsnNode insn : render.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (!call.name.equals("drawTextUnderMinimap") || !call.desc.equals("(IIIIF)V")) continue;
            VarInsnNode[] arguments = new VarInsnNode[4];
            AbstractInsnNode load = call;
            for (int i = arguments.length - 1; i >= 0; i--) {
                do {
                    load = load.getPrevious();
                } while (load != null && load.getOpcode() < 0);
                if (!(load instanceof VarInsnNode) || load.getOpcode() != (i == 3 ? Opcodes.FLOAD : Opcodes.ILOAD)) {
                    return null;
                }
                arguments[i] = (VarInsnNode) load;
            }
            return arguments;
        }
        return null;
    }

    public static InsnList legacyXaeroLine(ClassNode node, FieldInsnNode option, VarInsnNode[] arguments, boolean after) {
        InsnList line = new InsnList();
        line.add(new VarInsnNode(Opcodes.ALOAD, 0));
        line.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, "underText", "Ljava/util/ArrayList;"));
        line.add(new VarInsnNode(Opcodes.ALOAD, 0));
        line.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, "modMain", "Lxaero/common/IXaeroMinimap;"));
        line.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "xaero/common/IXaeroMinimap", "getSettings",
                "()Lxaero/common/settings/ModSettings;", true));
        line.add(new FieldInsnNode(Opcodes.GETFIELD, option.owner, option.name, option.desc));
        for (VarInsnNode argument : arguments) {
            line.add(new VarInsnNode(argument.getOpcode(), argument.var));
        }
        line.add(new InsnNode(after ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
        line.add(hook("appendLegacyXaeroBiome", "(Ljava/util/List;ZIIIFZ)V"));
        return line;
    }

    public static boolean patchJourneyLayout(ClassNode node) {
        String labels = "[L" + JOURNEY_LABEL + ";";
        String spec = "Ljourneymap/client/ui/theme/Theme$LabelSpec;";
        String font = "Lnet/minecraft/client/gui/FontRenderer;";
        MethodNode constructor = method(node, "<init>",
                "(Lnet/minecraft/client/Minecraft;Ljourneymap/client/properties/MiniMapProperties;)V");
        if (constructor == null) return patchJourneySlots(node);
        MethodNode area = method(node, "getInfoLabelAreaHeight", "(" + font + spec + labels + ")I");
        MethodNode position = method(node, "positionLabels", "(" + font + "II" + spec + labels + ")V");
        MethodNode draw = method(node, "drawInfoLabels", "(J)V");
        if (area == null || position == null || draw == null) return false;
        if (!wrapJourneyLabel(area, "isShown", "()Z", "ffd$labelShown")
                || !wrapJourneyLabel(position, "isShown", "()Z", "ffd$labelShown")
                || !wrapJourneyLabel(draw, "getLabelText", "(J)Ljava/lang/String;", "ffd$labelText")) return false;

        initializeJourneyLayout(node, constructor);
        expandJourneyLabels(node, area, 3, labels);
        expandJourneyLabels(node, position, 5, labels);
        addJourneyLabelMethod(node, "ffd$labelShown", "isShown", "()Z");
        addJourneyLabelMethod(node, "ffd$labelText", "getLabelText", "(J)Ljava/lang/String;");
        return true;
    }

    public static boolean patchJourneySlots(ClassNode node) {
        String properties = "Ljourneymap/client/properties/MiniMapProperties;";
        String tuple = "journeymap/api/v2/common/tuple/Tuple2";
        MethodNode constructor = method(node, "<init>", "(Lnet/minecraft/client/Minecraft;" + properties
                + "Ljourneymap/client/ui/theme/ThemeMinimapFrame;)V");
        MethodNode labels = method(node, "getInfoSlotLabels", "(" + properties + ")L" + tuple + ";");
        if (constructor == null || labels == null) return false;
        for (AbstractInsnNode insn : labels.instructions.toArray()) {
            if (!(insn instanceof TypeInsnNode) || insn.getOpcode() != Opcodes.NEW
                    || !tuple.equals(((TypeInsnNode) insn).desc)) continue;
            AbstractInsnNode duplicate = nextOpcode(insn);
            AbstractInsnNode top = nextOpcode(duplicate);
            AbstractInsnNode bottom = nextOpcode(top);
            if (duplicate.getOpcode() != Opcodes.DUP || !(top instanceof VarInsnNode)
                    || !(bottom instanceof VarInsnNode) || top.getOpcode() != Opcodes.ALOAD
                    || bottom.getOpcode() != Opcodes.ALOAD) return false;
            initializeJourneyLayout(node, constructor);
            String slot = "L" + JOURNEY_SLOT + ";";
            InsnList append = new InsnList();
            append.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) top).var));
            append.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) bottom).var));
            append.add(new FieldInsnNode(Opcodes.GETSTATIC, JOURNEY_LABEL, "Biome", slot));
            append.add(new TypeInsnNode(Opcodes.NEW, JOURNEY_SLOT));
            append.add(new InsnNode(Opcodes.DUP));
            append.add(new LdcInsnNode("ffd.vertical_biome"));
            append.add(new InsnNode(Opcodes.LCONST_0));
            append.add(new InsnNode(Opcodes.LCONST_1));
            append.add(new FieldInsnNode(Opcodes.GETSTATIC, HOOKS, "VERTICAL_BIOME_TEXT", "Ljava/util/function/Supplier;"));
            append.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, JOURNEY_SLOT, "<init>",
                    "(Ljava/lang/String;JJLjava/util/function/Supplier;)V", false));
            append.add(new VarInsnNode(Opcodes.ALOAD, 0));
            append.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, JOURNEY_VERTICAL, "Z"));
            append.add(hook("appendJourneyBiomeSlots", "(Ljava/util/List;Ljava/util/List;Ljava/lang/Object;Ljava/lang/Object;Z)V"));
            labels.instructions.insertBefore(insn, append);
            return true;
        }
        return false;
    }

    public static void initializeJourneyLayout(ClassNode node, MethodNode constructor) {
        node.fields.add(new FieldNode(Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC, JOURNEY_VERTICAL, "Z", null, null));
        MethodInsnNode superCall = (MethodInsnNode) nextOpcode(nextOpcode(constructor.instructions.getFirst()));
        InsnList init = new InsnList();
        init.add(new VarInsnNode(Opcodes.ALOAD, 0));
        init.add(hook("hasPlayerVerticalBiome", "()Z"));
        init.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, JOURNEY_VERTICAL, "Z"));
        constructor.instructions.insert(superCall, init);
    }

    public static void expandJourneyLabels(ClassNode node, MethodNode method, int index, String labels) {
        InsnList expand = new InsnList();
        expand.add(new VarInsnNode(Opcodes.ALOAD, index));
        expand.add(new VarInsnNode(Opcodes.ALOAD, 0));
        expand.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, JOURNEY_VERTICAL, "Z"));
        expand.add(hook("expandJourneyMapLabels", "([Ljava/lang/Enum;Z)[Ljava/lang/Enum;"));
        expand.add(new TypeInsnNode(Opcodes.CHECKCAST, labels));
        expand.add(new VarInsnNode(Opcodes.ASTORE, index));
        method.instructions.insert(expand);
    }

    public static boolean wrapJourneyLabel(MethodNode method, String name, String desc, String wrapper) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (!call.owner.equals(JOURNEY_LABEL) || !call.name.equals(name) || !call.desc.equals(desc)) continue;
            method.instructions.set(insn, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    JOURNEY_LAYOUT.replace('.', '/'), wrapper, "(L" + JOURNEY_LABEL + ";" + desc.substring(1), false));
            return true;
        }
        return false;
    }

    public static void addJourneyLabelMethod(ClassNode node, String wrapper, String name, String desc) {
        boolean text = name.equals("getLabelText");
        MethodNode method = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                wrapper, "(L" + JOURNEY_LABEL + ";" + desc.substring(1), null, null);
        LabelNode original = new LabelNode();
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new JumpInsnNode(Opcodes.IFNONNULL, original));
        method.instructions.add(text ? hook("playerBiomeName", "()Ljava/lang/String;")
                : new InsnNode(Opcodes.ICONST_1));
        method.instructions.add(new InsnNode(text ? Opcodes.ARETURN : Opcodes.IRETURN));
        method.instructions.add(original);
        method.instructions.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        if (text) method.instructions.add(new VarInsnNode(Opcodes.LLOAD, 1));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, JOURNEY_LABEL, name, desc, false));
        method.instructions.add(new InsnNode(text ? Opcodes.ARETURN : Opcodes.IRETURN));
        node.methods.add(method);
    }

    public static boolean patchJourneyMinimap(ClassNode node) {
        String layout = JOURNEY_LAYOUT.replace('.', '/');
        String minimap = "journeymap/client/ui/minimap/";
        MethodNode update = method(node, "updateDisplayVars",
                "(L" + minimap + "Shape;L" + minimap + "Position;Z)V");
        if (update == null) update = method(node, "updateDisplayVars",
                "(L" + minimap + "Shape;FFL" + minimap + "Position;ZZ)V");
        if (update == null) return false;
        for (AbstractInsnNode insn : update.instructions.toArray()) {
            if (!(insn instanceof JumpInsnNode) || insn.getOpcode() != Opcodes.IFNULL) continue;
            JumpInsnNode rebuild = (JumpInsnNode) insn;
            AbstractInsnNode earlyExit = rebuild.getNext();
            while (earlyExit != rebuild.label && earlyExit != null) {
                if (earlyExit.getOpcode() == Opcodes.RETURN) {
                    InsnList check = new InsnList();
                    check.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    check.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, "dv", "L" + layout + ";"));
                    check.add(new FieldInsnNode(Opcodes.GETFIELD, layout, JOURNEY_VERTICAL, "Z"));
                    check.add(hook("hasPlayerVerticalBiome", "()Z"));
                    check.add(new JumpInsnNode(Opcodes.IF_ICMPNE, rebuild.label));
                    update.instructions.insertBefore(earlyExit, check);
                    return true;
                }
                earlyExit = earlyExit.getNext();
            }
            return false;
        }
        return false;
    }

    public static boolean patchJourneyColor(ClassNode node) {
        String model = "journeymap/client/model/BlockMD";
        MethodNode method = method(node, "setBlockColorToMaterial", "(L" + model + ";)I");
        if (method == null) {
            model = "journeymap/client/model/block/BlockMD";
            method = method(node, "setBlockColorToMaterial", "(L" + model + ";)I");
        }
        if (method == null) return false;
        String color = "Lnet/minecraft/block/material/MapColor;";
        String state = "Lnet/minecraft/block/state/IBlockState;";
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (!call.owner.equals("net/minecraft/block/material/Material")
                    || !call.desc.equals("()" + color)) continue;
            InsnList getState = new InsnList();
            getState.add(new VarInsnNode(Opcodes.ALOAD, 0));
            getState.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, model,
                    "getBlockState", "()" + state, false));
            getState.add(hook("journeyMapColor", "(" + color + state + ")" + color));
            method.instructions.insert(call, getState);
            return true;
        }
        return false;
    }

    public static boolean patchJourneyPlayerInfo(ClassNode node) {
        for (MethodNode draw : node.methods) {
            if (!draw.name.equals("draw")) continue;
            for (AbstractInsnNode insn : draw.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!call.owner.equals("journeymap/client/render/draw/DrawUtil")) continue;
                boolean batched = call.name.equals("drawBatchLabel");
                if (!batched && !call.name.equals("drawLabel")) continue;
                Type[] arguments = Type.getArgumentTypes(call.desc);
                int text = batched ? 1 : 0;
                if (arguments.length != text + 8 || !arguments[text].equals(Type.getType(String.class))
                        || !arguments[text + 3].equals(Type.DOUBLE_TYPE)
                        || !arguments[text + 6].equals(Type.DOUBLE_TYPE)) continue;
                InsnList visibility = new InsnList();
                if (batched) {
                    visibility.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    visibility.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, "hideCoords", "Z"));
                } else {
                    visibility.add(new InsnNode(Opcodes.ICONST_0));
                }
                draw.instructions.insertBefore(call, visibility);
                String desc = call.desc.replace(")V", "Z)V");
                draw.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        node.name, "ffd$drawPlayerBiome", desc, false));
                addJourneyPlayerInfoMethod(node, call, arguments, text, desc);
                return true;
            }
        }
        return false;
    }

    public static void addJourneyPlayerInfoMethod(ClassNode node, MethodInsnNode call,
            Type[] arguments, int text, String desc) {
        MethodNode draw = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                "ffd$drawPlayerBiome", desc, null, null);
        int[] slots = new int[arguments.length];
        int nextSlot = 0;
        for (int i = 0; i < arguments.length; i++) {
            slots[i] = nextSlot;
            nextSlot += arguments[i].getSize();
            draw.instructions.add(new VarInsnNode(arguments[i].getOpcode(Opcodes.ILOAD), slots[i]));
        }
        draw.instructions.add(copyCall(call));

        LabelNode end = new LabelNode();
        draw.instructions.add(new VarInsnNode(Opcodes.ILOAD, nextSlot));
        draw.instructions.add(new JumpInsnNode(Opcodes.IFNE, end));
        draw.instructions.add(hook("playerBiomeName", "()Ljava/lang/String;"));
        draw.instructions.add(new VarInsnNode(Opcodes.ASTORE, nextSlot + 1));
        draw.instructions.add(new VarInsnNode(Opcodes.ALOAD, nextSlot + 1));
        draw.instructions.add(new JumpInsnNode(Opcodes.IFNULL, end));
        for (int i = 0; i < arguments.length; i++) {
            int slot = i == text ? nextSlot + 1 : slots[i];
            draw.instructions.add(new VarInsnNode(arguments[i].getOpcode(Opcodes.ILOAD), slot));
            if (i == text + 3) {
                draw.instructions.add(new VarInsnNode(Opcodes.DLOAD, slots[text + 6]));
                draw.instructions.add(hook("journeyBiomeLineY", "(DD)D"));
            }
        }
        draw.instructions.add(copyCall(call));
        draw.instructions.add(end);
        draw.instructions.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        draw.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(draw);
    }

    public static MethodInsnNode copyCall(MethodInsnNode call) {
        return new MethodInsnNode(call.getOpcode(), call.owner, call.name, call.desc, call.itf);
    }

    public static MethodInsnNode hook(String name, String desc) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, name, desc, false);
    }

    public static MethodNode method(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) return method;
        }
        return null;
    }

    public static AbstractInsnNode nextOpcode(AbstractInsnNode insn) {
        do {
            insn = insn.getNext();
        } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }
}
