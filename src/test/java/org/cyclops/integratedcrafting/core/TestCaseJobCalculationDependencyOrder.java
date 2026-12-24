package org.cyclops.integratedcrafting.core;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeDefinition;
import org.cyclops.cyclopscore.datastructure.Wrapper;
import org.cyclops.cyclopscore.ingredient.collection.IngredientCollectionPrototypeMap;
import org.cyclops.cyclopscore.ingredient.storage.IngredientComponentStorageCollectionWrapper;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.api.crafting.CraftingJobDependencyGraph;
import org.cyclops.integratedcrafting.api.crafting.RecursiveCraftingRecipeException;
import org.cyclops.integratedcrafting.api.crafting.UnknownCraftingRecipeException;
import org.cyclops.integratedcrafting.ingredient.ComplexStack;
import org.cyclops.integratedcrafting.ingredient.IngredientComponentStubs;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;

/**
 * A recipe of which all ingredients must be crafted with a different recipe.
 * The dependencies of its job must be in the order of its ingredients, and not depend on hash codes,
 * which differ between game starts for identity-based hash codes.
 * @author rubensworks
 */
public class TestCaseJobCalculationDependencyOrder {

    private static final int INGREDIENTS = 8;
    private static final ComplexStack C_TARGET = new ComplexStack(ComplexStack.Group.A, INGREDIENTS, 1, null);

    @Test
    public void testDependencyOrder() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        RecipeIndexDefault recipeIndex = new RecipeIndexDefault();
        IngredientComponentStorageCollectionWrapper<ComplexStack, Integer> storage = new IngredientComponentStorageCollectionWrapper<>(new IngredientCollectionPrototypeMap<>(IngredientComponentStubs.COMPLEX));
        List<ComplexStack> parts = Lists.newArrayList();
        List<IRecipeDefinition> partRecipes = Lists.newArrayList();
        for (int i = 0; i < INGREDIENTS; i++) {
            ComplexStack part = new ComplexStack(ComplexStack.Group.A, i, 1, null);
            ComplexStack source = new ComplexStack(ComplexStack.Group.B, i, 1, null);
            IRecipeDefinition partRecipe = RecipeHelpers.newSimpleRecipe(Lists.newArrayList(source), Lists.newArrayList(part));
            recipeIndex.addRecipe(partRecipe);
            storage.insert(source, false);
            parts.add(part);
            partRecipes.add(partRecipe);
        }
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(parts, Lists.newArrayList(C_TARGET)));

        Wrapper<Integer> id = new Wrapper<>(0);
        CraftingJobDependencyGraph craftingJobDependencyGraph = new CraftingJobDependencyGraph();
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, c -> storage,
                IngredientComponentStubs.COMPLEX, C_TARGET, ComplexStack.Match.EXACT, true,
                Maps.newIdentityHashMap(), Maps.newIdentityHashMap(), () -> {
                    int last = id.get();
                    id.set(last + 1);
                    return last;
                }, craftingJobDependencyGraph, Sets.newHashSet(), false);

        assertThat(jobMain.getDependencyCraftingJobs().intStream()
                        .mapToObj(dependency -> partRecipes.indexOf(craftingJobDependencyGraph.getCraftingJob(dependency).getRecipe()))
                        .collect(Collectors.toList()),
                equalTo(IntStream.range(0, INGREDIENTS).boxed().collect(Collectors.toList())));
    }

}
