package org.cyclops.integratedcrafting.core;

import com.google.common.collect.Lists;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.cyclopscore.ingredient.collection.IIngredientCollectionMutable;
import org.cyclops.cyclopscore.ingredient.collection.IngredientCollectionPrototypeMap;
import org.cyclops.cyclopscore.ingredient.collection.IngredientHashSet;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.api.crafting.CraftingJobDependencyGraph;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The state of a crafting job calculation before trying a recipe or ingredient alternative,
 * so that the attempt can be undone when it is abandoned.
 * @author rubensworks
 */
public class CraftingCalculationCheckpoint {

    private final Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemory;
    private final Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> extractionMemoryReusable;
    private final CraftingJobDependencyGraph craftingJobsGraph;
    private final Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemoryCopy;
    private final Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> extractionMemoryReusableCopy;
    private final IntSet craftingJobIds;

    public CraftingCalculationCheckpoint(Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> simulatedExtractionMemory,
                                         Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> extractionMemoryReusable,
                                         CraftingJobDependencyGraph craftingJobsGraph) {
        this.simulatedExtractionMemory = simulatedExtractionMemory;
        this.extractionMemoryReusable = extractionMemoryReusable;
        this.craftingJobsGraph = craftingJobsGraph;
        this.simulatedExtractionMemoryCopy = copySimulatedExtractionMemory(simulatedExtractionMemory);
        this.extractionMemoryReusableCopy = copyExtractionMemoryReusable(extractionMemoryReusable);
        this.craftingJobIds = new IntOpenHashSet();
        for (CraftingJob craftingJob : craftingJobsGraph.getCraftingJobs()) {
            this.craftingJobIds.add(craftingJob.getId());
        }
    }

    protected static Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> copySimulatedExtractionMemory(
            Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> memory) {
        Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> copy = new IdentityHashMap<>();
        for (Map.Entry<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> entry : memory.entrySet()) {
            IngredientCollectionPrototypeMap instances = new IngredientCollectionPrototypeMap<>(entry.getKey(), true);
            // Copy raw quantities, as instances such as item stacks can not hold the negative quantities of surpluses.
            Iterator<Map.Entry<Object, Long>> it = ((IngredientCollectionPrototypeMap) entry.getValue()).prototypeIterator();
            while (it.hasNext()) {
                Map.Entry<Object, Long> prototypeQuantity = it.next();
                instances.setQuantity(prototypeQuantity.getKey(), prototypeQuantity.getValue());
            }
            copy.put(entry.getKey(), instances);
        }
        return copy;
    }

    protected static Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> copyExtractionMemoryReusable(
            Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> memory) {
        Map<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> copy = new IdentityHashMap<>();
        for (Map.Entry<IngredientComponent<?, ?>, IIngredientCollectionMutable<?, ?>> entry : memory.entrySet()) {
            IngredientHashSet instances = new IngredientHashSet<>(entry.getKey());
            instances.addAll((IIngredientCollectionMutable) entry.getValue());
            copy.put(entry.getKey(), instances);
        }
        return copy;
    }

    /**
     * Undo all simulated extractions since this checkpoint.
     */
    public void restoreExtractionMemories() {
        simulatedExtractionMemory.clear();
        simulatedExtractionMemory.putAll(copySimulatedExtractionMemory(simulatedExtractionMemoryCopy));
        extractionMemoryReusable.clear();
        extractionMemoryReusable.putAll(copyExtractionMemoryReusable(extractionMemoryReusableCopy));
    }

    /**
     * @return The ids of the crafting jobs that were added to the graph since this checkpoint.
     */
    public IntList getAddedCraftingJobIds() {
        IntList addedIds = new IntArrayList();
        for (CraftingJob craftingJob : craftingJobsGraph.getCraftingJobs()) {
            if (!craftingJobIds.contains(craftingJob.getId())) {
                addedIds.add(craftingJob.getId());
            }
        }
        return addedIds;
    }

    /**
     * Remove the given crafting jobs and their dependency links from the given graph.
     * These jobs must only be linked to each other.
     * @param craftingJobsGraph A crafting job dependency graph.
     * @param craftingJobIds The ids of the crafting jobs to remove.
     */
    public static void removeCraftingJobs(CraftingJobDependencyGraph craftingJobsGraph, IntCollection craftingJobIds) {
        List<CraftingJob> craftingJobs = Lists.newArrayList();
        IntIterator it = craftingJobIds.iterator();
        while (it.hasNext()) {
            CraftingJob craftingJob = craftingJobsGraph.getCraftingJob(it.nextInt());
            if (craftingJob != null) {
                craftingJobs.add(craftingJob);
            }
        }
        // Unlink all jobs before removing them, as removed jobs can not be resolved anymore
        for (CraftingJob craftingJob : craftingJobs) {
            for (int dependencyId : new IntArrayList(craftingJob.getDependencyCraftingJobs())) {
                craftingJobsGraph.removeDependency(craftingJob.getId(), dependencyId);
            }
        }
        for (CraftingJob craftingJob : craftingJobs) {
            craftingJobsGraph.removeCraftingJobId(craftingJob);
        }
    }

}
