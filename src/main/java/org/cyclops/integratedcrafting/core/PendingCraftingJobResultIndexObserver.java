package org.cyclops.integratedcrafting.core;

import com.google.common.collect.Lists;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.cyclops.commoncapabilities.api.ingredient.*;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.api.network.ICraftingNetwork;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetwork;
import org.cyclops.integrateddynamics.core.network.IIngredientChannelInsertPreConsumer;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;

/**
 * An ingredient index observer that tracks crafting job outputs for a certain ingredient component type.
 *
 * It will observe changes and (partially) resolve awaiting crafting job outputs when applicable.
 *
 * @author rubensworks
 */
public class PendingCraftingJobResultIndexObserver<T, M> implements IIngredientChannelInsertPreConsumer<T> {

    private final IngredientComponent<T, M> ingredientComponent;
    private final CraftingJobHandler handler;
    private final ICraftingNetwork craftingNetwork;

    public PendingCraftingJobResultIndexObserver(IngredientComponent<T, M> ingredientComponent, CraftingJobHandler handler, ICraftingNetwork craftingNetwork) {
        this.ingredientComponent = ingredientComponent;
        this.handler = handler;
        this.craftingNetwork = craftingNetwork;
    }

    /**
     * This adds the given instance to the waiting crafting jobs directly, without having to go through the network storage and its observers.
     * This will first attempt to complete running jobs that are awaiting results.
     * Then, it will try to give the instance to the dependent jobs, and after that to all related jobs,
     * based on their missing ingredients.
     *
     * Only the part of the instance that is still unclaimed may resolve pending outputs,
     * as every crafting interface observes the same insertion.
     * Without that, one produced instance would resolve the pending output of every parallel job at once,
     * which would make those jobs report completion before their outputs are actually available.
     *
     * @param instance The instance to add.
     * @param unclaimed The part of the instance that no crafting interface has claimed yet.
     * @param channel The channel.
     * @param simulate Simulate mode.
     * @return The remaining instance that could not be given to any jobs that had missing ingredients,
     *         and the part of it that is still unclaimed.
     */
    public IIngredientChannelInsertPreConsumer.Result<T> addIngredient(T instance, T unclaimed, int channel, boolean simulate) {
        IIngredientMatcher<T, M> matcher = ingredientComponent.getMatcher();
        long instanceAmount = matcher.getQuantity(instance);
        long unclaimedAmount = matcher.getQuantity(unclaimed);
        Int2LongOpenHashMap simulatedQuantities = new Int2LongOpenHashMap();

        Int2ObjectMap<List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>>> processingJobs = handler.getProcessingCraftingJobsPendingIngredients();
        ObjectIterator<Int2ObjectMap.Entry<List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>>>> jobsEntryIt = processingJobs.int2ObjectEntrySet().iterator();
        while (jobsEntryIt.hasNext() && unclaimedAmount > 0) {
            Int2ObjectMap.Entry<List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>>> jobsEntry = jobsEntryIt.next();
            int craftingJobId = jobsEntry.getIntKey();
            // Only check jobs that have a matching channel with the event
            CraftingJob craftingJob = handler.getAllCraftingJobs().get(jobsEntry.getIntKey());
            if (craftingJob != null
                    && (craftingJob.getChannel() == IPositionedAddonsNetwork.WILDCARD_CHANNEL || craftingJob.getChannel() == channel)) {
                Iterator<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>> jobEntryIt = jobsEntry.getValue().iterator();
                while (jobEntryIt.hasNext() && unclaimedAmount > 0) {
                    Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>> jobEntry = jobEntryIt.next();
                    List<IPrototypedIngredient<?, ?>> pendingIngredientsUnsafe = jobEntry.get(ingredientComponent);
                    if (pendingIngredientsUnsafe != null) {
                        // Remove pending ingredients based on the given instance.
                        List<IPrototypedIngredient<T, M>> pendingIngredients = (List<IPrototypedIngredient<T, M>>) (Object) pendingIngredientsUnsafe;

                        // Iterate over all pending ingredients for this ingredient component
                        ListIterator<IPrototypedIngredient<T, M>> it = pendingIngredients.listIterator();
                        while (it.hasNext() && unclaimedAmount > 0) {
                            IPrototypedIngredient<T, M> prototypedIngredient = it.next();
                            final long initialQuantity = matcher.getQuantity(prototypedIngredient.getPrototype());
                            long remainingQuantity = initialQuantity;

                            // Check if the instance matches the job's expected outputs.
                            if (matcher.matches(instance, prototypedIngredient.getPrototype(),
                                    prototypedIngredient.getCondition())) {
                                // Claim this part of the insertion for this pending output,
                                // so that no other crafting interface can resolve its own job with it.
                                // It is not taken away: the output still has to reach the network storage.
                                long claimedQuantity = Math.min(remainingQuantity, unclaimedAmount);
                                remainingQuantity -= claimedQuantity;
                                unclaimedAmount -= claimedQuantity;

                                // Move this ingredient from storage to dependent crafting jobs.
                                // What remains is surplus, which the calculation may have assigned to any related job.
                                long assignableQuantity = Math.min(claimedQuantity, instanceAmount);
                                long assignedQuantity = assignToJobs(getDependentJobs(craftingJob), instance, assignableQuantity, simulatedQuantities, simulate);
                                if (assignedQuantity < assignableQuantity) {
                                    assignedQuantity += assignToJobs(getRelatedJobs(craftingJob), instance, assignableQuantity - assignedQuantity, simulatedQuantities, simulate);
                                }
                                instanceAmount -= assignedQuantity;
                            }

                            // Update the list if the prototype has changed.
                            if (!simulate) {
                                if (remainingQuantity <= 0) {
                                    it.remove();
                                } else if (initialQuantity != remainingQuantity) {
                                    it.set(new PrototypedIngredient<>(ingredientComponent,
                                            matcher.withQuantity(prototypedIngredient.getPrototype(), remainingQuantity),
                                            prototypedIngredient.getCondition()));
                                }
                            }
                        }

                        if (!simulate) {
                            onPendingIngredientsEmpty(jobsEntryIt, jobsEntry, jobEntryIt, jobEntry, pendingIngredients, craftingJobId);
                        }
                    }
                }
            }
        }

        return new IIngredientChannelInsertPreConsumer.Result<>(matcher.withQuantity(instance, instanceAmount),
                matcher.withQuantity(instance, unclaimedAmount));
    }

    protected List<CraftingJob> getDependentJobs(CraftingJob craftingJob) {
        List<CraftingJob> dependentJobs = Lists.newArrayList();
        IntIterator it = craftingJob.getDependentCraftingJobs().intIterator();
        while (it.hasNext()) {
            CraftingJob dependentJob = craftingNetwork.getCraftingJob(craftingJob.getChannel(), it.nextInt());
            if (dependentJob != null) {
                dependentJobs.add(dependentJob);
            }
        }
        return dependentJobs;
    }

    /**
     * @param craftingJob A crafting job.
     * @return All related jobs, sorted by id, as jobs are calculated before the jobs that depend on them.
     */
    protected List<CraftingJob> getRelatedJobs(CraftingJob craftingJob) {
        return craftingNetwork.getCraftingJobDependencyGraph().getRelatedCraftingJobs(craftingJob).stream()
                .sorted(Comparator.comparingInt(CraftingJob::getId))
                .toList();
    }

    /**
     * Give the given instance to the jobs that are missing it.
     * @param craftingJobs The jobs to give to, in order of priority.
     * @param instance The instance to give.
     * @param quantity The maximum quantity to give.
     * @param simulatedQuantities The quantities that were already given to each job while simulating.
     * @param simulate Simulate mode.
     * @return The quantity that was given.
     */
    protected long assignToJobs(List<CraftingJob> craftingJobs, T instance, long quantity, Int2LongMap simulatedQuantities, boolean simulate) {
        IIngredientMatcher<T, M> matcher = ingredientComponent.getMatcher();
        long remainingQuantity = quantity;
        for (CraftingJob craftingJob : craftingJobs) {
            long missingQuantity = craftingJob.getMissingIngredientQuantity(ingredientComponent, matcher.withQuantity(instance, remainingQuantity))
                    - simulatedQuantities.get(craftingJob.getId());
            long assignedQuantity = Math.min(missingQuantity, remainingQuantity);
            if (assignedQuantity > 0) {
                if (simulate) {
                    simulatedQuantities.mergeLong(craftingJob.getId(), assignedQuantity, Long::sum);
                } else {
                    craftingJob.addToIngredientsStorageBuffer(ingredientComponent, matcher.withQuantity(instance, assignedQuantity));
                }
                remainingQuantity -= assignedQuantity;
                if (remainingQuantity == 0) {
                    break;
                }
            }
        }
        return quantity - remainingQuantity;
    }

    // If no prototypes for this component type for this crafting job for this job entry are pending.
    // If changes are made here, also change in method above!!! (only partially abstracted...)
    protected void onPendingIngredientsEmpty(ObjectIterator<Int2ObjectMap.Entry<List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>>>> jobsEntryIt,
                                             Int2ObjectMap.Entry<List<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>>> jobsEntry,
                                             Iterator<Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>>> jobEntryIt,
                                             Map<IngredientComponent<?, ?>, List<IPrototypedIngredient<?, ?>>> jobEntry,
                                             List<IPrototypedIngredient<T, M>> pendingIngredients,
                                             int craftingJobId) {
        if (pendingIngredients.isEmpty()) {
            // Remove observer (in next tick) when all pending ingredients are resolved
            handler.getObserversPendingDeletion().add(ingredientComponent);

            // Remove crafting job if needed.
            // No ingredients of this ingredient component type are pending
            jobEntry.remove(ingredientComponent);
            if (jobEntry.isEmpty()) {
                // No ingredients are pending for this non-blocking-mode-entry are pending
                handler.onCraftingJobEntryFinished(this.craftingNetwork, craftingJobId);
                jobEntryIt.remove();
            }
            if (jobsEntry.getValue().isEmpty()) {
                // No more entries for this crafting job are pending
                handler.onCraftingJobFinished(handler.getAllCraftingJobs().get(craftingJobId));
                handler.getProcessingCraftingJobsRaw().remove(craftingJobId);
                jobsEntryIt.remove();
            }
        }
    }

    @Override
    public IIngredientChannelInsertPreConsumer.Result<T> insert(int channel, @NotNull T ingredient,
                                                                @NotNull T unclaimed, TransactionContext transaction) {
        // The simulated pass is what the next pre-consumer sees, so it decides what is claimed here.
        // The committed pass re-runs with those same inputs, and therefore claims exactly the same.
        IIngredientChannelInsertPreConsumer.Result<T> result = addIngredient(ingredient, unclaimed, channel, true);
        new RootCommitJournal(() -> addIngredient(ingredient, unclaimed, channel, false)).updateSnapshots(transaction);
        return result;
    }
}
