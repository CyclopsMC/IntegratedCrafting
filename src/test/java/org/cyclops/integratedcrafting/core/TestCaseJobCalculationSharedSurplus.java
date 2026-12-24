package org.cyclops.integratedcrafting.core;

import com.google.common.collect.Iterables;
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

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;

/**
 * A recipe that needs the same craftable part in two slots, of which one slot can partially be taken from storage.
 * The ingredient of the parts is crafted with a surplus, which must be used for the parts of both slots.
 * @author rubensworks
 */
public class TestCaseJobCalculationSharedSurplus {

    private static final ComplexStack C_TARGET_2 = new ComplexStack(ComplexStack.Group.A, 0, 2, null);
    private static final ComplexStack C_TARGET = new ComplexStack(ComplexStack.Group.A, 0, 1, null);
    private static final ComplexStack C_PART = new ComplexStack(ComplexStack.Group.A, 1, 1, null);
    private static final ComplexStack C_X = new ComplexStack(ComplexStack.Group.A, 2, 1, null);
    private static final ComplexStack C_X_9 = new ComplexStack(ComplexStack.Group.A, 2, 9, null);
    private static final ComplexStack C_Y = new ComplexStack(ComplexStack.Group.A, 3, 1, null);
    private static final ComplexStack C_X_BLOCK = new ComplexStack(ComplexStack.Group.A, 4, 1, null);

    private RecipeIndexDefault recipeIndex;
    private IRecipeDefinition recipeTarget;
    private IRecipeDefinition recipePart;
    private IRecipeDefinition recipeX;

    private Function<IngredientComponent<?, ?>, IIngredientComponentStorage> storageGetter;
    private Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemory;
    private Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> simulatedExtractionMemoryReusable;
    private CraftingHelpers.IIdentifierGenerator identifierGenerator;
    private CraftingJobDependencyGraph craftingJobDependencyGraph;
    private Set<IPrototypedIngredient> parentDependencies;

    @BeforeEach
    public void beforeEach() {
        recipeIndex = new RecipeIndexDefault();
        recipeTarget = RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_PART, C_PART),
                Lists.newArrayList(C_TARGET)
        );
        recipeIndex.addRecipe(recipeTarget);
        recipePart = RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_X, C_Y),
                Lists.newArrayList(C_PART)
        );
        recipeIndex.addRecipe(recipePart);
        recipeX = RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_X_BLOCK),
                Lists.newArrayList(C_X_9)
        );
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

        // One craft of X is enough for all parts
        IngredientComponentStorageCollectionWrapper<ComplexStack, Integer> storage = new IngredientComponentStorageCollectionWrapper<>(new IngredientCollectionPrototypeMap<>(IngredientComponentStubs.COMPLEX));
        storage.insert(C_PART, false);
        storage.insert(C_X_BLOCK, false);
        storage.insert(C_Y, false);
        storage.insert(C_Y, false);
        storage.insert(C_Y, false);
        storageGetter = (c) -> storage;
    }

    protected void assertJobs(CraftingJob jobMain) {
        assertThat(jobMain.getRecipe(), equalTo(recipeTarget));
        assertThat(craftingJobDependencyGraph.getCraftingJobs().size(), equalTo(3));

        CraftingJob jobPart = Iterables.getOnlyElement(craftingJobDependencyGraph.getDependencies(jobMain));
        assertThat(jobPart.getRecipe(), equalTo(recipePart));
        assertThat(jobPart.getAmount(), equalTo(3));
        CraftingJob jobX = Iterables.getOnlyElement(craftingJobDependencyGraph.getDependencies(jobPart));
        assertThat(jobX.getRecipe(), equalTo(recipeX));
        assertThat(jobX.getAmount(), equalTo(1));
    }

    @Test
    public void testCraft() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_TARGET_2, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, false);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);

        assertJobs(jobMain);
    }

    @Test
    public void testCraftCollectMissing() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_TARGET_2, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, true);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);

        assertJobs(jobMain);
    }

}
