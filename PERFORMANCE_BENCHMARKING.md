# Performance Benchmarking Setup

This document describes the performance benchmarking infrastructure for Integrated Crafting,
which measures the continuous performance of auto-crafting on Integrated Dynamics networks.
Performance results are tracked in https://github.com/CyclopsMC/cyclops-performance-results

This setup mirrors the one of [Integrated Dynamics](https://github.com/CyclopsMC/IntegratedDynamics/blob/master-1.21-lts/PERFORMANCE_BENCHMARKING.md)
and [Integrated Tunnels](https://github.com/CyclopsMC/IntegratedTunnels/blob/master-1.21-lts/PERFORMANCE_BENCHMARKING.md),
and reuses the measurement infrastructure of Integrated Dynamics.
Where Integrated Dynamics measures the cost of the network graph and variable evaluation,
and Integrated Tunnels measures the cost of moving ingredients in and out of a network,
these benchmarks measure the cost of what Integrated Crafting adds on top of that:
crafting interfaces, crafting job scheduling and execution, and the network's recipe index.

## Overview

The performance benchmarking system consists of three main components:

1. **GitHub Workflow** (`.github/workflows/performance.yml`)
   - Executes on the same triggers as CI (push and pull_request)
   - Runs game tests to measure network performance
   - Uses `benchmark-action/github-action-benchmark` to track performance evolution

2. **Game Tests** (`src/main/java/org/cyclops/integratedcrafting/gametest/GameTestsPerformance.java`)
   - Generates networks with different presets for benchmarking
   - Measures performance metrics for each preset
   - Writes results to `run/logs/benchmark_results.txt`

3. **Network Generation Command** (`src/main/java/org/cyclops/integratedcrafting/command/CommandGenerateCrafting.java`)
   - Provides `/integratedcrafting generatecrafting <preset> <size>` for manual testing
   - Supports all presets that the benchmarks use, plus `clear`
   - Can be used in both single-player and multiplayer environments

## Grid Layout

All presets are built on top of the same grid layout, so that their results are comparable:

- Even Y levels are fully filled with logic cables.
- Odd Y levels alternate between logic cables and free **cells**.

Every cell is a free position that is fully surrounded by cables of a single network,
so it can hold a container or a crafter that is targeted by a part on the cable below it,
and by a second part on a cable next to it.
A grid of size 9 (the size used in the benchmarks, which is the largest that fits in the `empty10`
game test template) contains 569 cables and 160 cells.

Every cell takes one of three roles:

| Role | Contents |
| --- | --- |
| Storage | A chest holding crafting inputs, exposed to the network by an Integrated Tunnels item interface on the cable below it |
| Crafter | A crafting table, with a crafting interface on the cable below it holding one or nine recipes |
| Writer | An empty cell, with a crafting writer on the cable below it. The crafting writer aspect only operates on the network, so it does not need a target block |

The active crafting presets repeat a **four-cell unit** over the 160 cells, giving 40 units:

| Preset family | Cell 0 | Cell 1 | Cell 2 | Cell 3 |
| --- | --- | --- | --- | --- |
| Simple / recipe index / satisfied | Storage | Storage | Crafter | Writer |
| Nested | Storage | Crafter (planks recipe) | Crafter (result recipe) | Writer |

### Crafting chains

Every unit drives its own independent **crafting chain**: a wooden item that is crafted purely out of
planks of a single wood species, where those planks are in turn crafted out of a single log.

Independent chains are required, not cosmetic: the crafting writer aspect refuses to schedule a job for
an item that the network is already crafting, so if every writer requested the same item, only one of
them would ever cause load and the benchmark would collapse to a single crafting chain.

The chain pool covers 10 wood species (oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry,
crimson, warped) times the `_stairs`, `_trapdoor`, `_boat`, `_slab`, `_pressure_plate` and `_button`
recipes, for **58 chains** in total (crimson and warped have no boat).

Only recipes that are shapeless, at most 2x2, or exactly 3 wide are usable:
`CraftingGrid` fills a 3x3 grid row by row, so a recipe that is 2 wide and 3 tall (such as doors)
would end up misaligned and would never be found by the crafting table process override.

A separate pool of **40 filler recipes** (`_planks`, `_fence`, `_fence_gate` and `_sign` per species)
is used to fill the remaining recipe slots of crafting interfaces. These are never requested;
their only purpose is to grow the network's recipe index. Together this gives **98 distinct recipes**.

### Numbers that were chosen

| Constant | Value | Why |
| --- | --- | --- |
| `SIZE` | 9 | The largest grid that fits in the 10x10x10 `empty10` game test template |
| `WARMUP_TICKS` | 200 | Lets the JIT warm up and the network settle before measuring |
| `EXECUTION_SECONDS` | 30 | 600 game ticks of measurement. Long enough that run-to-run variance on the network tick time stays within a few percent, while the whole suite still finishes in about a minute locally |
| `TIMEOUT_TICKS` | 1000 | Warmup plus measurement plus headroom |
| `CHURN_CELLS` | 50 | Number of crafting interfaces added or removed, one per tick, by the churn presets |
| `RECIPES_PER_INTERFACE` | 9 | The size of a crafting interface's recipe inventory |
| `STORAGE_STACKS` | 12 (of 27 chest slots) | A crafting interface buffers its results until it can push them into network storage, and stops ticking its jobs entirely while that buffer is non-empty. Completely filled chests therefore jam every crafting interface after a single craft, so every storage chest deliberately keeps 15 slots free |

## Network Presets

### Idle crafting interfaces

These presets never request a craft. They isolate the standing cost of having crafting interfaces
attached to a network: their part ticks, their recipe variable evaluation, and their recipe registrations.

| Preset | Description |
| --- | --- |
| `interfaces_crafting_idle` | Every one of the 160 cells holds a crafting table with a crafting interface holding a single recipe. Recipe index: 98 recipes |
| `interfaces_crafting_idle_recipes` | The same 160 crafting interfaces, but each one completely filled with 9 recipes, for 1440 recipe registrations instead of 160. The set of distinct recipes is the same, so this isolates the per-interface cost of holding many recipes |
| `craft_satisfied_idle` | The `craft_simple` layout, but the 40 crafting writers request an item that is already in network storage. No crafting job is ever scheduled, so this isolates what a crafting writer pays per tick just to determine that there is nothing to do |

### Active crafting

These presets continuously schedule and execute crafting jobs.

| Preset | Description |
| --- | --- |
| `craft_simple` | 80 storage cells holding planks, 40 crafting interfaces and 40 crafting writers. Every writer requests its own item, with "ignore storage" enabled so that it keeps requesting instead of stopping once the item exists. Sustains 4.0 crafts per tick. Recipe index: 40 recipes |
| `craft_nested` | 40 storage cells holding only logs, 80 crafting interfaces (one for the planks recipe, one for the result recipe) and 40 crafting writers. Every requested item needs at least 4 planks per craft, and a planks recipe yields 4 planks at a time, so leftovers can never satisfy a request and every request has to resolve and schedule a dependency graph. Sustains 5.5 crafts per tick across roughly 40 concurrent jobs, of which about 35 to 45 are pending on a dependency at any moment. Recipe index: 38 recipes |
| `craft_recipe_index` | Exactly the same layout and the same crafting work as `craft_simple`, but with every crafting interface filled with 9 recipes instead of 1. This grows the recipe index that every crafting job calculation searches from 40 to 98 recipes while holding the amount of crafting constant |

Note that `craft_nested` drives 28 distinct chains rather than 40, because only 28 of the 58 chains
consume at least 4 planks per craft. The remaining 12 writers request a chain that another writer is
already crafting, and therefore idle at the cost of a `craft_satisfied_idle` writer.
The part counts stay identical to the other presets, which keeps them comparable.

### Topology churn

| Preset | Description |
| --- | --- |
| `interfaces_crafting_append` | Each round starts from a cable-only grid, and adds one crafting table with a crafting interface per tick, growing from 1 to 50 interfaces. Measures the cost of registering crafting interfaces and their recipes in the crafting network |
| `interfaces_crafting_remove` | Each round starts from a fully populated grid of 160 crafting interfaces, and removes one per tick, shrinking to 110. Measures the cost of unregistering crafting interfaces and splitting networks |

For both churn presets only the ticks in which the churn happens are measured, so they
deliberately include the block updates and network re-initialisations that the churn causes.
This is why `interfaces_crafting_remove` reports a much higher server tick time than every other preset.

## Performance Metrics

The benchmarks measure the following metrics per server tick, with `TickBenchmark` of CyclopsCore:

- **NETWORK LOAD** (`avgPostTickTime`, ms): The time of the post-tick event at the end of each server tick,
  in which Integrated Dynamics ticks all networks. This is the sum of the time spent in the network's parts
  (which for these benchmarks are crafting interfaces, crafting writers and item interfaces)
  and the time spent in the ingredient observers of the item channel.
- **SERVER LOAD** (`avgServerTickTime`, ms): The time of the entire server tick, including the network ticking,
  and the cells that the churn benchmarks add or remove.
- **SERVER ALLOCATION** (`avgServerAllocation`, bytes): The memory that the server thread allocates during a server tick.
  This does not depend on the speed of the machine, so it is the most stable metric across runs.
- **Network Size**: The edge length of the generated grid.

These metrics are tracked separately in the benchmark results to distinguish between network-specific
performance and overall server performance impact.

### A note on the idle presets

Integrated Dynamics' ingredient observers are change-driven, and an idle crafting interface does very
little per tick. The idle presets therefore legitimately report a network tick time close to zero
(around 0.2 to 0.6 ms on a development machine), and `interfaces_crafting_idle_recipes` can even report
*less* than `interfaces_crafting_idle`. That is not a broken preset, but it does mean that these
presets are a weak signal for the benchmark action's relative 250% alert threshold: a small absolute
regression can trip the threshold, and a small absolute regression can also hide below it.
The active crafting presets are the ones to watch for real regressions.

## Methodology

The benchmarks are designed so that two runs of the same commit report nearly the same values:

- **Rounds**: Each benchmark is measured in 5 rounds. The reported value is the median of the rounds,
  and the results also contain the fastest and slowest round (`min...` and `max...`), which the pull request comparison uses.
- **Warmup**: Benchmarks tick 200 times before measuring, so that the network settles and the JIT has compiled the code.
  Churn benchmarks generate their grid anew in each round, and perform an unmeasured round first.
- **Duration**: Benchmarks measure 120 ticks per round, and churn benchmarks one tick per added or removed cell.
  Crafting consumes ingredients, so the rounds together last as long as the single measurement of 600 ticks that they replaced.
- **Isolation**: The structures of finished game tests stay in the world, and their networks keep ticking.
  Therefore, all performance tests use the `integratedcrafting_performance` template namespace,
  and benchmark runs only enable that namespace (see `build.gradle`).
  Each benchmark removes everything it created, including spilled items, which would otherwise tick in later rounds.
- **No coverage**: The JaCoCo agent is not attached to benchmark runs, as its instrumentation slows down the measured code.

Even so, separate runs of the same commit can differ more than the rounds within a run, for example when the JIT compiles some code differently.
Results of different machines differ even more, so only compare results that were measured on the same machine in the same job.

## Game Test Execution

The game tests are automatically executed as part of the GitHub workflow:

```bash
PERFORMANCE_BENCHMARK_ENABLED=true ./gradlew runGameTestServer
```

This command:
1. Starts a game test server
2. Runs `GameTestsPerformance` game tests
3. Generates networks with different presets
4. Measures performance metrics
5. Writes results to `run/logs/benchmark_results.txt`

When `PERFORMANCE_BENCHMARK_ENABLED` is not set, all of these game tests succeed immediately without
generating or measuring anything, so that regular `./gradlew runGameTestServer` runs are not slowed down.
With benchmarking enabled, only the performance tests run (see Methodology),
which takes about 40 seconds on a development machine, including the startup of Gradle.

Every preset additionally asserts, right after the warmup, that none of the parts it generated is
deactivated or has an aspect error, and that every filled recipe slot of every crafting interface is
valid. A part that silently failed to activate would still cost tick time, which would quietly turn a
benchmark preset into an expensive no-op.

## Result Format

Results are written in the following format:
```
preset=craft_simple size=9 avgPostTickTime=3.130000 minPostTickTime=3.020000 maxPostTickTime=3.310000 avgServerTickTime=3.580000 minServerTickTime=3.450000 maxServerTickTime=3.790000 avgServerAllocation=901195 minServerAllocation=901194 maxServerAllocation=901227
```

Results are then converted to JSON format for the benchmark action by `.github/benchmark_results.py parse`.
Each preset generates three metrics, for the network tick time, the server tick time and the allocation:
```json
[
  {
    "name": "NETWORK LOAD: craft_simple_size_9",
    "unit": "tick time (ms)",
    "value": 3.13,
    "min": 3.02,
    "max": 3.31
  },
  {
    "name": "SERVER LOAD: craft_simple_size_9",
    "unit": "tick time (ms)",
    "value": 3.58,
    "min": 3.45,
    "max": 3.79
  },
  ...
]
```

## Benchmark Tracking

The `benchmark-action/github-action-benchmark` GitHub action automatically:
- Stores benchmark results in the `CyclopsMC/IntegratedCrafting/<branch>/benchmarks` directory
  of the `CyclopsMC/cyclops-performance-results` repository
  (note the extra repository name segment compared to Integrated Dynamics,
  which is needed because all Cyclops mods share branch names)
- Generates historical performance charts
- Alerts when performance degrades beyond 250% of baseline
- Creates comments on commits and PRs when alerts are triggered

## Manual Testing

To manually test crafting performance in a Minecraft world:

1. **Generate a network of idle crafting interfaces**:
   ```
   /integratedcrafting generatecrafting interfacesidle 9
   ```

2. **Generate a network that continuously crafts**:
   ```
   /integratedcrafting generatecrafting craftsimple 9
   ```

3. **Generate a network that continuously crafts with dependencies**:
   ```
   /integratedcrafting generatecrafting craftnested 9
   ```

4. **Measure network performance** (provided by Integrated Dynamics):
   ```
   /integrateddynamics networkdiagnostics measure 10
   ```

5. **Clear generated networks**:
   ```
   /integratedcrafting generatecrafting clear 50
   ```

Note that the generation is `O(size^3)`, and that every cell adds a part to the network,
so sizes much larger than 9 will quickly become very heavy.

## Pull Request Comparison

On every pull request, the `Benchmark Comparison` job of `.github/workflows/performance.yml`
checks out both the merge commit of the pull request and its first parent, the base branch commit it was merged onto,
and runs the benchmarks of both on the same runner.
Results of different runners can not be compared, as their speed differs too much.
The benchmarks of base and head run alternately, three times each (`BENCHMARK_RUNS`),
and the comparison uses the median of their runs.
Their results are never stored.

The `Performance Comparison` job then renders a comparison with `.github/benchmark_results.py compare`,
which is shown in the summary of the workflow run.
The `Performance Comment` workflow (`.github/workflows/performance-comment.yml`) posts it as a comment on the pull request,
and updates that comment on later pushes.
It is a separate workflow, as workflows of pull requests from forks can not comment.
GitHub only runs `workflow_run` workflows from the default branch,
so comments are only posted once that workflow exists on the default branch.

A difference is only listed as slower or faster when it exceeds both a factor and an absolute difference of its metric (see `THRESHOLDS` in `.github/benchmark_results.py`),
and when no round of any run of base overlaps with a round of any run of head.
All other differences are noise, which is shown in the full table.
The comparison warns when a pull request changes the benchmarks themselves, as base and head then measure different things.
It then lists differences as higher or lower instead of slower or faster, since they do not show whether performance changed.
The ticks are timed by `TickBenchmark` of CyclopsCore, so a change to it arrives with a new CyclopsCore version, which the comparison does not warn about.

### Calibrating the thresholds

The thresholds must exceed the differences between two runs of the same commit on the same runner.
These can be measured by running the `Performance` workflow manually (`workflow_dispatch`) without a `base` input,
which compares a commit against itself.
Run this several times (manual runs do not cancel each other), and set each threshold above the largest differences of its metric.
The thresholds are those of Integrated Dynamics.
Four manual runs, two with 2 runs of base and head and two with 3, listed no changes.
Comparing every 2 of their runs against 2 others also listed no changes (0 of 96 comparisons),
while comparing single runs did in 50% to 80% of the comparisons, mostly in `craft_recipe_index` and the idle benchmarks.
Comparisons still use 3 runs each, as building both commits takes most of the job, so a third run costs only a few seconds.
The `base` input can also be set to another commit, branch or tag, to compare against it without a pull request.

## Integration with CI/CD

The performance workflow runs on:
- Every push to any `master*` or `feature*` branch, of which the results are stored
- Every pull request, which is compared against its base branch (see above)

Performance degradation is tracked across commits and branches, helping to identify performance
regressions early in the development cycle.

## Adding New Benchmarks

To add new network presets or benchmarks:

1. Add a new preset enum value in `CommandGenerateCrafting.CraftingPreset`
2. Add a corresponding generation method in `CommandGenerateCrafting.CraftingGenerationHelper`,
   and dispatch to it from `CraftingGenerationHelper.generate`
3. Add a new `@GameTest` method in `GameTestsPerformance`, with a unique `environment` name,
   so that the benchmark runs in isolation from the other benchmarks,
   and add a matching empty environment definition under
   `src/main/resources/data/integratedcrafting/test_environment/`
4. The workflow will automatically execute and track the new benchmark

When adding a preset that is supposed to do work, verify that it actually does, by temporarily
instrumenting the site that performs the work - `CraftingJobHandler.consumeAndInsertCrafting` for
crafting execution, and `CraftingHelpers.calculateAndScheduleCraftingJob` for job scheduling - with a
counter, and sampling it several times across the measurement window. The rate has to be non-zero
*and* linear: a preset that does a burst of work during the warmup and then stalls still produces a
plausible-looking number. Use the idle presets as a control, since they must read exactly zero.
