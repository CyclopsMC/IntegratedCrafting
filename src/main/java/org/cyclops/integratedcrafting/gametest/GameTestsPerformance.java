package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Lists;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.logging.log4j.Level;
import org.cyclops.cyclopscore.gametest.TickBenchmark;
import org.cyclops.integratedcrafting.IntegratedCrafting;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.command.CommandGenerateCrafting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Game tests for performance benchmarking of crafting operations.
 * These tests generate networks with different presets and measure their performance.
 * Results are written to runs/gameTestServer/logs/benchmark_results.txt for CI processing.
 *
 * These tests only do actual work when the PERFORMANCE_BENCHMARK_ENABLED environment variable is set,
 * so that regular game test runs are not slowed down by them.
 *
 * @author rubensworks
 */
@GameTestHolder(GameTestsPerformance.NAMESPACE)
@PrefixGameTestTemplate(false)
public class GameTestsPerformance {

    /**
     * The template namespace of all performance tests, so that benchmark runs can enable them without the other tests,
     * as the structures of finished tests stay in the world and keep ticking.
     */
    public static final String NAMESPACE = Reference.MOD_ID + "_performance";

    /**
     * The number of unmeasured ticks after generating a network, to let it settle and to warm up the JIT.
     */
    public static final int WARMUP_TICKS = 200;
    /**
     * The number of measured rounds, of which the median is reported.
     */
    public static final int ROUNDS = 5;
    /**
     * The number of ticks of each measured round.
     * Crafting consumes ingredients, so all rounds together do not last longer than the original 30 seconds.
     */
    public static final int ROUND_TICKS = 120;
    public static final int TIMEOUT_TICKS = WARMUP_TICKS + ROUNDS * ROUND_TICKS + 200;
    public static final int SIZE = 9; // Max 9, as the grid would otherwise leak out of the template.
    public static final String TEMPLATE_EMPTY = "empty10";
    public static final BlockPos START_POS = BlockPos.ZERO;

    /**
     * The number of cells that are added or removed in each round of the churn benchmarks, one per tick.
     */
    public static final int CHURN_CELLS = 50;
    // Churn benchmarks start with an unmeasured round
    public static final int CHURN_TIMEOUT_TICKS = (ROUNDS + 1) * (WARMUP_TICKS + CHURN_CELLS) + 200;

    private static final String RESULTS_FILE = "logs/benchmark_results.txt";

    /**
     * Check if performance benchmarking is enabled via environment variable.
     *
     * @return true if PERFORMANCE_BENCHMARK_ENABLED environment variable is set to "true"
     */
    private static boolean isBenchmarkingEnabled() {
        // Check environment variable first
        String envVar = System.getenv("PERFORMANCE_BENCHMARK_ENABLED");
        if (envVar != null && "true".equalsIgnoreCase(envVar)) {
            return true;
        }

        // Check system property as fallback
        String sysProp = System.getProperty("PERFORMANCE_BENCHMARK_ENABLED");
        return sysProp != null && "true".equalsIgnoreCase(sysProp);
    }

    static {
        if (isBenchmarkingEnabled()) {
            // Initialize empty file
            writeResults(new ArrayList<>(), false);
        }
    }

    /*
     * Crafting interface observation: the standing cost of having crafting interfaces in a network,
     * without anything ever requesting a craft.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, batch = "performance_interfaces_crafting_idle")
    public void testPerformanceCraftingInterfacesIdle(GameTestHelper helper) {
        benchmarkSteadyState(helper, "interfaces_crafting_idle", () ->
                CommandGenerateCrafting.CraftingGenerationHelper.generateInterfacesIdle(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, batch = "performance_interfaces_crafting_idle_recipes")
    public void testPerformanceCraftingInterfacesIdleRecipes(GameTestHelper helper) {
        benchmarkSteadyState(helper, "interfaces_crafting_idle_recipes", () ->
                CommandGenerateCrafting.CraftingGenerationHelper.generateInterfacesIdleRecipes(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, batch = "performance_craft_satisfied_idle")
    public void testPerformanceCraftSatisfiedIdle(GameTestHelper helper) {
        benchmarkSteadyState(helper, "craft_satisfied_idle", () ->
                CommandGenerateCrafting.CraftingGenerationHelper.generateCraftSatisfiedIdle(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /*
     * Active crafting: the cost of continuously scheduling and executing crafting jobs.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, batch = "performance_craft_simple")
    public void testPerformanceCraftSimple(GameTestHelper helper) {
        benchmarkSteadyState(helper, "craft_simple", () ->
                CommandGenerateCrafting.CraftingGenerationHelper.generateCraftSimple(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, batch = "performance_craft_nested")
    public void testPerformanceCraftNested(GameTestHelper helper) {
        benchmarkSteadyState(helper, "craft_nested", () ->
                CommandGenerateCrafting.CraftingGenerationHelper.generateCraftNested(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /*
     * Recipe index scaling: the cost of crafting while the network's recipe index is large.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, batch = "performance_craft_recipe_index")
    public void testPerformanceCraftRecipeIndex(GameTestHelper helper) {
        benchmarkSteadyState(helper, "craft_recipe_index", () ->
                CommandGenerateCrafting.CraftingGenerationHelper.generateCraftRecipeIndex(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /*
     * Topology churn: the cost of registering and unregistering crafting interfaces in the crafting network.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = CHURN_TIMEOUT_TICKS, batch = "performance_interfaces_crafting_append")
    public void testPerformanceCraftingInterfacesAppend(GameTestHelper helper) {
        List<BlockPos> cells = CommandGenerateCrafting.CraftingGenerationHelper.getCells(helper.absolutePos(START_POS), SIZE);
        benchmarkChurn(helper, "interfaces_crafting_append",
                () -> CommandGenerateCrafting.CraftingGenerationHelper.generateEmptyGrid(helper.getLevel(), helper.absolutePos(START_POS), SIZE),
                index -> CommandGenerateCrafting.CraftingGenerationHelper.addCraftingInterfaceCell(helper.getLevel(), cells.get(index), index));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = CHURN_TIMEOUT_TICKS, batch = "performance_interfaces_crafting_remove")
    public void testPerformanceCraftingInterfacesRemove(GameTestHelper helper) {
        List<BlockPos> cells = CommandGenerateCrafting.CraftingGenerationHelper.getCells(helper.absolutePos(START_POS), SIZE);
        benchmarkChurn(helper, "interfaces_crafting_remove",
                () -> CommandGenerateCrafting.CraftingGenerationHelper.generateInterfacesIdle(helper.getLevel(), helper.absolutePos(START_POS), SIZE),
                index -> CommandGenerateCrafting.CraftingGenerationHelper.removeCell(helper.getLevel(), cells.get(index)));
    }

    /**
     * Measure a network that does not change, over several rounds after a warmup.
     * @param helper The game test helper.
     * @param preset The benchmark preset.
     * @param setup Generates the network.
     */
    public static void benchmarkSteadyState(GameTestHelper helper, String preset, Runnable setup) {
        if (!isBenchmarkingEnabled()) {
            IntegratedCrafting.clog(Level.INFO, "Performance benchmarking disabled (PERFORMANCE_BENCHMARK_ENABLED not set)");
            helper.succeed();
            return;
        }

        setup.run();
        assertPartsActivatedAfterWarmup(helper, preset);
        List<TickBenchmark.Phase> phases = Lists.newArrayList(TickBenchmark.Phase.unmeasured(WARMUP_TICKS));
        for (int round = 0; round < ROUNDS; round++) {
            phases.add(TickBenchmark.Phase.measured(ROUND_TICKS));
        }
        succeedWhenDone(helper, TickBenchmark.start(phases), preset, () -> clearGrid(helper));
    }

    /**
     * Measure the ticks in which a network is modified, by adding or removing a cell in each tick.
     * Each round starts from a newly generated network, of which the first round is not measured.
     * @param helper The game test helper.
     * @param preset The benchmark preset.
     * @param setup Generates the network.
     * @param modification Modifies the network, taking the index of the modification within the round.
     */
    public static void benchmarkChurn(GameTestHelper helper, String preset, Runnable setup, IntConsumer modification) {
        if (!isBenchmarkingEnabled()) {
            IntegratedCrafting.clog(Level.INFO, "Performance benchmarking disabled (PERFORMANCE_BENCHMARK_ENABLED not set)");
            helper.succeed();
            return;
        }

        assertPartsActivatedAfterWarmup(helper, preset);
        List<TickBenchmark.Phase> phases = Lists.newArrayList();
        for (int round = 0; round <= ROUNDS; round++) {
            phases.add(new TickBenchmark.Phase(WARMUP_TICKS, false, setup, tick -> {}, () -> {}));
            phases.add(new TickBenchmark.Phase(CHURN_CELLS, round > 0, () -> {}, modification, () -> clearGrid(helper)));
        }
        succeedWhenDone(helper, TickBenchmark.start(phases), preset, () -> {});
    }

    /**
     * Assert that all generated parts actually activated, right after the warmup.
     * A part that silently failed to activate would still cost tick time,
     * which would turn this benchmark into an expensive no-op.
     */
    private static void assertPartsActivatedAfterWarmup(GameTestHelper helper, String preset) {
        helper.runAfterDelay(WARMUP_TICKS, () -> {
            List<String> problems = CommandGenerateCrafting.CraftingGenerationHelper
                    .getPartProblems(helper.getLevel(), helper.absolutePos(START_POS), SIZE);
            if (!problems.isEmpty()) {
                throw new GameTestAssertException("Preset " + preset + " generated " + problems.size()
                        + " broken parts, first: " + problems.get(0));
            }
        });
    }

    private static void succeedWhenDone(GameTestHelper helper, TickBenchmark benchmark, String preset, Runnable cleanup) {
        helper.succeedWhen(() -> {
            if (!benchmark.isDone()) {
                throw new GameTestAssertException("Benchmark did not complete in time: " + preset);
            }

            ensureResultsDirectory();
            writeResults(List.of(benchmark.formatResults(preset, SIZE)), true);
            cleanup.run();
        });
    }

    private static void clearGrid(GameTestHelper helper) {
        CommandGenerateCrafting.CraftingGenerationHelper.clearGrid(helper.getLevel(), helper.absolutePos(START_POS), SIZE);
        // Removed containers spill their contents, which would otherwise keep ticking in later rounds and tests
        helper.killAllEntitiesOfClass(ItemEntity.class);
    }

    private static void ensureResultsDirectory() {
        try {
            Files.createDirectories(Paths.get("logs"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static synchronized void writeResults(List<String> results, boolean append) {
        try {
            String content = String.join("\n", results);
            if (append && Files.exists(Paths.get(RESULTS_FILE))) {
                String existingString = Files.readString(Paths.get(RESULTS_FILE));
                content = (existingString.isEmpty() ? content : existingString + content) + "\n";
            }
            Files.write(Paths.get(RESULTS_FILE), content.getBytes());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
