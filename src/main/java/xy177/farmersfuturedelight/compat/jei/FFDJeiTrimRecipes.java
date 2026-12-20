package xy177.farmersfuturedelight.compat.jei;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeRegistryPlugin;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.recipe.IStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.api.WorkstationRecipes;
import xy177.farmersfuturedelight.common.item.ItemArmorTrimTemplate;
import xy177.farmersfuturedelight.common.registry.FFDArmorTrims;

final class FFDJeiTrimRecipes implements IRecipeRegistryPlugin {
    private final String category;
    private final ItemStack catalyst;
    private final Map<ResourceLocation, FFDJeiRecipe> recipes = new LinkedHashMap<>();
    private final Map<ResourceLocation, List<ItemStack>> materials = new LinkedHashMap<>();
    private final List<FFDJeiRecipe> overview;

    FFDJeiTrimRecipes(String category, ItemStack catalyst, IStackHelper helper) {
        this.category = category;
        this.catalyst = catalyst;
        List<ItemStack> additions = new ArrayList<>();
        for (ArmorTrims.Material material : ArmorTrims.getMaterials()) {
            List<ItemStack> alternatives = new ArrayList<>();
            for (ItemStack stack : helper.getAllSubtypes(Arrays.asList(material.input.getMatchingStacks()))) {
                if (ArmorTrims.findMaterial(stack) == material
                        && alternatives.stream().noneMatch(existing -> ItemStack.areItemStacksEqual(existing, stack))) {
                    alternatives.add(stack);
                }
            }
            materials.put(material.id, alternatives);
            additions.addAll(alternatives);
        }
        Map<ResourceLocation, ResourceLocation> patterns = new LinkedHashMap<>();
        for (ItemArmorTrimTemplate item : FFDArmorTrims.items()) {
            patterns.put(FFDArmorTrims.getTemplate(item.pattern).recipeId(), item.pattern);
        }
        List<ItemStack> bases = ArmorTrims.getTrimmableArmorStacks();
        List<WorkstationRecipes.Recipe> smithing = WorkstationRecipes.getRecipes(WorkstationRecipes.Type.SMITHING);
        for (int index = 0; index < smithing.size(); index++) {
            WorkstationRecipes.Recipe source = smithing.get(index);
            if (!FFDArmorTrims.isTrimRecipe(source)) continue;
            Ingredient ingredient = source.getIngredients().get(0);
            List<ItemStack> templates = new ArrayList<>();
            for (ItemStack stack : helper.getAllSubtypes(Arrays.asList(ingredient.getMatchingStacks()))) {
                if (!stack.isEmpty() && ingredient.apply(stack) && !hasLaterTrim(smithing, index, stack)) {
                    templates.add(stack);
                }
            }
            ResourceLocation pattern = patterns.getOrDefault(source.getId(), source.getId());
            List<List<ItemStack>> inputs = Arrays.asList(templates, bases, additions);
            if (inputs.stream().noneMatch(List::isEmpty)) recipes.put(pattern, display(source, pattern, inputs));
        }
        overview = new ArrayList<>(recipes.values());
    }

    @Override
    public <V> List<String> getRecipeCategoryUids(IFocus<V> focus) {
        return lookup(focus).isEmpty() ? Collections.emptyList() : Collections.singletonList(category);
    }

    @Override
    public <T extends IRecipeWrapper, V> List<T> getRecipeWrappers(IRecipeCategory<T> requested, IFocus<V> focus) {
        return category.equals(requested.getUid()) ? wrappers(lookup(focus)) : Collections.emptyList();
    }

    @Override
    public <T extends IRecipeWrapper> List<T> getRecipeWrappers(IRecipeCategory<T> requested) {
        return category.equals(requested.getUid()) ? wrappers(overview()) : Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public static <T extends IRecipeWrapper> List<T> wrappers(List<FFDJeiRecipe> recipes) {
        return (List<T>) (List<?>) recipes;
    }

    public List<FFDJeiRecipe> lookup(IFocus<?> focus) {
        if (!(focus.getValue() instanceof ItemStack)) return Collections.emptyList();
        ItemStack stack = (ItemStack) focus.getValue();
        if (stack.isEmpty()) return Collections.emptyList();
        if (focus.getMode() == IFocus.Mode.OUTPUT) return byOutput(stack);
        if (ItemStack.areItemsEqual(stack, catalyst)) return overview();

        List<FFDJeiRecipe> result = new ArrayList<>();
        List<ItemStack> focused = Collections.singletonList(stack.copy());
        for (Map.Entry<ResourceLocation, FFDJeiRecipe> entry : recipes.entrySet()) {
            FFDJeiRecipe recipe = entry.getValue();
            for (int slot = 0; slot < recipe.inputs.size(); slot++) {
                if (!recipe.trimRecipe.getIngredients().get(slot).apply(stack)) continue;
                List<List<ItemStack>> inputs = new ArrayList<>(recipe.inputs);
                inputs.set(slot, focused);
                if (slot == 1) {
                    ArmorTrims.Trim trim = ArmorTrims.getTrim(stack);
                    if (trim != null && entry.getKey().equals(trim.pattern)) {
                        List<ItemStack> additions = new ArrayList<>(inputs.get(2));
                        ArmorTrims.Material previous = ArmorTrims.getMaterial(trim.material);
                        additions.removeIf(addition -> ArmorTrims.findMaterial(addition) == previous);
                        inputs.set(2, additions);
                    }
                }
                if (hasResult(recipe.trimRecipe, entry.getKey(), inputs)) {
                    result.add(display(recipe.trimRecipe, entry.getKey(), inputs));
                }
            }
        }
        return result;
    }

    public List<FFDJeiRecipe> overview() {
        List<FFDJeiRecipe> layouts = new ArrayList<>(overview.size());
        for (FFDJeiRecipe recipe : overview) {
            layouts.add(display(recipe.trimRecipe, recipe.trimPattern, recipe.inputs));
        }
        return layouts;
    }

    public List<FFDJeiRecipe> byOutput(ItemStack output) {
        ArmorTrims.Trim trim = ArmorTrims.getTrim(output);
        if (trim == null) return Collections.emptyList();
        FFDJeiRecipe recipe = recipes.get(trim.pattern);
        List<ItemStack> additions = materials.get(trim.material);
        if (recipe == null || additions == null) return Collections.emptyList();

        ItemStack base = output.copy();
        base.removeSubCompound("Trim");
        base.setCount(1);
        if (!ArmorTrims.canApplyTrim(base)) return Collections.emptyList();
        List<List<ItemStack>> inputs = Arrays.asList(recipe.inputs.get(0), Collections.singletonList(base), additions);
        return hasResult(recipe.trimRecipe, trim.pattern, inputs)
                ? Collections.singletonList(display(recipe.trimRecipe, trim.pattern, inputs)) : Collections.emptyList();
    }

    public static FFDJeiRecipe display(WorkstationRecipes.Recipe source, ResourceLocation pattern,
                                        List<List<ItemStack>> inputs) {
        FFDJeiRecipe recipe = new FFDJeiRecipe();
        recipe.trimRecipe = source;
        recipe.trimPattern = pattern;
        recipe.inputs.addAll(inputs);
        return recipe;
    }

    public static boolean hasLaterTrim(List<WorkstationRecipes.Recipe> recipes, int index, ItemStack template) {
        for (int later = index + 1; later < recipes.size(); later++) {
            WorkstationRecipes.Recipe recipe = recipes.get(later);
            if (FFDArmorTrims.isTrimRecipe(recipe) && recipe.getIngredients().get(0).apply(template)) return true;
        }
        return false;
    }

    public static boolean hasResult(WorkstationRecipes.Recipe source, ResourceLocation pattern,
                                     List<List<ItemStack>> choices) {
        if (choices.stream().anyMatch(List::isEmpty)) return false;
        List<ItemStack> inputs = Arrays.asList(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        for (ItemStack template : choices.get(0)) {
            inputs.set(0, template);
            for (ItemStack base : choices.get(1)) {
                inputs.set(1, base);
                ArmorTrims.Trim trim = ArmorTrims.getTrim(base);
                for (ItemStack addition : choices.get(2)) {
                    inputs.set(2, addition);
                    if (trim != null && pattern.equals(trim.pattern)
                            && ArmorTrims.findMaterial(addition) == ArmorTrims.getMaterial(trim.material)) continue;
                    if (WorkstationRecipes.find(WorkstationRecipes.Type.SMITHING, inputs) == source) return true;
                }
            }
        }
        return false;
    }
}
