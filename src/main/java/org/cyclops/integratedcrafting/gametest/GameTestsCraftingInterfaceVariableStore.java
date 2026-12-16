package org.cyclops.integratedcrafting.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import org.apache.commons.lang3.tuple.Pair;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.core.part.PartTypeInterfaceCraftingVariableBase;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCrafting;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCraftingEnumerated;
import org.cyclops.integratedcrafting.part.PartTypes;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.blockentity.BlockEntityVariablestore;
import org.cyclops.integrateddynamics.core.evaluate.operator.Operators;

import java.util.List;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createBasicNetwork;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createVariableForRecipe;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createVariableForRecipeList;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableForOperator;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.getVariableFacade;

/**
 * Crafting interfaces holding variables that refer to variables in a variable store.
 */
public class GameTestsCraftingInterfaceVariableStore {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 2000;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);
    public static final int SETTLE_TICKS = 40;

    private static final Identifier RECIPE_CHEST = Identifier.fromNamespaceAndPath("minecraft", "chest");
    private static final Identifier RECIPE_CRAFTING_TABLE = Identifier.fromNamespaceAndPath("minecraft", "crafting_table");

    /**
     * Taking a referenced list out of the variable store removes the recipes,
     * and putting it back restores them.
     * Related to CyclopsMC/IntegratedCrafting#267
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testCraftingInterfaceEnumeratedVariableStoreReinsert(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCraftingEnumerated.State> positions =
                createBasicNetwork(helper, POS, PartTypes.INTERFACE_CRAFTING_ENUMERATED, Blocks.CRAFTING_TABLE);
        BlockEntityVariablestore variableStore = placeVariableStore(helper);

        ItemStack variableChest = createVariableForRecipeList(helper.getLevel(), List.of(Pair.<RecipeType<?>, Identifier>of(RecipeType.CRAFTING, RECIPE_CHEST)));
        ItemStack variableCraftingTable = createVariableForRecipeList(helper.getLevel(), List.of(Pair.<RecipeType<?>, Identifier>of(RecipeType.CRAFTING, RECIPE_CRAFTING_TABLE)));
        variableStore.getInventory().setItem(0, variableChest);
        variableStore.getInventory().setItem(1, variableCraftingTable);

        positions.interfaceStates().get(0).getInventoryVariables().setItem(0, createVariableForOperator(helper.getLevel(),
                Operators.LIST_CONCAT, new int[]{
                        getVariableFacade(helper.getLevel(), variableChest).getId(),
                        getVariableFacade(helper.getLevel(), variableCraftingTable).getId()
                }));

        assertRecipesRestoredAfterReinsert(helper, positions.interfaceStates().get(0), variableStore, variableChest, 2);
    }

    /**
     * Same as above, for the regular crafting interface.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testCraftingInterfaceVariableStoreReinsert(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions =
                createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE);
        BlockEntityVariablestore variableStore = placeVariableStore(helper);

        ItemStack variableChest = createVariableForRecipe(helper.getLevel(), RecipeType.CRAFTING, RECIPE_CHEST);
        variableStore.getInventory().setItem(0, variableChest);

        positions.interfaceStates().get(0).getInventoryVariables().setItem(0, createVariableForOperator(helper.getLevel(),
                Operators.GENERAL_IDENTITY, new int[]{
                        getVariableFacade(helper.getLevel(), variableChest).getId()
                }));

        assertRecipesRestoredAfterReinsert(helper, positions.interfaceStates().get(0), variableStore, variableChest, 1);
    }

    private static BlockEntityVariablestore placeVariableStore(GameTestHelper helper) {
        helper.setBlock(POS.south(), RegistryEntries.BLOCK_VARIABLE_STORE.get());
        return helper.getBlockEntity(POS.south(), BlockEntityVariablestore.class);
    }

    private static void assertRecipesRestoredAfterReinsert(GameTestHelper helper,
                                                           PartTypeInterfaceCraftingVariableBase.State<?, ?> state,
                                                           BlockEntityVariablestore variableStore,
                                                           ItemStack variableReferenced, int recipes) {
        int[] phase = {0};
        long[] phaseStart = {0};
        helper.succeedWhen(() -> {
            if (phase[0] == 0) {
                assertRecipes(helper, state, recipes, "Initial");
                assertSettled(helper, phaseStart[0]);
                variableStore.getInventory().setItem(0, ItemStack.EMPTY);
                phase[0]++;
                phaseStart[0] = helper.getTick();
                throw new GameTestAssertException(Component.literal("Waiting for the removed variable to be picked up"), (int) helper.getTick());
            }
            if (phase[0] == 1) {
                assertRecipes(helper, state, 0, "After removal");
                assertSettled(helper, phaseStart[0]);
                variableStore.getInventory().setItem(0, variableReferenced);
                phase[0]++;
                throw new GameTestAssertException(Component.literal("Waiting for the reinserted variable to be picked up"), (int) helper.getTick());
            }
            assertRecipes(helper, state, recipes, "After reinsertion");
            helper.assertTrue(state.isRecipeSlotValid(0), Component.literal("Recipe slot is not valid after reinsertion: " + state.getRecipeSlotUnlocalizedMessage(0)));
        });
    }

    /**
     * Players don't swap variables within a few ticks, during which pending reloads would hide the problem.
     */
    private static void assertSettled(GameTestHelper helper, long phaseStart) {
        helper.assertTrue(helper.getTick() - phaseStart >= SETTLE_TICKS, Component.literal("Waiting for the interface to settle"));
    }

    private static void assertRecipes(GameTestHelper helper, PartTypeInterfaceCraftingVariableBase.State<?, ?> state,
                                      int expected, String moment) {
        helper.assertValueEqual(state.getRecipes().size(), expected, Component.literal(moment + " recipe count in the interface is incorrect"));
        helper.assertValueEqual(state.getCraftingNetwork().getRecipeIndex(state.getChannelCrafting()).getRecipes().size(), expected,
                Component.literal(moment + " recipe count in the crafting network is incorrect"));
    }
}
