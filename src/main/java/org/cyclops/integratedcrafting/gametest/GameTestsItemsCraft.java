package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.apache.commons.lang3.tuple.Triple;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IPrototypedIngredientAlternatives;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeDefinition;
import org.cyclops.commoncapabilities.api.capability.recipehandler.PrototypedIngredientAlternativesItemStackTag;
import org.cyclops.commoncapabilities.api.capability.recipehandler.PrototypedIngredientAlternativesList;
import org.cyclops.commoncapabilities.api.capability.recipehandler.RecipeDefinition;
import org.cyclops.commoncapabilities.api.ingredient.IPrototypedIngredient;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.MixedIngredients;
import org.cyclops.commoncapabilities.api.ingredient.PrototypedIngredient;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.core.CraftingHelpers;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCrafting;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCraftingAttuned;
import org.cyclops.integratedcrafting.part.PartTypes;
import org.cyclops.integratedcrafting.part.aspect.CraftingAspectWriteBuilders;
import org.cyclops.integratedcrafting.part.aspect.CraftingAspects;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.api.evaluate.operator.IOperator;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.part.write.IPartStateWriter;
import org.cyclops.integrateddynamics.core.block.IgnoredBlockStatus;
import org.cyclops.integrateddynamics.core.evaluate.operator.CurriedOperator;
import org.cyclops.integrateddynamics.core.evaluate.operator.Operators;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueObjectTypeRecipe;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeBoolean;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeOperator;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypes;
import org.cyclops.integrateddynamics.core.evaluate.variable.Variable;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;

import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.*;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableForValue;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.placeVariableInWriter;

public class GameTestsItemsCraft {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 2000;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestOne(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CHEST));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), Component.literal("Active aspect has errors"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.OAK_PLANKS, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 56, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.CHEST, Component.literal("Slot 1 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestOneOperator(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));

        // Add chest recipe to crafting interface
        Identifier recipeName = Identifier.fromNamespaceAndPath("minecraft", "chest");
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, recipeName));

        // Enable operator crafting aspect in crafting writer, with an operator that returns the chest recipe
        placeOperatorInWriter(helper, positions.writer(), new CurriedOperator(Operators.GENERAL_IDENTITY,
                new Variable<>(ValueTypes.OBJECT_RECIPE, ValueObjectTypeRecipe.ValueRecipe.of(createRecipeDefinition(helper.getLevel(), RecipeType.CRAFTING, recipeName)))));

        helper.succeedWhen(() -> {
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(positions.writer()).getState();
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.OPERATOR_CRAFT, "Active aspect is incorrect");
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.OPERATOR_CRAFT).isEmpty(), "Active aspect has errors");

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.OAK_PLANKS, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 56, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.CHEST, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, "Slot 1 amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestOneOperatorEmptyRecipe(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));

        // Enable operator crafting aspect in crafting writer, with an operator that returns an empty recipe
        placeOperatorInWriter(helper, positions.writer(), new CurriedOperator(Operators.GENERAL_IDENTITY,
                new Variable<>(ValueTypes.OBJECT_RECIPE, ValueObjectTypeRecipe.ValueRecipe.of(null))));

        helper.runAfterDelay(100, () -> {
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(positions.writer()).getState();
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.OPERATOR_CRAFT, "Active aspect is incorrect");
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.OPERATOR_CRAFT).isEmpty(), "Active aspect has errors");

            // Check that nothing has been crafted
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 64, "Slot 0 amount is incorrect");
            helper.assertTrue(chestIn.getItem(1).isEmpty(), "Slot 1 is not empty");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftOperatorWithInputs(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Enable operator crafting aspect in crafting writer, with an operator that still requires an input
        placeOperatorInWriter(helper, positions.writer(), Operators.GENERAL_IDENTITY);

        helper.succeedWhen(() -> {
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(positions.writer()).getState();
            helper.assertFalse(partStateWriter.getErrors(CraftingAspects.Write.OPERATOR_CRAFT).isEmpty(), "Active aspect has no errors");
        });
    }

    private static void placeOperatorInWriter(GameTestHelper helper, PartPos writerPos, IOperator operator) {
        placeVariableInWriter(helper, helper.getLevel(), writerPos, CraftingAspects.Write.OPERATOR_CRAFT,
                createVariableForValue(helper.getLevel(), ValueTypes.OPERATOR, ValueTypeOperator.ValueOperator.of(operator)));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestOneRecipeDuration(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CHEST));

        helper.succeedWhen(() -> {
            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.CHEST, "Slot 1 item is incorrect");

            // Check if the duration of the crafted recipe was measured.
            // A chest is crafted within the tick it is started in, so its measured duration is zero,
            // and the interval at which the interface starts operations is what is left of it.
            PartTypeInterfaceCrafting.State interfaceState = positions.interfaceStates().get(0);
            for (IRecipeDefinition recipe : interfaceState.getRecipes()) {
                helper.assertTrue(interfaceState.getEstimatedRecipeDuration(recipe) >= interfaceState.getUpdateInterval(),
                        "No crafting duration was measured for the crafted recipe");
            }
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestAll(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CHEST));

        // Set aspect to ignore storage contents
        setWriterAspectProperty(positions.writer(), CraftingAspects.Write.ITEMSTACK_CRAFT, CraftingAspectWriteBuilders.PROP_IGNORE_STORAGE, ValueTypeBoolean.ValueBoolean.of(true));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), Component.literal("Active aspect has errors"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.CHEST, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 1, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.CHEST, Component.literal("Slot 1 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 7, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftIronIngot(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 1));

        // Add iron ingot recipe to furnace
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.IRON_INGOT, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 1, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 0, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftIronIngotRecipeWithEmptySpaces(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 1));

        // Add iron ingot recipe with spaces to furnace
        Map<IngredientComponent<?, ?>, List<IPrototypedIngredientAlternatives<?, ?>>> recipeIn = Maps.newIdentityHashMap();
        List<IPrototypedIngredientAlternatives<?, ?>> alternatives = Lists.newArrayList();
        Map<IngredientComponent<?, ?>, List<?>> recipeOut = Maps.newIdentityHashMap();
        alternatives.add(new PrototypedIngredientAlternativesList<>(Lists.newArrayList(
                new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, ItemStack.EMPTY, ItemMatch.ITEM | ItemMatch.DATA)
        )));
        alternatives.add(new PrototypedIngredientAlternativesList<>(Lists.newArrayList(
                new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, ItemStack.EMPTY, ItemMatch.ITEM | ItemMatch.DATA)
        )));
        alternatives.add(new PrototypedIngredientAlternativesList<>(Lists.newArrayList(
                new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, ItemStack.EMPTY, ItemMatch.ITEM | ItemMatch.DATA)
        )));
        alternatives.add(new PrototypedIngredientAlternativesList<>(Lists.newArrayList(
                new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, ItemStack.EMPTY, ItemMatch.ITEM | ItemMatch.DATA)
        )));
        alternatives.add(new PrototypedIngredientAlternativesList<>(Lists.newArrayList(
                new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, new ItemStack(Items.RAW_IRON), ItemMatch.ITEM | ItemMatch.DATA)
        )));
        recipeIn.put(IngredientComponents.ITEMSTACK, alternatives);
        recipeOut.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(new ItemStack(Items.IRON_INGOT)));
        ItemStack variableRecipe = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_RECIPE, ValueObjectTypeRecipe.ValueRecipe.of(new RecipeDefinition(recipeIn, new MixedIngredients(recipeOut))));
        positions.interfaceStates().get(0).getInventoryVariables().setItem(0, variableRecipe);

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.IRON_INGOT, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 1, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 0, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestFromLogs(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_LOG, 2));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CHEST));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe 0 in crafting interface is not valid"));
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(1), Component.literal("Recipe 1 in crafting interface is not valid"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.CHEST, Component.literal("Slot 1 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 1, Component.literal("Slot 1 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 0, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestsFromMixedPlanks(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Oak planks are the first planks of the tag, but there are not enough of them for one slot
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_PLANKS, 1));
        chestIn.setItem(1, new ItemStack(Items.BIRCH_PLANKS, 64));

        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CHEST, 2));

        helper.succeedWhen(() -> {
            helper.assertValueEqual(countItems(chestIn, Items.CHEST), 2, "Chest amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.OAK_PLANKS), 1, "Oak planks amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.BIRCH_PLANKS), 48, "Birch planks amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftAudioReadersWithNoteBlocksFromStorageAndCrafted(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);
        Item audioReader = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("integrateddynamics", "part_audio_reader"));
        Item variableTransformerInput = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("integrateddynamics", "variable_transformer_input"));

        // Enough for one of the missing note blocks, the others need both their planks and redstone to be crafted
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.NOTE_BLOCK, 1));
        chestIn.setItem(1, new ItemStack(Items.OAK_PLANKS, 8));
        chestIn.setItem(2, new ItemStack(Items.REDSTONE, 1));
        chestIn.setItem(3, new ItemStack(Items.OAK_LOG, 12));
        chestIn.setItem(4, new ItemStack(Items.REDSTONE_BLOCK, 1));
        chestIn.setItem(5, new ItemStack(variableTransformerInput, 2));

        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("integrateddynamics", "crafting/part_audio_reader")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "note_block")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(2, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(3, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "redstone")));
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(audioReader, 2));

        helper.succeedWhen(() -> {
            helper.assertValueEqual(countItems(chestIn, audioReader), 2, "Audio reader amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.REDSTONE), 3, "Redstone amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.NOTE_BLOCK), 0, "Note block amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.OAK_PLANKS), 0, "Planks amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.OAK_LOG), 0, "Log amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftAudioReadersWithRedstoneSurplus(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);
        Item audioReader = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("integrateddynamics", "part_audio_reader"));
        Item variableTransformerInput = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("integrateddynamics", "variable_transformer_input"));

        // The redstone of one redstone block is enough for all missing note blocks
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.NOTE_BLOCK, 1));
        chestIn.setItem(1, new ItemStack(Items.OAK_LOG, 14));
        chestIn.setItem(2, new ItemStack(Items.REDSTONE_BLOCK, 1));
        chestIn.setItem(3, new ItemStack(variableTransformerInput, 2));

        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("integrateddynamics", "crafting/part_audio_reader")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "note_block")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(2, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(3, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "redstone")));
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(audioReader, 2));

        helper.succeedWhen(() -> {
            helper.assertValueEqual(countItems(chestIn, audioReader), 2, "Audio reader amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.REDSTONE), 2, "Redstone amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.REDSTONE_BLOCK), 0, "Redstone block amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.NOTE_BLOCK), 0, "Note block amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.OAK_PLANKS), 0, "Planks amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.OAK_LOG), 0, "Log amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftChestsFromFewPlanksOfLaterAlternative(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Birch planks are not the first planks of the tag, and most of them must be crafted
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.BIRCH_PLANKS, 1));
        chestIn.setItem(1, new ItemStack(Items.BIRCH_LOG, 4));

        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "chest")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "birch_planks")));
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CHEST, 2));

        helper.succeedWhen(() -> {
            helper.assertValueEqual(countItems(chestIn, Items.CHEST), 2, "Chest amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.BIRCH_PLANKS), 1, "Birch planks amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.BIRCH_LOG), 0, "Birch log amount is incorrect");
        });
    }

    private static int countItems(ChestBlockEntity chest, Item item) {
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(item)) {
                count += chest.getItem(slot).getCount();
            }
        }
        return count;
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftIronIngotsParallel(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 5));

        // Add iron ingot recipe to furnaces
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(2).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(3).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(4).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT, 5));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 1 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(2).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 2 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(3).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 3 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(4).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 4 is not valid"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.IRON_INGOT, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 5, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 0, Component.literal("Slot 1 amount is incorrect"));

            helper.assertBlockProperty(POS.west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().south().south().west(), AbstractFurnaceBlock.LIT, true);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftIronIngotsParallelMultipleNonBlocking(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 10));

        // Add iron ingot recipe to furnaces
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(2).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(3).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(4).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT, 10));

        // Disable blocking mode
        setCraftingInterfaceBlockingMode(positions.interfaces().get(0), false);
        setCraftingInterfaceBlockingMode(positions.interfaces().get(1), false);
        setCraftingInterfaceBlockingMode(positions.interfaces().get(2), false);
        setCraftingInterfaceBlockingMode(positions.interfaces().get(3), false);
        setCraftingInterfaceBlockingMode(positions.interfaces().get(4), false);

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 1 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(2).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 2 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(3).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 3 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(4).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface 4 is not valid"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.IRON_INGOT, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 10, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 0, Component.literal("Slot 1 amount is incorrect"));

            helper.assertBlockProperty(POS.west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().south().south().west(), AbstractFurnaceBlock.LIT, true);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftIronIngotsParallelFromDepPartial(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.CRAFTING_TABLE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        chestIn.setItem(1, new ItemStack(Items.RAW_IRON_BLOCK, 1));

        // Add iron ingot recipe to furnaces
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(2).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(3).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(4).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(5).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT, 5));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe in crafting interface 0 is not valid");
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), "Recipe in crafting interface 1 is not valid");
            helper.assertTrue(positions.interfaceStates().get(2).isRecipeSlotValid(0), "Recipe in crafting interface 2 is not valid");
            helper.assertTrue(positions.interfaceStates().get(3).isRecipeSlotValid(0), "Recipe in crafting interface 3 is not valid");
            helper.assertTrue(positions.interfaceStates().get(4).isRecipeSlotValid(0), "Recipe in crafting interface 4 is not valid");
            helper.assertTrue(positions.interfaceStates().get(5).isRecipeSlotValid(0), "Recipe in crafting interface 5 is not valid");

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.RAW_IRON, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 6, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.IRON_INGOT, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 5, "Slot 1 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getCount(), 0, "Slot 2 amount is incorrect");

            helper.assertBlockProperty(POS.west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().south().west(), AbstractFurnaceBlock.LIT, true);
            helper.assertBlockProperty(POS.south().south().south().south().west(), AbstractFurnaceBlock.LIT, true);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftDropper(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(1, new ItemStack(Items.REDSTONE_BLOCK, 2));
        chestIn.setItem(2, new ItemStack(Items.COBBLESTONE, 7));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "redstone")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "dropper")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.DROPPER));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe 0 in crafting interface 0 is not valid");
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(1), "Recipe 1 in crafting interface 0 is not valid");

            // Check if items have been crafted
            try {
                helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.DROPPER, "Slot 0 item is incorrect");
                helper.assertValueEqual(chestIn.getItem(0).getCount(), 1, "Slot 0 amount is incorrect");
            } catch (GameTestAssertException e) {
                helper.assertValueEqual(chestIn.getItem(2).getItem(), Items.DROPPER, "Slot 0 item is incorrect");
                helper.assertValueEqual(chestIn.getItem(2).getCount(), 1, "Slot 0 amount is incorrect");
            }
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftCrafterComplex(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_LOG, 1));
        chestIn.setItem(1, new ItemStack(Items.RAW_IRON, 5));
        chestIn.setItem(2, new ItemStack(Items.REDSTONE_BLOCK, 2));
        chestIn.setItem(3, new ItemStack(Items.COBBLESTONE, 7));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "crafting_table")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(2, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "redstone")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(3, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "crafter")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(4, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "dropper")));
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(2).accept(Triple.of(1, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(3).accept(Triple.of(2, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(4).accept(Triple.of(3, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));
        positions.interfaceRecipeAdders().get(5).accept(Triple.of(4, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CRAFTER));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe 0 in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(1), Component.literal("Recipe 1 in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(2), Component.literal("Recipe 2 in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(3), Component.literal("Recipe 3 in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(4), Component.literal("Recipe 4 in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), Component.literal("Recipe 0 in crafting interface 1 is not valid"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.REDSTONE, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 15, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.CRAFTER, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, "Slot 1 amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftPlanksAndExtractFromStorage(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_LOG, 64));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.OAK_PLANKS));

        // Set aspect to ignore storage contents
        setWriterAspectProperty(positions.writer(), CraftingAspects.Write.ITEMSTACK_CRAFT, CraftingAspectWriteBuilders.PROP_IGNORE_STORAGE, ValueTypeBoolean.ValueBoolean.of(true));

        // Extract all items from storage chest
        helper.setBlock(positions.chest().south(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(positions.chest().south().south(), Blocks.CHEST);
        placeItemInterface(helper, positions.chest().south(), Direction.SOUTH);
        placeItemImporter(helper, positions.chest().south(), Direction.NORTH, new ItemStack(Items.OAK_PLANKS));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check if items have been crafted
            helper.assertTrue(chestIn.getItem(0).isEmpty(), Component.literal("Slot 0 item is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftPlanksAndExtractFromStorageSameNetwork(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_LOG, 64));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.OAK_PLANKS));

        // Set aspect to ignore storage contents
        setWriterAspectProperty(positions.writer(), CraftingAspects.Write.ITEMSTACK_CRAFT, CraftingAspectWriteBuilders.PROP_IGNORE_STORAGE, ValueTypeBoolean.ValueBoolean.of(true));

        // Extract all items from the network
        helper.setBlock(positions.chest().south().west(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(positions.chest().south().west().south(), Blocks.CHEST);
        placeItemExporter(helper, positions.chest().south().west(), Direction.SOUTH, new ItemStack(Items.OAK_PLANKS));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");

            // Check if items have been crafted
            helper.assertTrue(chestIn.getItem(0).isEmpty(), "Slot 0 item is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT * 5)
    public void testItemsCraftIngotsAndExtractFromStorage(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 8));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT));

        // Set aspect to ignore storage contents
        setWriterAspectProperty(positions.writer(), CraftingAspects.Write.ITEMSTACK_CRAFT, CraftingAspectWriteBuilders.PROP_IGNORE_STORAGE, ValueTypeBoolean.ValueBoolean.of(true));

        // Extract all items from storage chest
        helper.setBlock(positions.chest().south(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(positions.chest().south().south(), Blocks.CHEST);
        placeItemInterface(helper, positions.chest().south(), Direction.SOUTH);
        placeItemImporter(helper, positions.chest().south(), Direction.NORTH, new ItemStack(Items.IRON_INGOT));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");

            // Check if items have been crafted
            helper.assertTrue(chestIn.getItem(0).isEmpty(), "Slot 0 item is incorrect, was " + chestIn.getItem(0)
                    + ", " + describeCraftingState(helper, positions.interfaceStates().get(0), POS.west()));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT * 5)
    public void testItemsCraftIngotsAndExtractFromStorageSameNetwork(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.RAW_IRON, 8));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING, Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_INGOT));

        // Set aspect to ignore storage contents
        setWriterAspectProperty(positions.writer(), CraftingAspects.Write.ITEMSTACK_CRAFT, CraftingAspectWriteBuilders.PROP_IGNORE_STORAGE, ValueTypeBoolean.ValueBoolean.of(true));

        // Extract all items from the network
        helper.setBlock(positions.chest().south().west(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(positions.chest().south().west().south(), Blocks.CHEST);
        placeItemExporter(helper, positions.chest().south().west(), Direction.SOUTH, new ItemStack(Items.IRON_INGOT));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");

            // Check if items have been crafted
            helper.assertTrue(chestIn.getItem(0).isEmpty(), "Slot 0 item is incorrect, was " + chestIn.getItem(0)
                    + ", " + describeCraftingState(helper, positions.interfaceStates().get(0), POS.west()));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftDeadBushTag(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.SHEARS, 1));
        chestIn.setItem(1, new ItemStack(Items.SPRUCE_SAPLING, 10));

        // Add dead bush to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("integratedcrafting", "special/minecraft_dead_bush")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.DEAD_BUSH));

        // Set aspect to ignore storage contents
        setWriterAspectProperty(positions.writer(), CraftingAspects.Write.ITEMSTACK_CRAFT, CraftingAspectWriteBuilders.PROP_IGNORE_STORAGE, ValueTypeBoolean.ValueBoolean.of(true));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), Component.literal("Active aspect has errors"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.DEAD_BUSH, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 10, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.SHEARS, Component.literal("Slot 1 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftDeadBushTagReusable(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.SHEARS, 1));
        chestIn.setItem(1, new ItemStack(Items.SPRUCE_SAPLING, 10));

        // Add dead bush recipe with reusable shears to crafting interface
        createDeadBushTagReusableRecipe(helper, positions);

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.DEAD_BUSH, 10));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), Component.literal("Active aspect has errors"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.DEAD_BUSH, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 10, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.SHEARS, Component.literal("Slot 1 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, Component.literal("Slot 1 amount is incorrect"));
        });
    }

    protected static void createDeadBushTagReusableRecipe(GameTestHelper helper, GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions) {
        // Add dead bush recipe with reusable shears to crafting interface
        Map<IngredientComponent<?, ?>, List<IPrototypedIngredientAlternatives<?, ?>>> recipeIn = Maps.newIdentityHashMap();
        List<IPrototypedIngredientAlternatives<?, ?>> alternatives = Lists.newArrayList();
        Map<IngredientComponent<?, ?>, List<?>> recipeOut = Maps.newIdentityHashMap();
        alternatives.add(new PrototypedIngredientAlternativesList<>(Lists.newArrayList(
                new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, new ItemStack(Items.SPRUCE_SAPLING), ItemMatch.ITEM | ItemMatch.DATA)
        )));
        alternatives.add(new PrototypedIngredientAlternativesItemStackTag(Lists.newArrayList("c:tools/shear"), ItemMatch.ITEM, 1));
        recipeIn.put(IngredientComponents.ITEMSTACK, alternatives);
        Map<IngredientComponent<?, ?>, List<Boolean>> inputsReusable = Maps.newIdentityHashMap();
        inputsReusable.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(false, true));
        recipeOut.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(new ItemStack(Items.DEAD_BUSH)));
        ItemStack variableRecipe = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_RECIPE, ValueObjectTypeRecipe.ValueRecipe.of(new RecipeDefinition(recipeIn, inputsReusable, new MixedIngredients(recipeOut))));
        positions.interfaceStates().get(0).getInventoryVariables().setItem(0, variableRecipe);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftDeadBushTagReusableAsDependency(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE, Blocks.CRAFTING_TABLE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.SHEARS, 1));
        chestIn.setItem(1, new ItemStack(Items.SHEARS, 1));
        chestIn.setItem(2, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(3, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(4, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(5, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(6, new ItemStack(Items.SPRUCE_SAPLING, 64));

        // Add dead bush recipe with reusable shears to crafting interface
        createDeadBushTagReusableRecipe(helper, positions);

        // Add dead bush to gold recipe
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("integratedcrafting", "special/dead_bush_to_gold")));

        // Speed up crafting interfaces, to craft once every tick
        GameTestHelpersIntegratedCrafting.setCraftingInterfaceUpdateInterval(positions.interfaces().get(0), 1);
        GameTestHelpersIntegratedCrafting.setCraftingInterfaceUpdateInterval(positions.interfaces().get(1), 1);

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.GOLD_INGOT, 64 * 5));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), Component.literal("Recipe in crafting interface is not valid"));

            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), Component.literal("Active aspect has errors"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.GOLD_INGOT, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 64, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.GOLD_INGOT, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 64, "Slot 1 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getItem(), Items.GOLD_INGOT, "Slot 2 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getCount(), 64, "Slot 2 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(3).getItem(), Items.GOLD_INGOT, "Slot 3 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(3).getCount(), 64, "Slot 3 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(4).getItem(), Items.GOLD_INGOT, "Slot 4 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(4).getCount(), 64, "Slot 4 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(5).getItem(), Items.SHEARS, "Slot 5 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(5).getCount(), 1, "Slot 5 amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftDeadBushTagReusableAsDependencyCraft(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE, Blocks.CRAFTING_TABLE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.SHEARS, 1));
        chestIn.setItem(1, new ItemStack(Items.IRON_INGOT, 2));
        chestIn.setItem(2, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(3, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(4, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(5, new ItemStack(Items.SPRUCE_SAPLING, 64));
        chestIn.setItem(6, new ItemStack(Items.SPRUCE_SAPLING, 64));

        // Add dead bush recipe with reusable shears to crafting interface
        createDeadBushTagReusableRecipe(helper, positions);

        // Add dead bush to gold recipe
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("integratedcrafting", "special/dead_bush_to_gold")));
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "shears")));

        // Speed up crafting interfaces, to craft once every tick
        GameTestHelpersIntegratedCrafting.setCraftingInterfaceUpdateInterval(positions.interfaces().get(0), 1);
        GameTestHelpersIntegratedCrafting.setCraftingInterfaceUpdateInterval(positions.interfaces().get(1), 1);

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.GOLD_INGOT, 64 * 5));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");

            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), "Importer is deactivated");
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    "Block status is incorrect"
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, "Active aspect is incorrect");
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), "Active aspect has errors");

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.GOLD_INGOT, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 64, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.GOLD_INGOT, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 64, "Slot 1 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getItem(), Items.GOLD_INGOT, "Slot 2 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getCount(), 64, "Slot 2 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(3).getItem(), Items.GOLD_INGOT, "Slot 3 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(3).getCount(), 64, "Slot 3 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(4).getItem(), Items.GOLD_INGOT, "Slot 4 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(4).getCount(), 64, "Slot 4 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(5).getItem(), Items.SHEARS, "Slot 5 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(5).getCount(), 1, "Slot 5 amount is incorrect");
        });
    }

    // Reproduces https://github.com/CyclopsMC/IntegratedCrafting/issues/182
    // When a job with a reusable ingredient (shears) has a dependency (craft shears from iron ingots),
    // the reusable ingredient should be extracted lazily after the dependency finishes.
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftDeadBushTagReusableNeedsCrafting(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE, Blocks.CRAFTING_TABLE);

        // Insert items in interface chest: no shears, but iron ingots to craft them
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        chestIn.setItem(1, new ItemStack(Items.SPRUCE_SAPLING, 10));

        // Add dead bush recipe with reusable shears to crafting interface 0
        createDeadBushTagReusableRecipe(helper, positions);

        // Add shears recipe to crafting interface 1
        positions.interfaceRecipeAdders().get(1).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "shears")));

        // Speed up crafting interfaces, to craft once every tick
        GameTestHelpersIntegratedCrafting.setCraftingInterfaceUpdateInterval(positions.interfaces().get(0), 1);
        GameTestHelpersIntegratedCrafting.setCraftingInterfaceUpdateInterval(positions.interfaces().get(1), 1);

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.DEAD_BUSH, 10));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");
            helper.assertTrue(positions.interfaceStates().get(1).isRecipeSlotValid(0), "Recipe in crafting interface is not valid");

            // Check if items have been crafted: 10 dead bushes and 1 shears (returned from reusable use)
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.DEAD_BUSH, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 10, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.SHEARS, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, "Slot 1 amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftCraftingTablesWithExistingPlank(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.CRAFTING_TABLE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        chestIn.setItem(1, new ItemStack(Items.OAK_PLANKS, 1));

        // Add chest recipe to crafting interface
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "oak_planks")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(1, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "crafting_table")));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.CRAFTING_TABLE, 2));

        helper.succeedWhen(() -> {
            // Check crafting interface state
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(0), Component.literal("Recipe 0 in crafting interface 0 is not valid"));
            helper.assertTrue(positions.interfaceStates().get(0).isRecipeSlotValid(1), Component.literal("Recipe 1 in crafting interface 0 is not valid"));

            // Check if items have been crafted
            // Try-catch block checks for two acceptable variants
            try {
                helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.OAK_PLANKS, "Slot 0 item is incorrect");
                helper.assertValueEqual(chestIn.getItem(0).getCount(), 1, "Slot 0 amount is incorrect");
                helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.CRAFTING_TABLE, "Slot 1 item is incorrect");
                helper.assertValueEqual(chestIn.getItem(1).getCount(), 2, "Slot 1 amount is incorrect");
            } catch (GameTestAssertException e) {
                helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.CRAFTING_TABLE, Component.literal("Slot 0 item is incorrect"));
                helper.assertValueEqual(chestIn.getItem(0).getCount(), 2, Component.literal("Slot 0 amount is incorrect"));
                helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.OAK_PLANKS, Component.literal("Slot 1 item is incorrect"));
                helper.assertValueEqual(chestIn.getItem(1).getCount(), 1, Component.literal("Slot 1 amount is incorrect"));
            }
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftAttunedIronShovel(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCraftingAttuned.State> positions = createBasicNetwork(helper, POS, true, Blocks.CRAFTING_TABLE, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.IRON_ORE, 64));
        chestIn.setItem(1, new ItemStack(Items.OAK_LOG, 64));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_SHOVEL));

        helper.succeedWhen(() -> {
            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), Component.literal("Active aspect has errors"));

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.IRON_ORE, Component.literal("Slot 0 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 63, Component.literal("Slot 0 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.OAK_LOG, Component.literal("Slot 1 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 63, Component.literal("Slot 1 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(2).getItem(), Items.OAK_PLANKS, Component.literal("Slot 2 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(2).getCount(), 2, Component.literal("Slot 2 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(3).getItem(), Items.STICK, Component.literal("Slot 3 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(3).getCount(), 2, Component.literal("Slot 3 amount is incorrect"));
            helper.assertValueEqual(chestIn.getItem(4).getItem(), Items.IRON_SHOVEL, Component.literal("Slot 4 item is incorrect"));
            helper.assertValueEqual(chestIn.getItem(4).getCount(), 1, Component.literal("Slot 4 amount is incorrect"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftAttunedIronShovelCancel(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCraftingAttuned.State> positions = createBasicNetwork(helper, POS, true, Blocks.CRAFTING_TABLE, Blocks.FURNACE);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.IRON_ORE, 64));
        chestIn.setItem(1, new ItemStack(Items.OAK_LOG, 64));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.IRON_SHOVEL));

        helper.runAfterDelay(10, () -> {
            CraftingHelpers.getCraftingNetwork(NetworkHelpers.getNetworkChecked(positions.writer()))
                    .ifPresent(network -> {
                        PartHelpers.removePart(helper.getLevel(), positions.writer().getPos().getBlockPos(), positions.writer().getSide(), null, false, false, false);

                        Iterator<CraftingJob> it = network.getCraftingJobs(0);
                        while (it.hasNext()) {
                            network.cancelCraftingJob(0, it.next().getId());
                        }
                    });
        });

        helper.succeedWhen(() -> {
            // We don't check the writer state, as it has been removed

            // Check if items have been crafted
            helper.assertValueEqual(chestIn.getItem(0).getItem(), Items.IRON_ORE, "Slot 0 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(0).getCount(), 63, "Slot 0 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getItem(), Items.OAK_LOG, "Slot 1 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(1).getCount(), 63, "Slot 1 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getItem(), Items.OAK_PLANKS, "Slot 2 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(2).getCount(), 2, "Slot 2 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(3).getItem(), Items.STICK, "Slot 3 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(3).getCount(), 4, "Slot 3 amount is incorrect");
            helper.assertValueEqual(chestIn.getItem(4).getItem(), Items.IRON_INGOT, "Slot 4 item is incorrect");
            helper.assertValueEqual(chestIn.getItem(4).getCount(), 1, "Slot 4 amount is incorrect");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftOrangeWoolSkippingRecursiveAlternative(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS);

        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.DYE.orange()));
        chestIn.setItem(1, new ItemStack(Items.STRING, 4));

        // Blue wool comes first, but it can only be crafted via the lapis <-> lapis block cycle
        PartTypeInterfaceCrafting.State interfaceState = positions.interfaceStates().get(0);
        interfaceState.getInventoryVariables().setItem(0, createVariableForRecipeWithAlternatives(helper, Lists.newArrayList(
                Lists.newArrayList(new ItemStack(Items.DYE.orange())),
                Lists.newArrayList(new ItemStack(Items.WOOL.blue()), new ItemStack(Items.WOOL.white()))
        ), new ItemStack(Items.WOOL.orange())));
        interfaceState.getInventoryVariables().setItem(1, createVariableForRecipeWithAlternatives(helper, Lists.newArrayList(
                Lists.newArrayList(new ItemStack(Items.DYE.blue())),
                Lists.newArrayList(new ItemStack(Items.WOOL.white()))
        ), new ItemStack(Items.WOOL.blue())));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(2, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "blue_dye")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(3, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "lapis_lazuli")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(4, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "lapis_block")));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(5, RecipeType.CRAFTING, Identifier.fromNamespaceAndPath("minecraft", "white_wool_from_string")));

        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.WOOL.orange()));

        helper.succeedWhen(() -> {
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(positions.writer()).getState();
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), "Active aspect has errors");

            helper.assertValueEqual(countItems(chestIn, Items.WOOL.orange()), 1, "Orange wool amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.DYE.orange()), 0, "Orange dye amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.STRING), 0, "String amount is incorrect");
            helper.assertValueEqual(countItems(chestIn, Items.WOOL.white()), 0, "White wool amount is incorrect");
        });
    }

    private static ItemStack createVariableForRecipeWithAlternatives(GameTestHelper helper, List<List<ItemStack>> inputs, ItemStack output) {
        List<IPrototypedIngredientAlternatives<?, ?>> alternatives = Lists.newArrayList();
        for (List<ItemStack> input : inputs) {
            List<IPrototypedIngredient<ItemStack, Integer>> prototypes = Lists.newArrayList();
            for (ItemStack itemStack : input) {
                prototypes.add(new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, itemStack, ItemMatch.ITEM | ItemMatch.DATA));
            }
            alternatives.add(new PrototypedIngredientAlternativesList<>(prototypes));
        }
        Map<IngredientComponent<?, ?>, List<IPrototypedIngredientAlternatives<?, ?>>> recipeIn = Maps.newIdentityHashMap();
        recipeIn.put(IngredientComponents.ITEMSTACK, alternatives);
        Map<IngredientComponent<?, ?>, List<?>> recipeOut = Maps.newIdentityHashMap();
        recipeOut.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(output));
        return createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_RECIPE, ValueObjectTypeRecipe.ValueRecipe.of(new RecipeDefinition(recipeIn, new MixedIngredients(recipeOut))));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsCraftFencesDoorsConcurrent(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, true);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.OAK_LOG, 64));

        // Enable crafting aspect in crafting writer
        enableRecipeInWriter(helper, positions.writer(), new ItemStack(Items.OAK_FENCE, 32));

        // After a few ticks, start crafting 32 doors
        helper.runAfterDelay(10, () -> {
            PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.SOUTH, PartTypes.CRAFTING_WRITER, new ItemStack(PartTypes.CRAFTING_WRITER.getItem()));
            enableRecipeInWriter(helper, PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.SOUTH), new ItemStack(Items.OAK_DOOR, 32));
        });

        helper.succeedWhen(() -> {
            // Check crafting writer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), "Importer is deactivated");
            helper.assertValueEqual(
                    PartTypes.CRAFTING_WRITER.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH)), Direction.NORTH).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    "Block status is incorrect"
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), CraftingAspects.Write.ITEMSTACK_CRAFT, "Active aspect is incorrect");
            helper.assertTrue(partStateWriter.getErrors(CraftingAspects.Write.ITEMSTACK_CRAFT).isEmpty(), "Active aspect has errors");

            // Check if items have been crafted
            chestContains(helper, chestIn, new ItemStack(Items.OAK_DOOR, 33));
            chestContains(helper, chestIn, new ItemStack(Items.OAK_FENCE, 33));
            // The item counts below can vary a bit due to concurrency reasons (e.g. fewer logs and more sticks), which doesn't matter as only the number of selected crafts matters)
//            chestContains(helper, chestIn, new ItemStack(Items.OAK_LOG, 33));
//            chestContains(helper, chestIn, new ItemStack(Items.OAK_PLANKS, 2));
//            chestContains(helper, chestIn, new ItemStack(Items.STICK, 2));
        });
    }

}
