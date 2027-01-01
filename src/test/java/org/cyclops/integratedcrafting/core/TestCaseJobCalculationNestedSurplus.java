package org.cyclops.integratedcrafting.core;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeDefinition;
import org.cyclops.commoncapabilities.api.ingredient.IPrototypedIngredient;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.storage.IIngredientComponentStorage;
import org.cyclops.cyclopscore.datastructure.Wrapper;
import org.cyclops.cyclopscore.ingredient.collection.IIngredientCollectionMutable;
import org.cyclops.cyclopscore.ingredient.collection.IngredientCollectionPrototypeMap;
import org.cyclops.cyclopscore.ingredient.storage.IngredientComponentStorageCollectionWrapper;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.api.crafting.CraftingJobDependencyGraph;
import org.cyclops.integratedcrafting.api.crafting.RecursiveCraftingRecipeException;
import org.cyclops.integratedcrafting.api.crafting.UnknownCraftingRecipeException;
import org.cyclops.integratedcrafting.ingredient.ComplexStack;
import org.cyclops.integratedcrafting.ingredient.IngredientComponentStubs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;

/**
 * A recipe that needs ingredient X, of which storage only has a part, and parts that are crafted from X.
 * Crafting X for the parts results in a surplus of X, which must be used by the other parts and the recipe itself.
 * @author rubensworks
 */
public class TestCaseJobCalculationNestedSurplus {

    private static final ComplexStack C_TARGET = new ComplexStack(ComplexStack.Group.A, 0, 1, null);
    private static final ComplexStack C_PART_A = new ComplexStack(ComplexStack.Group.A, 1, 1, null);
    private static final ComplexStack C_PART_B = new ComplexStack(ComplexStack.Group.A, 2, 1, null);
    private static final ComplexStack C_X = new ComplexStack(ComplexStack.Group.A, 3, 1, null);
    private static final ComplexStack C_LOG = new ComplexStack(ComplexStack.Group.A, 4, 1, null);

    private RecipeIndexDefault recipeIndex;
    private IRecipeDefinition recipeX;

    private Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemory;
    private Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> simulatedExtractionMemoryReusable;
    private CraftingHelpers.IIdentifierGenerator identifierGenerator;
    private CraftingJobDependencyGraph craftingJobDependencyGraph;
    private Set<IPrototypedIngredient> parentDependencies;

    @BeforeEach
    public void beforeEach() {
        recipeIndex = new RecipeIndexDefault();
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(Lists.newArrayList(C_X), Lists.newArrayList(C_PART_A)));
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(Lists.newArrayList(C_X), Lists.newArrayList(C_PART_B)));
        recipeX = RecipeHelpers.newSimpleRecipe(Lists.newArrayList(C_LOG), Lists.newArrayList(C_X.withAmount(2)));
        recipeIndex.addRecipe(recipeX);

        simulatedExtractionMemory = Maps.newIdentityHashMap();
        simulatedExtractionMemoryReusable = Maps.newIdentityHashMap();
        Wrapper<Integer> id = new Wrapper<>(0);
        identifierGenerator = () -> {
            int last = id.get();
            id.set(last + 1);
            return last;
        };
        craftingJobDependencyGraph = new CraftingJobDependencyGraph();
        parentDependencies = Sets.newHashSet();
    }

    protected Function<IngredientComponent<?, ?>, IIngredientComponentStorage> createStorage(int x, int logs) {
        IngredientComponentStorageCollectionWrapper<ComplexStack, Integer> storage = new IngredientComponentStorageCollectionWrapper<>(new IngredientCollectionPrototypeMap<>(IngredientComponentStubs.COMPLEX));
        storage.insert(C_X.withAmount(x), false);
        storage.insert(C_LOG.withAmount(logs), false);
        return c -> storage;
    }

    protected CraftingJob calculate(List<ComplexStack> targetInputs, Function<IngredientComponent<?, ?>, IIngredientComponentStorage> storageGetter,
                                    boolean collectMissingRecipes) throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(targetInputs, Lists.newArrayList(C_TARGET)));
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_TARGET, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies,
                collectMissingRecipes);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);
        return jobMain;
    }

    protected int getCraftedAmount(IRecipeDefinition recipe) {
        return craftingJobDependencyGraph.getCraftingJobs().stream()
                .filter(craftingJob -> craftingJob.getRecipe().equals(recipe))
                .mapToInt(CraftingJob::getAmount)
                .sum();
    }

    /**
     * Part B must use the surplus of X that was crafted for part A,
     * even though the target only had part of its X in storage.
     */
    @Test
    public void testSurplusForOtherPart() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        calculate(Lists.newArrayList(C_PART_A, C_PART_B, C_X.withAmount(3)), createStorage(1, 2), false);
        assertThat(getCraftedAmount(recipeX), equalTo(2));
    }

    @Test
    public void testSurplusForOtherPartCollectMissing() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        calculate(Lists.newArrayList(C_PART_A, C_PART_B, C_X.withAmount(3)), createStorage(1, 2), true);
        assertThat(getCraftedAmount(recipeX), equalTo(2));
    }

    /**
     * The target must use the surplus of X that was crafted for part A for its own missing X.
     */
    @Test
    public void testSurplusForTarget() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        calculate(Lists.newArrayList(C_PART_A, C_X.withAmount(2)), createStorage(1, 1), false);
        assertThat(getCraftedAmount(recipeX), equalTo(1));
    }

    @Test
    public void testSurplusForTargetCollectMissing() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        calculate(Lists.newArrayList(C_PART_A, C_X.withAmount(2)), createStorage(1, 1), true);
        assertThat(getCraftedAmount(recipeX), equalTo(1));
    }

}
