package org.cyclops.integratedcrafting.core;

import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IPrototypedIngredientAlternatives;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeDefinition;
import org.cyclops.commoncapabilities.api.capability.recipehandler.PrototypedIngredientAlternativesList;
import org.cyclops.commoncapabilities.api.capability.recipehandler.RecipeDefinition;
import org.cyclops.commoncapabilities.api.ingredient.IPrototypedIngredient;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.MixedIngredients;
import org.cyclops.commoncapabilities.api.ingredient.PrototypedIngredient;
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
import org.junit.jupiter.api.Timeout;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;

/**
 * This corresponds to dyeing wool in a crafting table, where a dye recipe accepts any other wool color.
 * The first wool alternative needs a dye that can only be crafted through a recursive recipe (lapis and lapis blocks),
 * while a later alternative (white wool) can be crafted from string.
 * @author rubensworks
 */
public class TestCaseJobCalculationDyedWoolRecursionAlternatives {

    private static final ComplexStack C_ORANGE_WOOL = new ComplexStack(ComplexStack.Group.A, 0, 1, null);
    private static final ComplexStack C_BLUE_WOOL = new ComplexStack(ComplexStack.Group.A, 1, 1, null);
    private static final ComplexStack C_WHITE_WOOL = new ComplexStack(ComplexStack.Group.A, 2, 1, null);
    private static final ComplexStack C_ORANGE_DYE = new ComplexStack(ComplexStack.Group.A, 3, 1, null);
    private static final ComplexStack C_BLUE_DYE = new ComplexStack(ComplexStack.Group.A, 4, 1, null);
    private static final ComplexStack C_LAPIS = new ComplexStack(ComplexStack.Group.A, 5, 1, null);
    private static final ComplexStack C_LAPIS_BLOCK = new ComplexStack(ComplexStack.Group.A, 6, 1, null);
    private static final ComplexStack C_STRING = new ComplexStack(ComplexStack.Group.A, 7, 1, null);
    private static final ComplexStack C_BLACK_WOOL = new ComplexStack(ComplexStack.Group.A, 8, 1, null);
    private static final ComplexStack C_BLACK_DYE = new ComplexStack(ComplexStack.Group.A, 9, 1, null);

    private RecipeIndexDefault recipeIndex;
    private IRecipeDefinition recipeDyeOrangeWool;
    private IRecipeDefinition recipeWhiteWool;

    private Function<IngredientComponent<?, ?>, IIngredientComponentStorage> storageGetter;
    private Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemory;
    private Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> simulatedExtractionMemoryReusable;
    private CraftingHelpers.IIdentifierGenerator identifierGenerator;
    private CraftingJobDependencyGraph craftingJobDependencyGraph;
    private Set<IPrototypedIngredient> parentDependencies;

    private static IRecipeDefinition newRecipeWithAlternatives(List<List<ComplexStack>> inputs, ComplexStack output) {
        Map<IngredientComponent<?, ?>, List<IPrototypedIngredientAlternatives<?, ?>>> mapIn = Maps.newIdentityHashMap();
        mapIn.put(IngredientComponentStubs.COMPLEX, inputs
                .stream()
                .map(alternatives -> new PrototypedIngredientAlternativesList<>(alternatives
                        .stream()
                        .map(i -> new PrototypedIngredient<>(IngredientComponentStubs.COMPLEX, i, ComplexStack.Match.EXACT))
                        .collect(Collectors.toList())))
                .collect(Collectors.toList()));
        Map<IngredientComponent<?, ?>, List<?>> mapOut = Maps.newIdentityHashMap();
        mapOut.put(IngredientComponentStubs.COMPLEX, Lists.newArrayList(output));
        return new RecipeDefinition(mapIn, new MixedIngredients(mapOut));
    }

    @BeforeEach
    public void beforeEach() {
        recipeIndex = new RecipeIndexDefault();

        recipeDyeOrangeWool = newRecipeWithAlternatives(Arrays.asList(
                Lists.newArrayList(C_ORANGE_DYE),
                Lists.newArrayList(C_BLACK_WOOL, C_BLUE_WOOL, C_WHITE_WOOL)
        ), C_ORANGE_WOOL);
        recipeIndex.addRecipe(recipeDyeOrangeWool);
        recipeIndex.addRecipe(newRecipeWithAlternatives(Arrays.asList(
                Lists.newArrayList(C_BLACK_DYE),
                Lists.newArrayList(C_ORANGE_WOOL, C_BLUE_WOOL, C_WHITE_WOOL)
        ), C_BLACK_WOOL));
        recipeIndex.addRecipe(newRecipeWithAlternatives(Arrays.asList(
                Lists.newArrayList(C_BLUE_DYE),
                Lists.newArrayList(C_ORANGE_WOOL, C_BLACK_WOOL, C_WHITE_WOOL)
        ), C_BLUE_WOOL));
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_LAPIS),
                Lists.newArrayList(C_BLUE_DYE)
        ));
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_LAPIS_BLOCK),
                Lists.newArrayList(C_LAPIS.withAmount(9))
        ));
        recipeIndex.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_LAPIS.withAmount(9)),
                Lists.newArrayList(C_LAPIS_BLOCK)
        ));
        recipeWhiteWool = RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_STRING.withAmount(4)),
                Lists.newArrayList(C_WHITE_WOOL)
        );
        recipeIndex.addRecipe(recipeWhiteWool);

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

        // Exactly enough string for one white wool
        IngredientComponentStorageCollectionWrapper<ComplexStack, Integer> storage = new IngredientComponentStorageCollectionWrapper<>(new IngredientCollectionPrototypeMap<>(IngredientComponentStubs.COMPLEX));
        storage.insert(C_ORANGE_DYE, false);
        storage.insert(C_STRING.withAmount(4), false);
        storageGetter = (c) -> storage;
    }

    protected void assertOrangeWoolFromWhiteWool(CraftingJob jobMain) {
        assertThat(jobMain.getRecipe(), equalTo(recipeDyeOrangeWool));
        assertThat(jobMain.getAmount(), equalTo(1));
        assertThat(jobMain.getIngredientsStorage().getInstances(IngredientComponentStubs.COMPLEX), equalTo(Lists.newArrayList(
                C_ORANGE_DYE
        )));

        assertThat(craftingJobDependencyGraph.getCraftingJobs().size(), equalTo(2));
        assertThat(craftingJobDependencyGraph.getDependencies(jobMain).size(), equalTo(1));
        CraftingJob jobWool = Iterables.getFirst(craftingJobDependencyGraph.getDependencies(jobMain), null);
        assertThat(jobWool.getRecipe(), equalTo(recipeWhiteWool));
        assertThat(jobWool.getAmount(), equalTo(1));
        assertThat(jobWool.getIngredientsStorage().getInstances(IngredientComponentStubs.COMPLEX), equalTo(Lists.newArrayList(
                C_STRING.withAmount(4)
        )));
    }

    @Test
    public void testCraftIngredient() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_ORANGE_WOOL, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, false);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);

        assertOrangeWoolFromWhiteWool(jobMain);
    }

    @Test
    public void testCraftIngredientCollectMissing() throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        CraftingJob jobMain = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                IngredientComponentStubs.COMPLEX, C_ORANGE_WOOL, ComplexStack.Match.EXACT, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, true);
        craftingJobDependencyGraph.addCraftingJobId(jobMain);

        assertOrangeWoolFromWhiteWool(jobMain);
    }

    @Test
    public void testCraftRecipeCollectMissing() throws RecursiveCraftingRecipeException {
        // This is how a crafting plan is calculated in a storage terminal
        PartialCraftingJobCalculation result = CraftingHelpers.calculateCraftingJobs(recipeIndex, 0, storageGetter,
                recipeDyeOrangeWool, 1, true,
                simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, true);
        assertThat(result.getMissingDependencies(), equalTo(null));
        craftingJobDependencyGraph.addCraftingJobId(result.getCraftingJob());

        assertOrangeWoolFromWhiteWool(result.getCraftingJob());
    }

    /**
     * With all dyes available but no wool or string, every wool color can be dyed out of every other color.
     * This must fail quickly, instead of exploring all permutations of wool colors.
     */
    @Test
    @Timeout(value = 10000, unit = TimeUnit.MILLISECONDS)
    public void testCraftAllColorsWithoutWoolSource() {
        int colors = 16;
        RecipeIndexDefault recipeIndexColors = new RecipeIndexDefault();
        IngredientComponentStorageCollectionWrapper<ComplexStack, Integer> storage = new IngredientComponentStorageCollectionWrapper<>(new IngredientCollectionPrototypeMap<>(IngredientComponentStubs.COMPLEX));
        IRecipeDefinition recipeFirstColor = null;
        for (int color = 0; color < colors; color++) {
            ComplexStack wool = new ComplexStack(ComplexStack.Group.A, color, 1, null);
            ComplexStack dye = new ComplexStack(ComplexStack.Group.B, color, 1, null);
            List<ComplexStack> otherWools = Lists.newArrayList();
            for (int otherColor = 0; otherColor < colors; otherColor++) {
                if (otherColor != color) {
                    otherWools.add(new ComplexStack(ComplexStack.Group.A, otherColor, 1, null));
                }
            }
            IRecipeDefinition recipe = newRecipeWithAlternatives(Arrays.asList(Lists.newArrayList(dye), otherWools), wool);
            recipeIndexColors.addRecipe(recipe);
            if (recipeFirstColor == null) {
                recipeFirstColor = recipe;
            }
            storage.insert(dye.withAmount(64), false);
        }
        recipeIndexColors.addRecipe(RecipeHelpers.newSimpleRecipe(
                Lists.newArrayList(C_STRING.withAmount(4)),
                Lists.newArrayList(new ComplexStack(ComplexStack.Group.A, colors - 1, 1, null))
        ));

        try {
            PartialCraftingJobCalculation result = CraftingHelpers.calculateCraftingJobs(recipeIndexColors, 0, (c) -> storage,
                    recipeFirstColor, 1, true,
                    simulatedExtractionMemory, simulatedExtractionMemoryReusable, identifierGenerator, craftingJobDependencyGraph, parentDependencies, true);
            assertThat(result.getCraftingJob(), equalTo(null));
        } catch (RecursiveCraftingRecipeException e) {
            // Failing through recursion is fine as well
        }
    }

}
