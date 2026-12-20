package xy177.farmersfuturedelight.compat.jei;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.recipe.IFocus;
import net.minecraft.item.ItemStack;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.api.WorkstationRecipes;

final class FFDJeiTrimPreview {
    private final IGuiItemStackGroup slots;
    private final FFDJeiRecipe recipe;
    private final List<ItemStack> templates;
    private final List<ItemStack> bases;
    private final List<ItemStack> materials;
    private final List<WorkstationRecipes.Recipe> competingRecipes;
    private final boolean hasTrimmedBases;
    private long step;
    private long nextChange;

    FFDJeiTrimPreview(IGuiItemStackGroup slots, FFDJeiRecipe recipe, long now) {
        this.slots = slots;
        this.recipe = recipe;
        templates = recipe.inputs.get(0);
        bases = recipe.inputs.get(1);
        materials = recipe.inputs.get(2);
        competingRecipes = new ArrayList<>();
        hasTrimmedBases = bases.stream().anyMatch(base -> {
            ArmorTrims.Trim trim = ArmorTrims.getTrim(base);
            if (trim == null || !recipe.trimPattern.equals(trim.pattern)) return false;
            ArmorTrims.Material previous = ArmorTrims.getMaterial(trim.material);
            return materials.stream().anyMatch(material -> ArmorTrims.findMaterial(material) == previous);
        });
        List<WorkstationRecipes.Recipe> smithing = WorkstationRecipes.getRecipes(WorkstationRecipes.Type.SMITHING);
        int index = smithing.indexOf(recipe.trimRecipe);
        for (WorkstationRecipes.Recipe other : smithing.subList(index + 1, smithing.size())) {
            if (templates.stream().anyMatch(other.getIngredients().get(0)::apply)) competingRecipes.add(other);
        }
        slots.setOverrideDisplayFocus(null);
        long combinations = (long) templates.size() * bases.size() * materials.size();
        updateSlots(combinations);
        nextChange = now + 1000;
    }

    void update(long now, boolean paused) {
        if (paused || now < nextChange) return;
        nextChange = now + 1000;
        if (templates.size() > 1 || bases.size() > 1 || materials.size() > 1) updateSlots(64);
    }

    public void updateSlots(long attempts) {
        List<ItemStack> inputs = Arrays.asList(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        for (long attempt = 0; attempt < attempts; attempt++, step++) {
            int baseIndex = (int) (step % bases.size());
            long round = step / bases.size();
            int materialIndex = (int) ((baseIndex + round) % materials.size());
            int templateIndex = (int) ((baseIndex + materialIndex + round / materials.size()) % templates.size());
            ItemStack template = templates.get(templateIndex);
            ItemStack base = bases.get(baseIndex);
            ItemStack material = materials.get(materialIndex);
            inputs.set(0, template);
            inputs.set(1, base);
            inputs.set(2, material);
            if (!canAssemble(inputs)) continue;

            ItemStack output = recipe.trimRecipe.assemble(inputs);
            if (output.isEmpty()) continue;
            if (competingRecipes.isEmpty() && !hasTrimmedBases) {
                setDisplayed(0, template, templates);
                setDisplayed(1, base, bases);
                setDisplayed(2, material, materials);
            } else {
                slots.set(0, template);
                setBases(inputs, base);
                slots.set(2, material);
            }
            slots.set(3, output);
            step++;
            return;
        }
    }

    public void setBases(List<ItemStack> inputs, ItemStack displayed) {
        if (bases.size() == 1) {
            slots.set(1, displayed);
            return;
        }

        List<ItemStack> candidates = new ArrayList<>(bases.size());
        for (ItemStack base : bases) {
            inputs.set(1, base);
            if (canAssemble(inputs)) candidates.add(base);
        }
        setDisplayed(1, displayed, candidates);
    }

    public void setDisplayed(int slot, ItemStack displayed, List<ItemStack> candidates) {
        if (candidates.size() == 1) {
            slots.set(slot, displayed);
            return;
        }
        List<ItemStack> ordered = new ArrayList<>(candidates.size());
        ordered.add(displayed);
        for (ItemStack candidate : candidates) {
            if (candidate != displayed) ordered.add(candidate);
        }
        slots.setOverrideDisplayFocus(new IFocus<ItemStack>() {
            @Override
            public Mode getMode() {
                return Mode.INPUT;
            }

            @Override
            public ItemStack getValue() {
                return displayed;
            }
        });
        slots.set(slot, ordered);
        slots.setOverrideDisplayFocus(null);
    }

    public boolean canAssemble(List<ItemStack> inputs) {
        for (WorkstationRecipes.Recipe other : competingRecipes) {
            if (other.matches(inputs)) return false;
        }
        ArmorTrims.Trim trim = ArmorTrims.getTrim(inputs.get(1));
        if (trim == null || !recipe.trimPattern.equals(trim.pattern)) return true;
        ArmorTrims.Material material = ArmorTrims.findMaterial(inputs.get(2));
        return material != null && !material.id.equals(trim.material);
    }
}
