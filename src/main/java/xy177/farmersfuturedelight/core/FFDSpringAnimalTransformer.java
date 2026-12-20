package xy177.farmersfuturedelight.core;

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
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDSpringAnimalTransformer {
    private static final String LIVING = "net/minecraft/entity/EntityLiving";
    private static final String ANIMAL = "net/minecraft/entity/passive/EntityAnimal";
    private static final String PIG = "net/minecraft/entity/passive/EntityPig";
    private static final String COW = "net/minecraft/entity/passive/EntityCow";
    private static final String CHICKEN = "net/minecraft/entity/passive/EntityChicken";
    private static final String SHEEP = "net/minecraft/entity/passive/EntitySheep";
    private static final String WOLF = "net/minecraft/entity/passive/EntityWolf";
    private static final String WOLF_RENDERER = "net/minecraft/client/renderer/entity/RenderWolf";
    private static final String WOLF_COLLAR = "net/minecraft/client/renderer/entity/layers/LayerWolfCollar";
    private static final String EGG = "net/minecraft/entity/projectile/EntityEgg";
    private static final String EAT_GRASS = "net/minecraft/entity/ai/EntityAIEatGrass";
    private static final String SADDLE = "net/minecraft/item/ItemSaddle";
    private static final String HOOKS = "xy177/farmersfuturedelight/common/entity/FFDSpringAnimals";
    private static final String WOLF_VARIANTS = "xy177/farmersfuturedelight/common/entity/FFDWolfVariants";
    private static final String WOLF_RULES = "xy177/farmersfuturedelight/common/entity/FFDWolfRules";
    private static final String WOLF_ARMOR = "xy177/farmersfuturedelight/common/entity/FFDWolfArmor";
    private static final String WOLF_MODEL = "net/minecraft/client/model/ModelWolf";
    private static final String ADULT_WOLF_MODEL = "xy177/farmersfuturedelight/client/model/ModelModernAdultWolf";
    private static final String AGEABLE = "Lnet/minecraft/entity/EntityAgeable;";
    private static final String ITEM = "Lnet/minecraft/item/Item;";
    private static final String STACK = "Lnet/minecraft/item/ItemStack;";
    private static final String SOUND = "Lnet/minecraft/util/SoundEvent;";
    private static final String LIVING_DATA = "Lnet/minecraft/entity/IEntityLivingData;";
    private static final String RESOURCE = "Lnet/minecraft/util/ResourceLocation;";

    private FFDSpringAnimalTransformer() {
    }

    static boolean handles(String name) {
        if (name == null) return false;
        switch (name.replace('.', '/')) {
            case LIVING:
            case ANIMAL:
            case PIG:
            case COW:
            case CHICKEN:
            case SHEEP:
            case WOLF:
            case WOLF_RENDERER:
            case WOLF_COLLAR:
            case EGG:
            case EAT_GRASS:
            case SADDLE:
                return true;
            default:
                return false;
        }
    }

    static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (LIVING.equals(node.name) && named(method, "onInitialSpawn", "func_180482_a")
                    && "(Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/entity/IEntityLivingData;)"
                        .concat("Lnet/minecraft/entity/IEntityLivingData;").equals(method.desc)) {
                InsnList entry = new InsnList();
                entry.add(new VarInsnNode(Opcodes.ALOAD, 0));
                entry.add(new VarInsnNode(Opcodes.ALOAD, 2));
                entry.add(hook("initialize", "(L" + LIVING + ";" + LIVING_DATA + ")" + LIVING_DATA));
                entry.add(new VarInsnNode(Opcodes.ASTORE, 2));
                method.instructions.insert(entry);
                changed = true;
            }
            if (named(method, "createChild", "func_90011_a") && ("(" + AGEABLE + ")L" + node.name + ";").equals(method.desc)
                    && (PIG.equals(node.name) || COW.equals(node.name) || CHICKEN.equals(node.name) || WOLF.equals(node.name))) {
                changed |= patchInheritance(method);
            }
            if (CHICKEN.equals(node.name) && named(method, "onLivingUpdate", "func_70636_d") && "()V".equals(method.desc)) {
                changed |= patchChickenEgg(method);
            }
            if ((PIG.equals(node.name) || COW.equals(node.name) || CHICKEN.equals(node.name))
                    && (method.desc.endsWith(")" + SOUND) || named(method, "playStepSound", "func_180429_a"))) {
                changed |= patchVoice(method, "farmVoice", AGEABLE);
            }
            if (ANIMAL.equals(node.name) && named(method, "consumeItemFromStack", "func_175505_a")) {
                InsnList feedingSound = new InsnList();
                feedingSound.add(new VarInsnNode(Opcodes.ALOAD, 0));
                feedingSound.add(hook("playFeedingSound", "(" + AGEABLE + ")V"));
                method.instructions.insert(feedingSound);
                changed = true;
            }
            if (ANIMAL.equals(node.name) && named(method, "getCanSpawnHere", "func_70601_bi") && "()Z".equals(method.desc)) {
                changed |= patchWolfSpawnSurface(method);
            }
            if (SHEEP.equals(node.name) && named(method, "onInitialSpawn", "func_180482_a")) {
                changed |= patchSheepColor(method);
            }
            if (WOLF.equals(node.name)) {
                if (method.desc.endsWith(")" + SOUND) || named(method, "playStepSound", "func_180429_a")) {
                    changed |= patchWolfSounds(method);
                }
                changed |= patchWolfHealth(method);
                changed |= patchWolfArmor(method);
            }
            if (WOLF_RENDERER.equals(node.name) && "<init>".equals(method.name)) changed |= patchWolfModel(method);
            if (WOLF_RENDERER.equals(node.name) && ("(L" + WOLF + ";)" + RESOURCE).equals(method.desc)
                    && named(method, "getEntityTexture", "func_110775_a")) {
                changed |= patchWolfTexture(method);
            }
            if (WOLF_COLLAR.equals(node.name) && ("(L" + WOLF + ";FFFFFFF)V").equals(method.desc)
                    && named(method, "doRenderLayer", "func_177141_a")) {
                changed |= patchWolfCollar(method);
            }
            if (EGG.equals(node.name)) {
                changed |= patchEgg(method);
            }
            if (EAT_GRASS.equals(node.name)) {
                changed |= patchGrazing(node, method);
            }
            if (SADDLE.equals(node.name) && named(method, "itemInteractionForEntity", "func_111207_a")) {
                changed |= patchPigSaddleEquip(method);
            }
            if (PIG.equals(node.name) && named(method, "onDeath", "func_70645_a")) {
                changed |= patchPigSaddleDrop(method);
            }
        }
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static boolean patchGrazing(ClassNode owner, MethodNode method) {
        if (!named(method, "shouldExecute", "func_75250_a") && !named(method, "updateTask", "func_75246_d")) {
            return false;
        }
        String entityField = owner.fields.stream().filter(field -> ("L" + LIVING + ";").equals(field.desc))
                .findFirst().get().name;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"com/google/common/base/Predicate".equals(call.owner) || !"apply".equals(call.name)
                    || !"(Ljava/lang/Object;)Z".equals(call.desc)) continue;
            int candidate = method.maxLocals++;
            InsnList before = new InsnList();
            before.add(new VarInsnNode(Opcodes.ASTORE, candidate));
            before.add(new VarInsnNode(Opcodes.ALOAD, candidate));
            before.add(new VarInsnNode(Opcodes.ALOAD, 0));
            before.add(new FieldInsnNode(Opcodes.GETFIELD, EAT_GRASS, entityField, "L" + LIVING + ";"));
            String predicate = "Lcom/google/common/base/Predicate;";
            before.add(hook("grazingPredicate",
                    "(" + predicate + "Lnet/minecraft/block/state/IBlockState;L" + LIVING + ";)" + predicate));
            before.add(new VarInsnNode(Opcodes.ALOAD, candidate));
            method.instructions.insertBefore(call, before);
            return true;
        }
        return false;
    }

    public static boolean patchPigSaddleEquip(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!PIG.equals(call.owner) || !named(call, "setSaddled", "func_70900_e")) continue;
            InsnList before = new InsnList();
            before.add(new org.objectweb.asm.tree.InsnNode(Opcodes.DUP2));
            method.instructions.insertBefore(call, before);
            InsnList after = new InsnList();
            after.add(new VarInsnNode(Opcodes.ALOAD, 1));
            after.add(hook("storePigSaddle", "(L" + PIG + ";Z" + STACK + ")V"));
            method.instructions.insert(call, after);
            return true;
        }
        return false;
    }

    public static boolean patchPigSaddleDrop(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!named(call, "dropItem", "func_145779_a")) continue;
            method.instructions.set(call, hook("dropPigSaddle",
                    "(L" + PIG + ";" + ITEM + "I)Lnet/minecraft/entity/item/EntityItem;"));
            return true;
        }
        return false;
    }

    public static boolean patchInheritance(MethodNode method) {
        boolean changed = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            InsnList inherit = new InsnList();
            inherit.add(new org.objectweb.asm.tree.InsnNode(Opcodes.DUP));
            inherit.add(new VarInsnNode(Opcodes.ALOAD, 0));
            inherit.add(new VarInsnNode(Opcodes.ALOAD, 1));
            inherit.add(hook("inherit", "(" + AGEABLE + AGEABLE + AGEABLE + ")V"));
            method.instructions.insertBefore(instruction, inherit);
            changed = true;
        }
        return changed;
    }

    public static boolean patchChickenEgg(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() != Opcodes.GETSTATIC || !"net/minecraft/init/Items".equals(field.owner)
                    || !("EGG".equals(field.name) || "field_151110_aK".equals(field.name))
                    || !ITEM.equals(field.desc)) continue;
            method.instructions.insertBefore(field, new VarInsnNode(Opcodes.ALOAD, 0));
            method.instructions.insert(field, hook("chickenEgg", "(L" + CHICKEN + ";" + ITEM + ")" + ITEM));
            return true;
        }
        return false;
    }

    public static boolean patchSheepColor(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!SHEEP.equals(call.owner) || !named(call, "getRandomSheepColor", "func_175510_a")) continue;
            method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
            method.instructions.set(call, hook("sheepColor",
                    "(Ljava/util/Random;L" + SHEEP + ";)Lnet/minecraft/item/EnumDyeColor;"));
            return true;
        }
        return false;
    }

    public static boolean patchWolfSounds(MethodNode method) {
        return patchVoice(method, "wolfVoice", "L" + WOLF + ";");
    }

    private static boolean patchVoice(MethodNode method, String hookName, String entityType) {
        boolean changed = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() != Opcodes.GETSTATIC || !"net/minecraft/init/SoundEvents".equals(field.owner)
                    || !SOUND.equals(field.desc)) continue;
            InsnList voice = new InsnList();
            voice.add(new VarInsnNode(Opcodes.ALOAD, 0));
            voice.add(hook(hookName, "(" + SOUND + entityType + ")" + SOUND));
            method.instructions.insert(field, voice);
            changed = true;
        }
        return changed;
    }

    public static boolean patchWolfTexture(MethodNode method) {
        LabelNode vanilla = new LabelNode();
        InsnList texture = new InsnList();
        texture.add(new VarInsnNode(Opcodes.ALOAD, 1));
        texture.add(new MethodInsnNode(Opcodes.INVOKESTATIC, WOLF_VARIANTS, "adultTexture",
                "(L" + WOLF + ";)" + RESOURCE, false));
        texture.add(new InsnNode(Opcodes.DUP));
        texture.add(new JumpInsnNode(Opcodes.IFNULL, vanilla));
        texture.add(new InsnNode(Opcodes.ARETURN));
        texture.add(vanilla);
        texture.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1,
                new Object[] { "net/minecraft/util/ResourceLocation" }));
        texture.add(new InsnNode(Opcodes.POP));
        method.instructions.insert(texture);
        return true;
    }

    public static boolean patchWolfModel(MethodNode method) {
        boolean changed = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW
                    && WOLF_MODEL.equals(((TypeInsnNode) instruction).desc)) {
                ((TypeInsnNode) instruction).desc = ADULT_WOLF_MODEL;
                changed = true;
            } else if (instruction instanceof MethodInsnNode && instruction.getOpcode() == Opcodes.INVOKESPECIAL) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (WOLF_MODEL.equals(call.owner) && "<init>".equals(call.name) && "()V".equals(call.desc)) {
                    call.owner = ADULT_WOLF_MODEL;
                    changed = true;
                }
            }
        }
        return changed;
    }

    public static boolean patchWolfArmor(MethodNode method) {
        String wolf = "L" + WOLF + ";";
        String tag = "Lnet/minecraft/nbt/NBTTagCompound;";
        String damage = "Lnet/minecraft/util/DamageSource;";
        boolean clinit = "<clinit>".equals(method.name);
        boolean init = named(method, "entityInit", "func_70088_a") && "()V".equals(method.desc);
        boolean write = named(method, "writeEntityToNBT", "func_70014_b") && ("(" + tag + ")V").equals(method.desc);
        boolean read = named(method, "readEntityFromNBT", "func_70037_a") && ("(" + tag + ")V").equals(method.desc);
        boolean hurt = named(method, "getHurtSound", "func_184601_bQ") && ("(" + damage + ")" + SOUND).equals(method.desc);
        if (!clinit && !init && !write && !read && !hurt) return false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != (hurt ? Opcodes.ARETURN : Opcodes.RETURN)) continue;
            InsnList armor = new InsnList();
            if (!clinit) armor.add(new VarInsnNode(Opcodes.ALOAD, 0));
            if (write || read || hurt) armor.add(new VarInsnNode(Opcodes.ALOAD, 1));
            String name = clinit ? "defineKey" : init ? "initialize" : write ? "write" : read ? "read" : "hurtSound";
            String desc = clinit ? "()V" : init ? "(" + wolf + ")V" : hurt ? "(" + SOUND + wolf + damage + ")" + SOUND
                    : "(" + wolf + tag + ")V";
            armor.add(new MethodInsnNode(Opcodes.INVOKESTATIC, WOLF_ARMOR, name, desc, false));
            method.instructions.insertBefore(instruction, armor);
        }
        return true;
    }

    public static boolean patchWolfCollar(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() != Opcodes.GETSTATIC || !WOLF_COLLAR.equals(field.owner)
                    || !RESOURCE.equals(field.desc)) continue;
            InsnList texture = new InsnList();
            texture.add(new VarInsnNode(Opcodes.ALOAD, 1));
            texture.add(new MethodInsnNode(Opcodes.INVOKESTATIC, WOLF_VARIANTS, "collarTexture",
                    "(" + RESOURCE + "L" + WOLF + ";)" + RESOURCE, false));
            method.instructions.insert(field, texture);
            return true;
        }
        return false;
    }

    public static boolean patchWolfHealth(MethodNode method) {
        if (named(method, "applyEntityAttributes", "func_110147_ax") || named(method, "setTamed", "func_70903_f")) {
            return replaceWolfConstant(method, 20.0D, "tameMaxHealth", "D");
        }
        if (named(method, "getTailRotation", "func_70920_v")) {
            return replaceWolfConstant(method, 0.02F, "tailHealthScale", "F");
        }
        if (named(method, "processInteract", "func_184645_a")) {
            boolean changed = replaceWolfConstant(method, 20.0F, "feedingMaxHealth", "F");
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!named(call, "heal", "func_70691_i") || !"(F)V".equals(call.desc)) continue;
                InsnList amount = new InsnList();
                amount.add(new VarInsnNode(Opcodes.ALOAD, 0));
                amount.add(wolfRule("feedingAmount", "F", "F"));
                method.instructions.insertBefore(call, amount);
                changed = true;
            }
            return changed;
        }
        if (named(method, "attackEntityFrom", "func_70097_a")) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.FADD || instruction.getPrevious().getOpcode() != Opcodes.FCONST_1
                        || instruction.getNext().getOpcode() != Opcodes.FCONST_2
                        || instruction.getNext().getNext().getOpcode() != Opcodes.FDIV) continue;
                AbstractInsnNode division = instruction.getNext().getNext();
                method.instructions.remove(instruction.getPrevious());
                method.instructions.remove(instruction.getNext());
                method.instructions.remove(instruction);
                method.instructions.insertBefore(division, new VarInsnNode(Opcodes.ALOAD, 0));
                method.instructions.set(division, wolfRule("mobDamage", "F", "F"));
                return true;
            }
        }
        return false;
    }

    public static boolean replaceWolfConstant(MethodNode method, Number value, String rule, String result) {
        boolean changed = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof LdcInsnNode) || !value.equals(((LdcInsnNode) instruction).cst)) continue;
            method.instructions.insertBefore(instruction, new VarInsnNode(Opcodes.ALOAD, 0));
            method.instructions.set(instruction, wolfRule(rule, "", result));
            changed = true;
        }
        return changed;
    }

    public static MethodInsnNode wolfRule(String rule, String argument, String result) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, WOLF_RULES, rule, "(" + argument + "L" + WOLF + ";)" + result, false);
    }

    public static boolean patchWolfSpawnSurface(MethodNode method) {
        boolean changed = false;
        String position = "Lnet/minecraft/util/math/BlockPos;";
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IF_ACMPNE) {
                JumpInsnNode jump = (JumpInsnNode) instruction;
                InsnList check = new InsnList();
                check.add(new VarInsnNode(Opcodes.ALOAD, 0));
                check.add(new VarInsnNode(Opcodes.ALOAD, 4));
                check.add(new MethodInsnNode(Opcodes.INVOKESTATIC, WOLF_RULES, "spawnSurface",
                        "(Lnet/minecraft/block/Block;Lnet/minecraft/block/Block;L" + ANIMAL + ";" + position + ")Z", false));
                method.instructions.insertBefore(jump, check);
                method.instructions.set(jump, new JumpInsnNode(Opcodes.IFEQ, jump.label));
                changed = true;
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!"net/minecraft/world/World".equals(call.owner)
                        || !named(call, "getLight", "func_175699_k") || !("(" + position + ")I").equals(call.desc)) continue;
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, WOLF_RULES, "spawnLight",
                        "(Lnet/minecraft/world/World;" + position + "L" + ANIMAL + ";)I", false));
                changed = true;
            }
        }
        return changed;
    }

    public static boolean patchEgg(MethodNode method) {
        if (named(method, "handleStatusUpdate", "func_70103_a") && "(B)V".equals(method.desc)) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/item/Item".equals(call.owner) && named(call, "getIdFromItem", "func_150891_b")) {
                    InsnList particle = new InsnList();
                    particle.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    particle.add(hook("eggParticle", "(" + ITEM + "L" + EGG + ";)" + ITEM));
                    method.instructions.insertBefore(call, particle);
                    return true;
                }
            }
        }
        if (named(method, "onImpact", "func_70184_a")) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/world/World".equals(call.owner) && named(call, "spawnEntity", "func_72838_d")) {
                    method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                    method.instructions.set(call, hook("hatch",
                            "(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;L" + EGG + ";)Z"));
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean named(MethodNode method, String mcp, String srg) {
        return mcp.equals(method.name) || srg.equals(method.name);
    }

    public static boolean named(MethodInsnNode method, String mcp, String srg) {
        return mcp.equals(method.name) || srg.equals(method.name);
    }

    public static MethodInsnNode hook(String name, String desc) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, name, desc, false);
    }
}
