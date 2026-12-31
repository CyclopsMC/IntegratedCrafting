package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Iterables;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.tuple.Triple;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.api.crafting.CraftingJobDependencyGraph;
import org.cyclops.integratedcrafting.api.crafting.RecursiveCraftingRecipeException;
import org.cyclops.integratedcrafting.api.crafting.UnavailableCraftingInterfacesException;
import org.cyclops.integratedcrafting.api.crafting.UnknownCraftingRecipeException;
import org.cyclops.integratedcrafting.core.CraftingHelpers;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCrafting;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetwork;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;

import java.util.List;
import java.util.function.Consumer;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createBasicNetwork;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.describeContainer;

/**
 * Tests for crafting jobs of a single request that require the same ingredient.
 *
 * @author rubensworks
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public class GameTestsItemsCraftSharedIngredients {

    public static final String TEMPLATE_EMPTY = "empty10";
    public static final int TIMEOUT = 2000;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSharedWithDependencyRootFirst(GameTestHelper helper) {
        testCraftBarrel(helper, 1, 1, List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_SLAB, 4)), true, Blocks.CRAFTING_TABLE);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSharedWithDependencyRootLast(GameTestHelper helper) {
        testCraftBarrel(helper, 1, 1, List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_SLAB, 4)), false, Blocks.CRAFTING_TABLE);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSharedWithDependencyDistributedRootFirst(GameTestHelper helper) {
        testCraftBarrel(helper, 4, 2, List.of(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.OAK_SLAB, 4)), true, Blocks.CRAFTING_TABLE, Blocks.CRAFTING_TABLE);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSharedWithDependencyDistributedRootLast(GameTestHelper helper) {
        testCraftBarrel(helper, 4, 2, List.of(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.OAK_SLAB, 4)), false, Blocks.CRAFTING_TABLE, Blocks.CRAFTING_TABLE);
    }

    /**
     * The bookshelf job is planned to use surplus planks from the dependency of the slab job,
     * even though the bookshelf job itself does not depend on it.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSurplusOfUnrelatedJob(GameTestHelper helper) {
        testCraft(helper, new ItemStack(Items.LECTERN), List.of("oak_planks", "oak_slab", "bookshelf", "lectern"),
                List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_LOG, 2), new ItemStack(Items.BOOK, 3)),
                List.of(new ItemStack(Items.OAK_SLAB, 2)), true, root -> {}, Blocks.CRAFTING_TABLE);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSurplusOfDependencyForRootRootFirst(GameTestHelper helper) {
        testCraftBarrelWithSurplus(helper, true);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testSurplusOfDependencyForRootRootLast(GameTestHelper helper) {
        testCraftBarrelWithSurplus(helper, false);
    }

    /**
     * Storage has 5 of the 6 planks for the barrel, and the log is only enough if the missing plank
     * is taken from the surplus planks that are crafted for the slab dependency.
     */
    protected void testCraftBarrelWithSurplus(GameTestHelper helper, boolean rootFirst) {
        testCraft(helper, new ItemStack(Items.BARREL), List.of("oak_planks", "oak_slab", "barrel"),
                List.of(new ItemStack(Items.OAK_PLANKS, 5), new ItemStack(Items.OAK_LOG)),
                List.of(new ItemStack(Items.OAK_SLAB, 4)), rootFirst, root -> {}, Blocks.CRAFTING_TABLE);
    }

    /**
     * The barrel job uses all planks from storage, so planks for its slab dependency have to be crafted.
     */
    protected void testCraftBarrel(GameTestHelper helper, int amount, int logs, List<ItemStack> leftovers, boolean rootFirst, Block... crafters) {
        testCraft(helper, new ItemStack(Items.BARREL, amount), List.of("oak_planks", "oak_slab", "barrel"),
                List.of(new ItemStack(Items.OAK_PLANKS, 6 * amount), new ItemStack(Items.OAK_LOG, logs)), leftovers, rootFirst,
                root -> helper.assertValueEqual(root.getMissingIngredientQuantity(IngredientComponents.ITEMSTACK, new ItemStack(Items.OAK_PLANKS)), 0L,
                        "Planks that are missing for the barrel"), crafters);
    }

    protected void testCraft(GameTestHelper helper, ItemStack output, List<String> recipes, List<ItemStack> storage,
                             List<ItemStack> leftovers, boolean rootFirst, Consumer<CraftingJob> onScheduled, Block... crafters) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, crafters);
        ChestBlockEntity chest = helper.getBlockEntity(POS.east());
        for (int i = 0; i < storage.size(); i++) {
            chest.setItem(i, storage.get(i));
        }
        positions.interfaceRecipeAdders().forEach(recipeAdder -> {
            for (int i = 0; i < recipes.size(); i++) {
                recipeAdder.accept(Triple.of(i, RecipeType.CRAFTING, ResourceLocation.withDefaultNamespace(recipes.get(i))));
            }
        });

        helper.runAfterDelay(5, () -> {
            INetwork network = NetworkHelpers.getNetworkChecked(positions.writer().getPos().getLevel(true),
                    positions.writer().getPos().getBlockPos(), positions.writer().getSide());
            try {
                Pair<CraftingJob, CraftingJobDependencyGraph> calculated = calculateCraftingJobs(network, output, rootFirst);
                CraftingHelpers.scheduleCraftingJobs(CraftingHelpers.getCraftingNetworkChecked(network),
                        CraftingHelpers.getNetworkStorageGetter(network, IPositionedAddonsNetwork.DEFAULT_CHANNEL, false),
                        calculated.getRight(), true, null, false);
                onScheduled.accept(calculated.getLeft());
            } catch (UnknownCraftingRecipeException | RecursiveCraftingRecipeException | UnavailableCraftingInterfacesException e) {
                throw new IllegalStateException(e);
            }

            helper.succeedWhen(() -> {
                for (PartTypeInterfaceCrafting.State interfaceState : positions.interfaceStates()) {
                    helper.assertTrue(interfaceState.getCraftingJobHandler().getAllCraftingJobs().isEmpty(),
                            "Crafting jobs are still running, storage: " + describeContainer(chest));
                }
                int expectedCount = output.getCount();
                helper.assertValueEqual(chest.countItem(output.getItem()), output.getCount(), "Output amount is incorrect");
                for (ItemStack leftover : leftovers) {
                    helper.assertValueEqual(chest.countItem(leftover.getItem()), leftover.getCount(), "Leftover amount is incorrect");
                    expectedCount += leftover.getCount();
                }
                int count = 0;
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    count += chest.getItem(i).getCount();
                }
                helper.assertValueEqual(count, expectedCount, "Total amount in storage is incorrect");
            });
        });
    }

    /**
     * Calculate crafting jobs with ids for which the graph iterates over the root job either first or last.
     */
    protected Pair<CraftingJob, CraftingJobDependencyGraph> calculateCraftingJobs(INetwork network, ItemStack output, boolean rootFirst)
            throws UnknownCraftingRecipeException, RecursiveCraftingRecipeException {
        for (int attempt = 0; attempt < 1000; attempt++) {
            CraftingJobDependencyGraph graph = new CraftingJobDependencyGraph();
            CraftingJob root = CraftingHelpers.calculateCraftingJobs(network, IPositionedAddonsNetwork.DEFAULT_CHANNEL,
                    IngredientComponents.ITEMSTACK, output, ItemMatch.ITEM, true,
                    CraftingHelpers.getGlobalCraftingJobIdentifier(), graph, false);
            if (root == (rootFirst ? Iterables.getFirst(graph.getCraftingJobs(), null) : Iterables.getLast(graph.getCraftingJobs()))) {
                return Pair.of(root, graph);
            }
        }
        throw new IllegalStateException("Could not find crafting job ids for the requested order");
    }

}
