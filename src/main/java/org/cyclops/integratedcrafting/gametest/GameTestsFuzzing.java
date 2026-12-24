package org.cyclops.integratedcrafting.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import org.apache.commons.lang3.tuple.Triple;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.cyclopscore.gametest.MethodGameTestInstance;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.core.CraftingHelpers;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCrafting;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetwork;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createBasicNetwork;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.describeContainer;
import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.describeCraftingState;

/**
 * Fuzz testing game tests that craft random items, using recipes that share ingredients.
 * They verify that all crafting jobs finish, and that no items are lost or duplicated.
 *
 * The number of tests is determined by the FUZZING_ITERATIONS environment variable, which is 0 by default.
 * All tests use the same seed if the FUZZING_SEED environment variable is set.
 * As failures can depend on timing, reproducing one may require multiple iterations with its seed.
 *
 * @author rubensworks
 */
public class GameTestsFuzzing {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 500;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    private static final List<String> RECIPES = List.of("oak_planks", "oak_slab", "stick", "bookshelf",
            "oak_fence_gate", "barrel", "composter", "chiseled_bookshelf", "lectern");
    private static final List<Item> TARGETS = List.of(Items.OAK_FENCE_GATE, Items.BARREL, Items.COMPOSTER,
            Items.CHISELED_BOOKSHELF, Items.LECTERN);

    // Crafting may not change the total value of all items.
    private static final int VALUE_BOOK = 1000;
    private static final Map<Item, Integer> VALUES = Map.ofEntries(
            Map.entry(Items.OAK_LOG, 8),
            Map.entry(Items.OAK_PLANKS, 2),
            Map.entry(Items.OAK_SLAB, 1),
            Map.entry(Items.STICK, 1),
            Map.entry(Items.BOOK, VALUE_BOOK),
            Map.entry(Items.BOOKSHELF, 12 + 3 * VALUE_BOOK),
            Map.entry(Items.OAK_FENCE_GATE, 8),
            Map.entry(Items.BARREL, 14),
            Map.entry(Items.COMPOSTER, 7),
            Map.entry(Items.CHISELED_BOOKSHELF, 15),
            Map.entry(Items.LECTERN, 16 + 3 * VALUE_BOOK)
    );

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

        ItemStack output = new ItemStack(TARGETS.get(random.nextInt(TARGETS.size())), 1 + random.nextInt(6));
        Block[] crafters = new Block[1 + random.nextInt(3)];
        Arrays.fill(crafters, Blocks.CRAFTING_TABLE);
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, crafters);

        // Start with enough raw materials, and a random amount of intermediate ingredients
        ChestBlockEntity chest = helper.getBlockEntity(POS.east(), ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.OAK_PLANKS, random.nextInt(14)));
        chest.setItem(1, new ItemStack(Items.OAK_SLAB, random.nextInt(8)));
        chest.setItem(2, new ItemStack(Items.STICK, random.nextInt(8)));
        chest.setItem(3, new ItemStack(Items.BOOKSHELF, random.nextInt(3)));
        chest.setItem(4, new ItemStack(Items.OAK_LOG, 64));
        chest.setItem(5, new ItemStack(Items.BOOK, 64));
        int initialValue = getValue(chest);

        // Add each recipe to at least one crafting interface
        StringBuilder interfaces = new StringBuilder();
        boolean[][] interfaceRecipes = new boolean[crafters.length][RECIPES.size()];
        for (int recipe = 0; recipe < RECIPES.size(); recipe++) {
            interfaceRecipes[random.nextInt(crafters.length)][recipe] = true;
        }
        for (int i = 0; i < crafters.length; i++) {
            boolean blocking = random.nextBoolean();
            positions.interfaceStates().get(i).getCraftingJobHandler().setBlockingJobsMode(blocking);
            interfaces.append(blocking ? " blocking=[" : " non-blocking=[");
            for (int recipe = 0; recipe < RECIPES.size(); recipe++) {
                if (interfaceRecipes[i][recipe] || random.nextBoolean()) {
                    positions.interfaceRecipeAdders().get(i).accept(Triple.of(recipe, RecipeType.CRAFTING, Identifier.withDefaultNamespace(RECIPES.get(recipe))));
                    interfaces.append(RECIPES.get(recipe)).append(' ');
                }
            }
            interfaces.append(']');
        }
        String description = "[Fuzzing] seed=" + seed + " output=" + output + " storage=" + describeContainer(chest) + interfaces + ": ";

        helper.runAfterDelay(5, () -> {
            INetwork network = NetworkHelpers.getNetworkChecked(positions.writer().getPos().getLevel(true),
                    positions.writer().getPos().getBlockPos(), positions.writer().getSide());
            CraftingJob craftingJob = CraftingHelpers.calculateAndScheduleCraftingJob(network, IPositionedAddonsNetwork.DEFAULT_CHANNEL,
                    IngredientComponents.ITEMSTACK, output, ItemMatch.ITEM, true, true,
                    CraftingHelpers.getGlobalCraftingJobIdentifier(), null);
            helper.assertTrue(craftingJob != null, description + "Crafting job could not be scheduled");

            helper.succeedWhen(() -> {
                if (positions.interfaceStates().stream().anyMatch(state -> !state.getCraftingJobHandler().getAllCraftingJobs().isEmpty())) {
                    StringBuilder state = new StringBuilder("Crafting jobs did not finish, storage=").append(describeContainer(chest));
                    for (int i = 0; i < crafters.length; i++) {
                        state.append(' ').append(describeCraftingState(helper, positions.interfaceStates().get(i), POS.west().south(i)));
                    }
                    helper.fail(description + state);
                }
                helper.assertValueEqual(chest.countItem(output.getItem()), output.getCount(), description + "Output amount in " + describeContainer(chest));
                helper.assertValueEqual(getValue(chest), initialValue, description + "Total value of " + describeContainer(chest));
            });
        });
    }

    private static int getValue(ChestBlockEntity chest) {
        int value = 0;
        for (ItemStack itemStack : chest) {
            if (!itemStack.isEmpty()) {
                value += VALUES.get(itemStack.getItem()) * itemStack.getCount();
            }
        }
        return value;
    }
}
