package xy177.farmersfuturedelight.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class FFDFurnaceExperienceTransformer {
    private static final String FURNACE = "net/minecraft/tileentity/TileEntityFurnace";
    private static final String OUTPUT_SLOT = "net/minecraft/inventory/SlotFurnaceOutput";
    private static final String RECIPES = "net/minecraft/item/crafting/FurnaceRecipes";
    private static final String ITEM_STACK = "net/minecraft/item/ItemStack";
    private static final String INVENTORY = "Lnet/minecraft/inventory/IInventory;";
    private static final String PLAYER = "Lnet/minecraft/entity/player/EntityPlayer;";
    private static final String HOOKS = "xy177/farmersfuturedelight/core/FFDFurnaceExperienceHooks";

    private FFDFurnaceExperienceTransformer() {
    }

    static boolean handles(String name) {
        return "net.minecraft.tileentity.TileEntityFurnace".equals(name)
                || "net.minecraft.inventory.SlotFurnaceOutput".equals(name);
    }

    static byte[] transform(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        for (MethodNode method : node.methods) {
            if (FURNACE.equals(node.name) && matches(method.name, "smeltItem", "func_145949_j") && "()V".equals(method.desc)) {
                if (!patchSmelt(method)) return bytes;
            } else if (OUTPUT_SLOT.equals(node.name) && matches(method.name, "onCrafting", "func_75208_c")
                    && ("(L" + ITEM_STACK + ";)V").equals(method.desc)) {
                if (!patchTake(method)) return bytes;
            } else {
                continue;
            }
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        return bytes;
    }

    public static boolean patchSmelt(MethodNode method) {
        int resultSlot = -1;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (RECIPES.equals(call.owner) && matches(call.name, "getSmeltingResult", "func_151395_a")) {
                AbstractInsnNode store = call.getNext();
                while (store != null && store.getOpcode() < 0) store = store.getNext();
                if (store != null && store.getOpcode() == Opcodes.ASTORE) resultSlot = ((VarInsnNode) store).var;
            }
            if (resultSlot >= 0 && ITEM_STACK.equals(call.owner) && matches(call.name, "shrink", "func_190918_g")
                    && "(I)V".equals(call.desc)) {
                InsnList record = new InsnList();
                record.add(new VarInsnNode(Opcodes.ALOAD, 0));
                record.add(new VarInsnNode(Opcodes.ALOAD, resultSlot));
                record.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "recordSmelt",
                        "(L" + FURNACE + ";L" + ITEM_STACK + ";)V", false));
                method.instructions.insertBefore(call, record);
                return true;
            }
        }
        return false;
    }

    public static boolean patchTake(MethodNode method) {
        FieldInsnNode removedCount = null;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.GETFIELD) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (OUTPUT_SLOT.equals(field.owner) && matches(field.name, "removeCount", "field_75228_b")) {
                    removedCount = field;
                }
            }
            if (!(instruction instanceof MethodInsnNode) || removedCount == null) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (RECIPES.equals(call.owner) && matches(call.name, "getSmeltingExperience", "func_151398_b")) {
                boolean mapped = "func_75208_c".equals(method.name);
                InsnList award = new InsnList();
                award.add(new VarInsnNode(Opcodes.ALOAD, 0));
                award.add(new FieldInsnNode(Opcodes.GETFIELD, "net/minecraft/inventory/Slot",
                        mapped ? "field_75224_c" : "inventory", INVENTORY));
                award.add(new VarInsnNode(Opcodes.ALOAD, 0));
                award.add(new FieldInsnNode(Opcodes.GETFIELD, OUTPUT_SLOT, mapped ? "field_75229_a" : "player", PLAYER));
                award.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "awardExperience",
                        "(I" + INVENTORY + PLAYER + ")I", false));
                method.instructions.insert(removedCount, award);
                return true;
            }
        }
        return false;
    }

    public static boolean matches(String name, String mcp, String srg) {
        return mcp.equals(name) || srg.equals(name);
    }
}
