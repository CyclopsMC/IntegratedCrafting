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

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;

/**
 * A recipe that is tried first, but abandoned halfway because one of its ingredients is missing,
 * must not influence the recipe that is tried next.
 * @author rubensworks
 */
public class TestCaseJobCalculationAbandonedRecipe {

    private static final ComplexStack C_TARGET = new ComplexStack(ComplexStack.Group.A, 0, 1, null);
    private static final ComplexStack C_A = new ComplexStack(ComplexStack.Group.A, 1, 1, null);
    private static final ComplexStack C_A_INNER = new ComplexStack(ComplexStack.Group.A, 2, 1, null);
    private static final ComplexStack C_B = new ComplexStack(ComplexStack.Group.A, 3, 1, null);
    private static final ComplexStack C_SOURCE = new ComplexStack(ComplexStack.Group.A, 4, 1, null);

    private RecipeIndexDefault recipeIndex;
    private IRecipeDefinition recipeTargetFromSource;

    private Function<IngredientComponent<?, ?>, IIngredientComponentStorage> storageGetter;
    private Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemory;
    private Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> simulatedExtractionMemoryReusable;
    private CraftingHelpers.IIdentifierGenerator identifierGenerator;
    private CraftingJobDependencyGraph craftingJobDependencyGraph;
    private Set<IPrototypedIngredient> parentDependencies;

    @BeforeEach
    public void beforeEach() {
        recipeIndex = new RecipeIndexDefault();

        // Tried first: A can be crafted (through a job with its own dependency), but B can not.
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_A, C_B),
                Lists.newArrayList(C_TARGET)
        ));
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_A_INNER),
                Lists.newArrayList(C_A)
        ));
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_SOURCE),
                Lists.newArrayList(C_A_INNER)
        ));

        // Tried next, needs the same source that the abandoned recipe reserved.
        recipeTargetFromSource = RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_SOURCE),
                Lists.newArrayList(C_TARGET)
        );
        recipeIndex.addRecipe(recipeTargetFromSource);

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

        IngredientComponentStorageCollectionWrapper<ComplexStack, Integer> storage = new IngredientComponentStorageCollectionWrapper<>(new IngredientCollectionPrototypeMap<>(IngredientComponentStubs.COMPLEX));
        storage.insert(C_SOURCE, false);
        storageGetter = (c) -> storage;
    }

    protected void assertTargetFromSource(CraftingJob jobMain) {
        assertThat(jobMain.getRecipe(), equalTo(recipeTargetFromSource));
        assertThat(jobMain.getIngredientsStorage().getInstances(IngredientComponentStubs.COMPLEX), equalTo(Lists.newArrayList(
                C_SOURCE
        )));
        // Jobs of the abandoned recipe would otherwise be scheduled along with the graph
        assertThat(craftingJobDependencyGraph.getCraftingJobs().size(), equalTo(1));
        assertThat(craftingJobDependencyGraph.getCraftingJobs().contains(jobMain), equalTo(true));
    }

    @Test
    public void testCraft() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_TARGET, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, false);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);

        assertTargetFromSource(jobMain);
    }

    @Test
    public void testCraftCollectMissing() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_TARGET, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, true);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);

        assertTargetFromSource(jobMain);
    }

}
