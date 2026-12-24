package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.cyclopscore.gametest.MethodGameTestInstance;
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
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueObjectTypeRecipe;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypes;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createBasicNetwork;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.describeContainer;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.describeCraftingState;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableForValue;

/**
 * Fuzz testing game tests that craft random items, using recipes that share ingredients,
 * with other crafts of these recipes that are requested while the first one may still be running.
 * They verify that all crafting jobs finish, and that no items are lost or duplicated.
 *
 * The number of tests is determined by the FUZZING_ITERATIONS environment variable, which is 0 by default.
 * All tests use the same seed if the FUZZING_SEED environment variable is set.
 * As the result of a seed can differ between game starts, reproducing a failure may require multiple runs with its seed.
 *
 * @author rubensworks
 */
public class GameTestsFuzzing {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 1000;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);
    public static final int MAX_REQUEST_DELAY = 10;

    public static void registerTests(RegisterGameTestsEvent event) {
        int iterations = Integer.parseInt(System.getenv().getOrDefault("FUZZING_ITERATIONS", "0"));
        if (iterations > 0) {
            Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(Reference.MOD_ID, "fuzzing"));
            for (int i = 0; i < iterations; i++) {
                event.registerTest(Identifier.fromNamespaceAndPath(Reference.MOD_ID, "fuzzing_" + i), new MethodGameTestInstance(
                        new TestData<>(environment, Identifier.parse(TEMPLATE_EMPTY), TIMEOUT, 1, true, Rotation.NONE),
                        Reference.MOD_ID, GameTestsFuzzing.class.getName(), "testFuzzedCraft"));
            }
        }
    }

    public void testFuzzedCraft(GameTestHelper helper) {
        String fixedSeed = System.getenv("FUZZING_SEED");
        long seed = fixedSeed == null ? new Random().nextLong() : Long.parseLong(fixedSeed);
        Random random = new Random(seed);

        RecipeFuzzer fuzzer = new RecipeFuzzer(helper.getLevel(), random, 27);
        List<ItemStack> requests = fuzzer.getRequests();

        // Create at least one crafting interface for each type of recipe
        List<RecipeType<?>> interfaceTypes = fuzzer.getRecipes().stream().map(RecipeFuzzer.FuzzRecipe::type).distinct().collect(Collectors.toList());
        for (int i = random.nextInt(3); i > 0; i--) {
            interfaceTypes.add(interfaceTypes.get(random.nextInt(interfaceTypes.size())));
        }
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS,
                interfaceTypes.stream().map(RecipeFuzzer.CRAFTERS::get).toArray(Block[]::new));

        ChestBlockEntity chest = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        List<ItemStack> storage = fuzzer.getStorage();
        for (int slot = 0; slot < storage.size(); slot++) {
            chest.setItem(slot, storage.get(slot));
        }

        // Add each recipe to at least one crafting interface
        List<List<Identifier>> interfaceRecipes = interfaceTypes.stream().<List<Identifier>>map(type -> Lists.newArrayList()).toList();
        for (RecipeFuzzer.FuzzRecipe recipe : fuzzer.getRecipes()) {
            List<Integer> candidates = IntStream.range(0, interfaceTypes.size()).filter(i -> interfaceTypes.get(i) == recipe.type()).boxed().toList();
            int required = candidates.get(random.nextInt(candidates.size()));
            for (int i : candidates) {
                if (i == required || random.nextBoolean()) {
                    positions.interfaceStates().get(i).getInventoryVariables().setItem(interfaceRecipes.get(i).size(),
                            createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_RECIPE, ValueObjectTypeRecipe.ValueRecipe.of(recipe.definition())));
                    interfaceRecipes.get(i).add(recipe.id());
                }
            }
        }
        List<Boolean> blockingModes = positions.interfaceStates().stream().map(state -> random.nextBoolean()).toList();
        for (int i = 0; i < blockingModes.size(); i++) {
            positions.interfaceStates().get(i).getCraftingJobHandler().setBlockingJobsMode(blockingModes.get(i));
        }
        List<Integer> requestTicks = IntStream.range(0, requests.size()).map(i -> i == 0 ? 5 : 5 + random.nextInt(MAX_REQUEST_DELAY + 1)).boxed().toList();
        String description = "[Fuzzing] seed=" + seed + " requests=" + IntStream.range(0, requests.size()).mapToObj(i -> requests.get(i) + "@" + requestTicks.get(i)).toList()
                + " storage=" + describeContainer(chest) + " recipes=" + interfaceRecipes + " blocking=" + blockingModes + ": ";

        Map<Item, Integer> expected = getContents(chest);
        AtomicInteger requested = new AtomicInteger();
        // Delayed runnables of the same tick run in a random order, so these requests are made by a single one
        Map<Integer, List<ItemStack>> requestsByTick = new TreeMap<>();
        for (int i = 0; i < requests.size(); i++) {
            requestsByTick.computeIfAbsent(requestTicks.get(i), tick -> Lists.newArrayList()).add(requests.get(i));
        }
        requestsByTick.forEach((tick, tickRequests) -> helper.runAfterDelay(tick, () -> {
            for (ItemStack request : tickRequests) {
                requestCraft(helper, positions, fuzzer, request, expected, description);
                requested.incrementAndGet();
            }
        }));

        helper.succeedWhen(() -> {
            helper.assertValueEqual(requested.get(), requests.size(), description + "Requested crafts");
            if (positions.interfaceStates().stream().anyMatch(state -> !state.getCraftingJobHandler().getAllCraftingJobs().isEmpty())) {
                StringBuilder state = new StringBuilder("Crafting jobs did not finish, storage=").append(describeContainer(chest));
                for (int i = 0; i < interfaceTypes.size(); i++) {
                    state.append(' ').append(describeCraftingState(helper, positions.interfaceStates().get(i), POS.west().south(i)));
                }
                helper.fail(description + state);
            }
            helper.assertValueEqual(getContents(chest), expected, description + "Contents");
        });
    }

    /**
     * Plan and schedule the crafting jobs for the given request, and apply them to the expected storage contents.
     */
    private static void requestCraft(GameTestHelper helper, GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions,
                                     RecipeFuzzer fuzzer, ItemStack request, Map<Item, Integer> expected, String description) {
        INetwork network = NetworkHelpers.getNetworkChecked(positions.writer().getPos().getLevel(true),
                positions.writer().getPos().getBlockPos(), positions.writer().getSide());
        CraftingJobDependencyGraph graph = new CraftingJobDependencyGraph();
        try {
            CraftingHelpers.calculateCraftingJobs(network, IPositionedAddonsNetwork.DEFAULT_CHANNEL, IngredientComponents.ITEMSTACK,
                    request, ItemMatch.ITEM, true, CraftingHelpers.getGlobalCraftingJobIdentifier(), graph, false);
            Map<Item, Integer> planned = Maps.newHashMap();
            for (CraftingJob craftingJob : graph.getCraftingJobs()) {
                applyCraftingJob(planned, fuzzer, craftingJob);
            }
            helper.assertTrue(planned.getOrDefault(request.getItem(), 0) >= request.getCount(), description + "Planned contents for " + request + ": " + planned);
            planned.forEach((item, amount) -> addContents(expected, item, amount));
            CraftingHelpers.scheduleCraftingJobs(CraftingHelpers.getCraftingNetworkChecked(network),
                    CraftingHelpers.getNetworkStorageGetter(network, IPositionedAddonsNetwork.DEFAULT_CHANNEL, false), graph, true, null, false);
        } catch (UnknownCraftingRecipeException e) {
            helper.fail(description + "Crafting jobs for " + request + " could not be scheduled: " + e.getClass().getSimpleName() + " for " + describeMissing(e));
        } catch (RecursiveCraftingRecipeException | UnavailableCraftingInterfacesException e) {
            helper.fail(description + "Crafting jobs for " + request + " could not be scheduled: " + e.getClass().getSimpleName());
        }
    }

    // The full exception message is too long for an issue
    private static String describeMissing(UnknownCraftingRecipeException e) {
        String missing = e.getQuantityMissing() + "x " + (e.getIngredient().getPrototype() instanceof ItemStack itemStack
                ? RecipeFuzzer.getId(itemStack.getItem()) : e.getIngredient().getPrototype());
        return e.getMissingChildRecipes().isEmpty() ? missing : missing + " <- "
                + e.getMissingChildRecipes().stream().map(GameTestsFuzzing::describeMissing).collect(Collectors.joining(", ", "[", "]"));
    }

    private static Map<Item, Integer> getContents(ChestBlockEntity chest) {
        Map<Item, Integer> contents = Maps.newHashMap();
        for (ItemStack itemStack : chest) {
            addContents(contents, itemStack.getItem(), itemStack.getCount());
        }
        return contents;
    }

    private static void addContents(Map<Item, Integer> contents, Item item, int amount) {
        if (amount != 0) {
            contents.merge(item, amount, (a, b) -> a + b == 0 ? null : a + b);
        }
    }

    /**
     * Apply the inputs and outputs of the given job to the given storage contents.
     */
    private static void applyCraftingJob(Map<Item, Integer> contents, RecipeFuzzer fuzzer, CraftingJob craftingJob) {
        for (Item input : fuzzer.getInputs(craftingJob.getRecipe())) {
            addContents(contents, input, -craftingJob.getAmount());
            ItemStackTemplate remainder = input.getCraftingRemainder();
            if (remainder != null) {
                addContents(contents, remainder.create().getItem(), remainder.create().getCount() * craftingJob.getAmount());
            }
        }
        for (ItemStack output : craftingJob.getRecipe().getOutput().getInstances(IngredientComponents.ITEMSTACK)) {
            addContents(contents, output.getItem(), output.getCount() * craftingJob.getAmount());
        }
    }
}
