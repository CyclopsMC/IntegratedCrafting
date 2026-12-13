package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Maps;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.apache.commons.lang3.tuple.Triple;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IRecipeDefinition;
import org.cyclops.commoncapabilities.api.capability.recipehandler.RecipeDefinition;
import org.cyclops.commoncapabilities.api.ingredient.IPrototypedIngredient;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.IngredientInstanceWrapper;
import org.cyclops.commoncapabilities.api.ingredient.MixedIngredients;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.api.crafting.CraftingJobStatus;
import org.cyclops.integratedcrafting.api.network.ICraftingNetwork;
import org.cyclops.integratedcrafting.core.CraftingHelpers;
import org.cyclops.integratedcrafting.core.CraftingJobHandler;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCrafting;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetwork;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createBasicNetwork;

/**
 * Tests for persisting the crafting jobs of crafting interfaces.
 *
 * @author rubensworks
 */
public class GameTestsCraftingJobPersistence {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 600;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    /**
     * Processing and pending jobs of an interface must survive a save and load of its state.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testCraftingJobsArePersisted(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions =
                createBasicNetwork(helper, POS, Blocks.FURNACE);
        ChestBlockEntity chest = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        positions.interfaceRecipeAdders().get(0).accept(Triple.of(0, RecipeType.SMELTING,
                Identifier.fromNamespaceAndPath("minecraft", "iron_ingot_from_smelting_raw_iron")));

        PartTypeInterfaceCrafting.State interfaceState = positions.interfaceStates().get(0);
        CraftingJob[] jobs = new CraftingJob[2];

        helper.runAfterDelay(5, () -> {
            INetwork network = getNetwork(positions);
            for (int i = 0; i < jobs.length; i++) {
                jobs[i] = CraftingHelpers.calculateAndScheduleCraftingJob(network, IPositionedAddonsNetwork.DEFAULT_CHANNEL,
                        IngredientComponents.ITEMSTACK, new ItemStack(Items.IRON_INGOT), ItemMatch.ITEM, false, false,
                        CraftingHelpers.getGlobalCraftingJobIdentifier(), null);
                helper.assertTrue(jobs[i] != null, "Crafting job " + i + " could not be scheduled");
            }
        });

        helper.onEachTick(() -> {
            if (jobs[1] == null) {
                return;
            }
            ICraftingNetwork craftingNetwork = CraftingHelpers.getCraftingNetworkChecked(getNetwork(positions));
            CraftingJobStatus status0 = interfaceState.getCraftingJobStatus(craftingNetwork, jobs[0].getChannel(), jobs[0].getId());
            CraftingJobStatus status1 = interfaceState.getCraftingJobStatus(craftingNetwork, jobs[1].getChannel(), jobs[1].getId());
            // Persist once one job is processing while the other one is pending
            CraftingJob processingJob;
            if (status0 == CraftingJobStatus.PROCESSING && status1 == CraftingJobStatus.PENDING_INTERFACE) {
                processingJob = jobs[0];
            } else if (status1 == CraftingJobStatus.PROCESSING && status0 == CraftingJobStatus.PENDING_INTERFACE) {
                processingJob = jobs[1];
            } else {
                return;
            }

            PartTypeInterfaceCrafting.State loadedState = new PartTypeInterfaceCrafting.State();
            loadedState.deserialize(TagValueInput.create(ProblemReporter.DISCARDING,
                    helper.getLevel().registryAccess(), serialize(helper, interfaceState)));

            CraftingJobHandler handler = interfaceState.getCraftingJobHandler();
            CraftingJobHandler loadedHandler = loadedState.getCraftingJobHandler();
            assertJobsEqual(helper, "processing", handler.getProcessingCraftingJobs(), loadedHandler.getProcessingCraftingJobs());
            assertJobsEqual(helper, "pending", handler.getPendingCraftingJobs(), loadedHandler.getPendingCraftingJobs());
            helper.assertValueEqual(normalize(loadedHandler.getProcessingCraftingJobsPendingIngredients().get(processingJob.getId())),
                    normalize(handler.getProcessingCraftingJobsPendingIngredients().get(processingJob.getId())),
                    "Pending ingredients of the processing job");
            helper.assertValueEqual(loadedState.getCraftingJobEntryStartTick(processingJob.getId()),
                    interfaceState.getCraftingJobEntryStartTick(processingJob.getId()),
                    "Start tick of the processing job");
            helper.succeed();
        });
    }

    /**
     * Finished jobs, running amounts of non-blocking jobs and buffered outputs must survive a save and load.
     */
    @GameTest(template = TEMPLATE_EMPTY)
    public void testFinishedAndNonBlockingCraftingJobsArePersisted(GameTestHelper helper) {
        PartTypeInterfaceCrafting.State state = new PartTypeInterfaceCrafting.State();
        CraftingJobHandler handler = state.getCraftingJobHandler();
        handler.setBlockingJobsMode(false);
        CraftingJob pendingJob = createJob(1);
        CraftingJob finishedJob = createJob(2);
        handler.scheduleCraftingJob(pendingJob);
        handler.scheduleCraftingJob(finishedJob);
        handler.onCraftingJobFinished(finishedJob);
        state.getInventoryOutputBuffer().add(new IngredientInstanceWrapper<>(IngredientComponents.ITEMSTACK, new ItemStack(Items.IRON_INGOT, 3)));

        CompoundTag tag = serialize(helper, state);
        PartTypeInterfaceCrafting.State loadedState = new PartTypeInterfaceCrafting.State();
        loadedState.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));

        CraftingJobHandler loadedHandler = loadedState.getCraftingJobHandler();
        helper.assertFalse(loadedHandler.isBlockingJobsMode(), "The non-blocking mode was not persisted");
        assertJobsEqual(helper, "pending", handler.getPendingCraftingJobs(), loadedHandler.getPendingCraftingJobs());
        helper.assertTrue(loadedHandler.getAllCraftingJobs().containsKey(finishedJob.getId()), "The finished job was not persisted");
        helper.assertValueEqual(loadedState.getInventoryOutputBuffer().size(), 1, "Number of buffered outputs");
        // Saving again must give the same data, which also covers the running amounts of non-blocking jobs
        helper.assertValueEqual(serialize(helper, loadedState), tag, "Re-saved state");
        helper.succeed();
    }

    protected static CraftingJob createJob(int id) {
        IRecipeDefinition recipe = new RecipeDefinition(Maps.newIdentityHashMap(),
                new MixedIngredients(Maps.newIdentityHashMap()));
        return new CraftingJob(id, IPositionedAddonsNetwork.DEFAULT_CHANNEL, recipe, 2, new MixedIngredients(Maps.newIdentityHashMap()));
    }

    protected static CompoundTag serialize(GameTestHelper helper, PartTypeInterfaceCrafting.State state) {
        TagValueOutput valueOutput = TagValueOutput.createWithContext(ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess());
        state.serialize(valueOutput);
        return valueOutput.buildResult();
    }

    protected static void assertJobsEqual(GameTestHelper helper, String type, Collection<CraftingJob> expected,
                                          Collection<CraftingJob> actual) {
        helper.assertValueEqual(actual.size(), expected.size(), "Number of " + type + " jobs");
        helper.assertTrue(!expected.isEmpty(), "There must be " + type + " jobs");
        for (CraftingJob job : expected) {
            CraftingJob loaded = actual.stream().filter(j -> j.getId() == job.getId()).findFirst().orElse(null);
            helper.assertTrue(loaded != null, "The " + type + " job " + job.getId() + " was not persisted");
            helper.assertValueEqual(loaded.getChannel(), job.getChannel(), "Channel of " + type + " job");
            helper.assertValueEqual(loaded.getRecipe(), job.getRecipe(), "Recipe of " + type + " job");
            helper.assertValueEqual(loaded.getAmount(), job.getAmount(), "Amount of " + type + " job");
            helper.assertValueEqual(loaded.getAmountTotal(), job.getAmountTotal(), "Total amount of " + type + " job");
            helper.assertValueEqual(loaded.getStartTick(), job.getStartTick(), "Start tick of " + type + " job");
            helper.assertValueEqual(loaded.getDependencyCraftingJobs(), job.getDependencyCraftingJobs(), "Dependencies of " + type + " job");
            helper.assertValueEqual(loaded.getDependentCraftingJobs(), job.getDependentCraftingJobs(), "Dependents of " + type + " job");
        }
    }

    // Pending ingredients are stored in identity maps, which compare their values by reference
    protected static List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>> normalize(
            List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>> entries) {
        return entries.stream().<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>>map(HashMap::new).toList();
    }

    protected static INetwork getNetwork(GameTestHelpersIntegratedCrafting.INetworkPositions<?> positions) {
        return NetworkHelpers.getNetworkChecked(positions.writer().getPos().getLevel(true),
                positions.writer().getPos().getBlockPos(), positions.writer().getSide());
    }
}
