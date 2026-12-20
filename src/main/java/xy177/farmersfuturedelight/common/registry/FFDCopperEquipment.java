package xy177.farmersfuturedelight.common.registry;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Multimap;
import java.util.Collections;
import java.util.Set;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.passive.HorseArmorType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.OreDictionary;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WorkstationRecipes;
import xy177.farmersfuturedelight.common.FFDCreativeTab;

public final class FFDCopperEquipment {
    private static final String MOD = FarmerFutureDelight.MODID;
    private static final Item.ToolMaterial TOOL_MATERIAL =
            EnumHelper.addToolMaterial("FFD_COPPER", 1, 190, 5.0F, 1.0F, 13);
    public static final ItemArmor.ArmorMaterial ARMOR_MATERIAL =
            EnumHelper.addArmorMaterial("FFD_COPPER", MOD + ":copper", 11,
                    new int[] {1, 3, 4, 2}, 8, FFDSounds.COPPER_ARMOR_EQUIP, 0.0F);
    private static final HorseArmorType HORSE_ARMOR_TYPE =
            EnumHelper.addHorseArmor("FFD_COPPER", null, 4);
    private static final Set<String> HOE_BLOCKS = ImmutableSet.of(
            "nether_wart_block", "warped_wart_block", "hay_block", "dried_kelp_block",
            "target", "shroomlight", "sponge", "wet_sponge", "sculk_sensor",
            "calibrated_sculk_sensor", "moss_block", "moss_carpet", "pale_moss_block",
            "pale_moss_carpet", "sculk", "sculk_catalyst", "sculk_vein", "sculk_shrieker", "straw_bed");

    public static final Item SWORD = named(new ItemSword(TOOL_MATERIAL) {
        @Override
        public boolean getIsRepairable(ItemStack tool, ItemStack material) {
            return isCopperIngot(material);
        }
    }, "sword");
    public static final Item PICKAXE = named(new ItemPickaxe(TOOL_MATERIAL) {
        @Override
        public boolean getIsRepairable(ItemStack tool, ItemStack material) {
            return isCopperIngot(material);
        }
    }, "pickaxe");
    public static final Item AXE = named(new ItemAxe(TOOL_MATERIAL, 8.0F, -3.2F) {
        @Override
        public boolean getIsRepairable(ItemStack tool, ItemStack material) {
            return isCopperIngot(material);
        }
    }, "axe");
    public static final Item SHOVEL = named(new ItemSpade(TOOL_MATERIAL) {
        @Override
        public boolean getIsRepairable(ItemStack tool, ItemStack material) {
            return isCopperIngot(material);
        }
    }, "shovel");
    public static final Item HOE = named(new ItemHoe(TOOL_MATERIAL) {
        {
            setHarvestLevel("hoe", TOOL_MATERIAL.getHarvestLevel());
        }

        @Override
        public boolean getIsRepairable(ItemStack tool, ItemStack material) {
            return isCopperIngot(material);
        }

        @Override
        public float getDestroySpeed(ItemStack stack, IBlockState state) {
            return minesWithHoe(state) ? TOOL_MATERIAL.getEfficiency() : super.getDestroySpeed(stack, state);
        }

        @Override
        public boolean canHarvestBlock(IBlockState state) {
            return minesWithHoe(state) || super.canHarvestBlock(state);
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
            stack.damageItem(2, attacker);
            return true;
        }

        @Override
        public boolean onBlockDestroyed(ItemStack stack, World world, IBlockState state,
                                        BlockPos pos, EntityLivingBase player) {
            if (!world.isRemote && state.getBlockHardness(world, pos) != 0.0F) stack.damageItem(1, player);
            return true;
        }

        @Override
        public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
            Multimap<String, AttributeModifier> attributes = super.getItemAttributeModifiers(slot);
            if (slot == EntityEquipmentSlot.MAINHAND) {
                attributes.removeAll(SharedMonsterAttributes.ATTACK_SPEED.getName());
                attributes.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),
                        new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -2.0D, 0));
            }
            return attributes;
        }
    }, "hoe");
    public static final Item HELMET = armor("helmet", EntityEquipmentSlot.HEAD);
    public static final Item CHESTPLATE = armor("chestplate", EntityEquipmentSlot.CHEST);
    public static final Item LEGGINGS = armor("leggings", EntityEquipmentSlot.LEGS);
    public static final Item BOOTS = armor("boots", EntityEquipmentSlot.FEET);
    public static final Item HORSE_ARMOR = named(new Item() {
        @Override
        public HorseArmorType getHorseArmorType(ItemStack stack) {
            return HORSE_ARMOR_TYPE;
        }

        @Override
        public String getHorseArmorTexture(EntityLiving wearer, ItemStack stack) {
            return null;
        }
    }.setMaxStackSize(1), "horse_armor");
    public static final Item[] ITEMS = {SWORD, PICKAXE, AXE, SHOVEL, HOE, HELMET,
            CHESTPLATE, LEGGINGS, BOOTS, HORSE_ARMOR};

    private FFDCopperEquipment() {}

    public static boolean isCopperIngot(ItemStack stack) {
        if (stack.isEmpty()) return false;
        int copper = OreDictionary.getOreID("ingotCopper");
        for (int ore : OreDictionary.getOreIDs(stack)) {
            if (ore == copper) return true;
        }
        return false;
    }

    public static boolean minesWithHoe(IBlockState state) {
        if (state.getMaterial() == Material.LEAVES || "hoe".equals(state.getBlock().getHarvestTool(state))) {
            return true;
        }
        ResourceLocation id = state.getBlock().getRegistryName();
        return id != null && ("minecraft".equals(id.getResourceDomain()) || MOD.equals(id.getResourceDomain()))
                && HOE_BLOCKS.contains(id.getResourcePath());
    }

    public static Item armor(String name, EntityEquipmentSlot slot) {
        return named(new ItemArmor(ARMOR_MATERIAL, 0, slot) {
            @Override
            public boolean getIsRepairable(ItemStack armor, ItemStack material) {
                return isCopperIngot(material);
            }
        }, name);
    }

    public static Item named(Item item, String name) {
        return item.setRegistryName(MOD, "copper_" + name).setUnlocalizedName(MOD + ".copper_" + name)
                .setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    static void registerSmelting() {
        for (Item item : ITEMS) {
            GameRegistry.addSmelting(item, new ItemStack(FFDCopperDecor.NUGGET), 0.1F);
        }
    }

    static void registerBlasting() {
        ResourceLocation id = new ResourceLocation(MOD, "copper_nugget_from_blasting");
        ItemStack[] equipment = new ItemStack[ITEMS.length];
        for (int index = 0; index < ITEMS.length; index++) {
            equipment[index] = new ItemStack(ITEMS[index], 1, OreDictionary.WILDCARD_VALUE);
        }
        WorkstationRecipes.register(WorkstationRecipes.Type.BLASTING, id,
                Collections.singletonList(Ingredient.fromStacks(equipment)),
                new ItemStack(FFDCopperDecor.NUGGET), 200, 0.1F);
    }

    public static void addLoot(LootTableLoadEvent event) {
        ResourceLocation table = event.getName();
        int weight;
        if ("minecraft".equals(table.getResourceDomain())) {
            switch (table.getResourcePath()) {
                case "chests/simple_dungeon":
                case "chests/desert_pyramid":
                    weight = 15;
                    break;
                case "chests/nether_bridge":
                    weight = 5;
                    break;
                case "chests/end_city_treasure":
                case "chests/jungle_temple":
                case "chests/stronghold_corridor":
                case "chests/village_blacksmith":
                    weight = 1;
                    break;
                default:
                    return;
            }
        } else {
            return;
        }
        LootPool pool = event.getTable().getPool("main");
        String name = HORSE_ARMOR.getRegistryName().toString();
        if (pool != null && pool.getEntry(name) == null) {
            pool.addEntry(new LootEntryItem(HORSE_ARMOR, weight, 0, new LootFunction[0],
                    new LootCondition[0], name));
        }
    }
}
