package xy177.farmersfuturedelight.core;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.common.util.Constants;
import xy177.farmersfuturedelight.api.FurnaceExperience;

public final class FFDFurnaceExperienceHooks {
    private static final String OUTPUT_EXPERIENCE = "ffdFurnaceOutputExperience";
    private static final double VANILLA_EXPERIENCE = -1.0D;

    private FFDFurnaceExperienceHooks() {
    }

    public static void recordSmelt(TileEntityFurnace furnace, ItemStack result) {
        if (furnace.getClass() != TileEntityFurnace.class || furnace.getWorld() == null || furnace.getWorld().isRemote) return;
        Float experience = FurnaceExperience.getRegisteredExperience(furnace.getStackInSlot(0));
        NBTTagCompound data = furnace.getTileData();
        NBTTagList amounts = data.getTagList(OUTPUT_EXPERIENCE, Constants.NBT.TAG_DOUBLE);
        int produced = result.getCount();
        trimToOutput(amounts, furnace.getStackInSlot(2).getCount() - produced);
        if (experience != null || !amounts.hasNoTags()) {
            NBTTagDouble perItem = new NBTTagDouble(experience == null ? VANILLA_EXPERIENCE : experience / (double) produced);
            for (int item = 0; item < produced; item++) {
                amounts.appendTag(perItem);
            }
        }
        saveTrackedOutput(data, amounts);
    }

    public static int awardExperience(int taken, IInventory inventory, EntityPlayer player) {
        if (taken <= 0 || inventory.getClass() != TileEntityFurnace.class) return taken;
        TileEntityFurnace furnace = (TileEntityFurnace) inventory;
        NBTTagCompound data = furnace.getTileData();
        if (!data.hasKey(OUTPUT_EXPERIENCE, Constants.NBT.TAG_LIST)) return taken;

        NBTTagList amounts = data.getTagList(OUTPUT_EXPERIENCE, Constants.NBT.TAG_DOUBLE);
        int previousCount = furnace.getStackInSlot(2).getCount() + taken;
        trimToOutput(amounts, previousCount);
        int trackedTaken = taken - (previousCount - amounts.tagCount());
        double experience = 0.0D;
        int vanillaCount = taken;
        for (int item = 0; item < trackedTaken; item++) {
            double perItem = amounts.getDoubleAt(0);
            amounts.removeTag(0);
            if (perItem != VANILLA_EXPERIENCE) {
                experience += perItem;
                vanillaCount--;
            }
        }
        saveTrackedOutput(data, amounts);
        furnace.markDirty();
        spawnExperience(player, (float) experience);
        return vanillaCount;
    }

    public static void trimToOutput(NBTTagList amounts, int outputCount) {
        while (amounts.tagCount() > Math.max(0, outputCount)) {
            amounts.removeTag(0);
        }
    }

    public static void saveTrackedOutput(NBTTagCompound data, NBTTagList amounts) {
        while (!amounts.hasNoTags() && amounts.getDoubleAt(0) == VANILLA_EXPERIENCE) {
            amounts.removeTag(0);
        }
        if (amounts.hasNoTags()) {
            data.removeTag(OUTPUT_EXPERIENCE);
        } else {
            data.setTag(OUTPUT_EXPERIENCE, amounts);
        }
    }

    public static void spawnExperience(EntityPlayer player, float experience) {
        int whole = (int) experience;
        if (whole < Integer.MAX_VALUE && experience > whole && player.world.rand.nextDouble() < experience - whole) {
            whole++;
        }
        while (whole > 0) {
            int orb = EntityXPOrb.getXPSplit(whole);
            whole -= orb;
            player.world.spawnEntity(new EntityXPOrb(player.world, player.posX, player.posY + 0.5D, player.posZ + 0.5D, orb));
        }
    }
}
