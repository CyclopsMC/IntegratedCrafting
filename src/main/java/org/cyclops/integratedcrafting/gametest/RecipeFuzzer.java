package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Lists;
import com.google.common.math.LongMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.apache.logging.log4j.Level;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.Capabilities;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IPrototypedIngredientAlternatives;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeDefinition;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeHandler;
import org.cyclops.integratedcrafting.IntegratedCrafting;

import java.math.RoundingMode;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Selects a random output from the recipes of the crafters, with random recipes for its (indirect) ingredients,
 * and random other crafts with these recipes that are requested while the first one may still be running.
 * The recipes are read from the recipe handlers of the crafters, as players do with attuned crafting interfaces or machine readers.
 *
 * @author rubensworks
 */
public class RecipeFuzzer {

    public static final Map<RecipeType<?>, Block> CRAFTERS = Map.of(
            RecipeType.CRAFTING, Blocks.CRAFTING_TABLE,
            RecipeType.SMITHING, Blocks.SMITHING_TABLE,
            RecipeType.STONECUTTING, Blocks.STONECUTTER);
    // All recipes must fit in a single crafting interface
    private static final int MAX_RECIPES = 9;
    private static final int MAX_OPERATIONS = 100;

    private static Map<Item, List<FuzzRecipe>> recipesByOutput;

    private final Random random;
    private final ItemStack output;
    private final List<ItemStack> requests;
    private final Map<Item, FuzzRecipe> recipes = new LinkedHashMap<>();
    // Everything that is produced or consumed by the recipes
    private final Set<Item> items = new LinkedHashSet<>();
    private final Map<Item, Long> rawMaterials = new LinkedHashMap<>();
    private long operations;

    public RecipeFuzzer(ServerLevel level, Random random, int storageSlots) {
        if (recipesByOutput == null) {
            recipesByOutput = loadRecipes(level);
        }
        this.random = random;

        List<Item> outputs = recipesByOutput.keySet().stream().sorted(Comparator.comparing(RecipeFuzzer::getId)).toList();
        // Few random recipes share craftable ingredients, while these are the hardest to plan
        boolean requireShared = random.nextInt(4) != 0;
        ItemStack output;
        List<ItemStack> requests;
        do {
            this.recipes.clear();
            this.items.clear();
            this.rawMaterials.clear();
            this.operations = 0;
            output = new ItemStack(outputs.get(random.nextInt(outputs.size())), 1 + random.nextInt(6));
            addItem(output.getItem(), List.of());
            requests = Lists.newArrayList(output);
            List<Item> craftables = Lists.newArrayList(this.recipes.keySet());
            for (int i = random.nextInt(3); i > 0 && !craftables.isEmpty(); i--) {
                requests.add(new ItemStack(craftables.get(random.nextInt(craftables.size())), 1 + random.nextInt(6)));
            }
        } while (!isUnambiguous() || (requireShared && !hasSharedCraftable()) || !calculateRawMaterials(requests) || getRequiredSlots(requests) > storageSlots);
        this.output = output;
        this.requests = requests;
    }

    /**
     * @return The crafts to request, of which the first one is the output.
     */
    public List<ItemStack> getRequests() {
        return requests;
    }

    public Collection<FuzzRecipe> getRecipes() {
        return recipes.values();
    }

    /**
     * @return Just enough raw materials, and random amounts of craftable ingredients.
     */
    public List<ItemStack> getStorage() {
        List<ItemStack> storage = Lists.newArrayList();
        this.rawMaterials.forEach((item, amount) -> {
            int maxStackSize = item.getDefaultMaxStackSize();
            for (long remaining = amount; remaining > 0; remaining -= maxStackSize) {
                storage.add(new ItemStack(item, (int) Math.min(remaining, maxStackSize)));
            }
        });
        for (Item item : this.recipes.keySet()) {
            int amount = this.random.nextInt(Math.min(13, item.getDefaultMaxStackSize()) + 1);
            if (item != this.output.getItem() && amount > 0) {
                storage.add(new ItemStack(item, amount));
            }
        }
        return storage;
    }

    /**
     * @param recipe A recipe.
     * @return For each input of the recipe, the only accepted item that can be present.
     */
    public List<Item> getInputs(IRecipeDefinition recipe) {
        return getInputAlternatives(recipe).stream()
                .map(alternatives -> alternatives.stream().filter(this.items::contains).findFirst().orElseThrow())
                .toList();
    }

    protected void addItem(Item item, List<Item> dependents) {
        this.items.add(item);

        // Leave out recipes that would lead to a cycle
        List<Item> dependentsNew = Lists.newArrayList(dependents);
        dependentsNew.add(item);
        List<FuzzRecipe> candidates = recipesByOutput.getOrDefault(item, List.of()).stream()
                .filter(recipe -> recipe.inputs().stream().noneMatch(alternatives -> dependentsNew.stream().anyMatch(alternatives::contains)))
                .toList();
        if (candidates.isEmpty() || this.recipes.size() == MAX_RECIPES || (!dependents.isEmpty() && this.random.nextInt(8) == 0)) {
            return;
        }

        FuzzRecipe recipe = candidates.get(this.random.nextInt(candidates.size()));
        this.recipes.put(item, recipe);
        for (Set<Item> alternatives : recipe.inputs()) {
            // Reuse items where possible, so that recipes share ingredients
            if (alternatives.stream().noneMatch(this.items::contains)) {
                addItem(Lists.newArrayList(alternatives).get(this.random.nextInt(alternatives.size())), dependentsNew);
            }
        }
    }

    // If multiple alternatives can be present, we can not determine what will be consumed.
    protected boolean isUnambiguous() {
        return this.recipes.containsKey(this.items.iterator().next())
                && this.recipes.values().stream().flatMap(recipe -> recipe.inputs().stream())
                .allMatch(alternatives -> alternatives.stream().filter(this.items::contains).count() == 1);
    }

    protected boolean hasSharedCraftable() {
        Set<Item> inputs = new HashSet<>();
        return this.recipes.values().stream()
                .flatMap(recipe -> getInputs(recipe.definition()).stream().distinct())
                .anyMatch(input -> !inputs.add(input) && this.recipes.containsKey(input));
    }

    protected boolean calculateRawMaterials(List<ItemStack> requests) {
        return requests.stream().allMatch(request -> calculateRawMaterials(request.getItem(), request.getCount()));
    }

    protected boolean calculateRawMaterials(Item item, long amount) {
        FuzzRecipe recipe = this.recipes.get(item);
        if (recipe == null) {
            this.rawMaterials.merge(item, amount, Long::sum);
            return true;
        }
        long recipeAmount = LongMath.divide(amount, recipe.output().getCount(), RoundingMode.CEILING);
        this.operations += recipeAmount;
        return this.operations <= MAX_OPERATIONS && getInputs(recipe.definition()).stream()
                .collect(Collectors.groupingBy(input -> input, LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream().allMatch(input -> calculateRawMaterials(input.getKey(), input.getValue() * recipeAmount));
    }

    protected long getRequiredSlots(List<ItemStack> requests) {
        // Leave room for initial and leftover craftable ingredients
        return this.rawMaterials.entrySet().stream()
                .mapToLong(entry -> LongMath.divide(entry.getValue(), entry.getKey().getDefaultMaxStackSize(), RoundingMode.CEILING)).sum()
                + this.recipes.size() * 2L
                + requests.stream().mapToLong(request -> LongMath.divide(request.getCount(), request.getMaxStackSize(), RoundingMode.CEILING)).sum();
    }

    protected static Map<Item, List<FuzzRecipe>> loadRecipes(ServerLevel level) {
        List<FuzzRecipe> recipes = Lists.newArrayList();
        int skipped = 0;
        for (Map.Entry<RecipeType<?>, Block> crafter : CRAFTERS.entrySet()) {
            IRecipeHandler recipeHandler = Capabilities.RecipeHandler.BLOCK.getCapability(level, BlockPos.ZERO, crafter.getValue().defaultBlockState(), null, Direction.NORTH);
            for (IRecipeDefinition definition : recipeHandler.getRecipes()) {
                Recipe<?> recipe = level.recipeAccess().byKey(definition.getRecipeId()).map(RecipeHolder::value).orElseThrow();
                ItemStack output = definition.getOutput().getFirstNonEmpty(IngredientComponents.ITEMSTACK);
                if (isPredictable(recipe, definition, output)) {
                    recipes.add(new FuzzRecipe(crafter.getKey(), definition.getRecipeId().identifier(), definition, getInputAlternatives(definition), output));
                } else {
                    skipped++;
                }
            }
        }
        IntegratedCrafting.clog(Level.INFO, "[Fuzzing] Loaded " + recipes.size() + " recipes, skipped " + skipped);
        return recipes.stream()
                .sorted(Comparator.comparing(recipe -> recipe.id().toString()))
                .collect(Collectors.groupingBy(recipe -> recipe.output().getItem()));
    }

    // Skip recipes with a different output for each craft, and recipes that damage their ingredients
    protected static boolean isPredictable(Recipe<?> recipe, IRecipeDefinition definition, ItemStack output) {
        // Their output in the recipe definition is a random armor piece, which differs between game starts
        if (recipe instanceof SmithingTrimRecipe) {
            return false;
        }
        if (recipe instanceof CraftingRecipe craftingRecipe) {
            // Like the crafting table, which fills its grid from the first slot
            List<ItemStack> grid = Lists.newArrayList(Collections.nCopies(9, ItemStack.EMPTY));
            List<IPrototypedIngredientAlternatives<ItemStack, Integer>> inputs = definition.getInputs(IngredientComponents.ITEMSTACK);
            for (int slot = 0; slot < inputs.size(); slot++) {
                grid.set(slot, inputs.get(slot).getAlternatives().iterator().next().getPrototype());
            }
            CraftingInput input = CraftingInput.of(3, 3, grid);
            return ItemStack.matches(craftingRecipe.assemble(input), output)
                    && craftingRecipe.getRemainingItems(input).stream().noneMatch(ItemStack::isDamageableItem);
        }
        return true;
    }

    protected static List<Set<Item>> getInputAlternatives(IRecipeDefinition recipe) {
        return recipe.getInputs(IngredientComponents.ITEMSTACK).stream()
                .map(alternatives -> alternatives.getAlternatives().stream()
                        .map(ingredient -> ingredient.getPrototype())
                        .filter(itemStack -> !itemStack.isEmpty())
                        .map(ItemStack::getItem)
                        .sorted(Comparator.comparing(RecipeFuzzer::getId))
                        .collect(Collectors.<Item, Set<Item>>toCollection(LinkedHashSet::new)))
                .filter(alternatives -> !alternatives.isEmpty())
                .toList();
    }

    protected static String getId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    public record FuzzRecipe(RecipeType<?> type, Identifier id, IRecipeDefinition definition, List<Set<Item>> inputs, ItemStack output) {}

}
