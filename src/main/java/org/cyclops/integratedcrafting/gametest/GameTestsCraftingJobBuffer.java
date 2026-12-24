package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.commoncapabilities.api.capability.recipehandler.IPrototypedIngredientAlternatives;
import org.cyclops.commoncapabilities.api.capability.recipehandler.PrototypedIngredientAlternativesList;
import org.cyclops.commoncapabilities.api.capability.recipehandler.RecipeDefinition;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.MixedIngredients;
import org.cyclops.commoncapabilities.api.ingredient.PrototypedIngredient;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.api.crafting.CraftingJob;
import org.cyclops.integratedcrafting.core.CraftingHelpers;
import org.cyclops.integratedcrafting.part.PartTypeInterfaceCrafting;

import java.util.List;
import java.util.Map;

import static org.cyclops.integratedcrafting.gametest.GameTestHelpersIntegratedCrafting.createBasicNetwork;

/**
 * Tests for the ingredients buffer of crafting jobs, in which equal ingredients must always be stacked.
 *
 * @author rubensworks
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public class GameTestsCraftingJobBuffer {

    public static final String TEMPLATE_EMPTY = "empty10";
    public static final int TIMEOUT = 200;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    /**
     * Each ingredient fits in the machine in simulation, but only the coal fits for real,
     * so the iron and gold have to go back into the buffer.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testRefusedIngredientsAreStacked(GameTestHelper helper) {
        GameTestHelpersIntegratedCrafting.INetworkPositions<PartTypeInterfaceCrafting.State> positions = createBasicNetwork(helper, POS, Blocks.BARREL);
        BarrelBlockEntity machine = helper.getBlockEntity(POS.west());
        for (int slot = 1; slot < machine.getContainerSize(); slot++) {
            machine.setItem(slot, new ItemStack(Items.DIRT, 64));
        }

        // Gold is emptied first, and is positioned before iron
        CraftingJob craftingJob = newCraftingJob(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.COAL, 2));
        positions.interfaceStates().get(0).getCraftingJobHandler().scheduleCraftingJob(craftingJob);

        helper.succeedWhen(() -> {
            helper.assertValueEqual(machine.getItem(0).getItem(), Items.COAL, "Accepted ingredient");
            assertBuffer(helper, craftingJob, new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.COAL));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testLoadedIngredientsAreStacked(GameTestHelper helper) {
        CraftingJob craftingJob = newCraftingJob(new ItemStack(Items.IRON_INGOT, 5), new ItemStack(Items.COAL), new ItemStack(Items.IRON_INGOT, 7));
        CraftingJob loaded = CraftingJob.deserialize(helper.getLevel().registryAccess(), CraftingJob.serialize(helper.getLevel().registryAccess(), craftingJob));
        assertBuffer(helper, loaded, new ItemStack(Items.IRON_INGOT, 12), new ItemStack(Items.COAL));
        helper.succeed();
    }

    protected static CraftingJob newCraftingJob(ItemStack... buffer) {
        Map<IngredientComponent<?, ?>, List<IPrototypedIngredientAlternatives<?, ?>>> recipeIn = Maps.newIdentityHashMap();
        recipeIn.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(List.of(Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT).stream()
                .map(item -> new PrototypedIngredientAlternativesList<>(Lists.newArrayList(new PrototypedIngredient<>(IngredientComponents.ITEMSTACK, new ItemStack(item), ItemMatch.ITEM))))
                .toList()));
        Map<IngredientComponent<?, ?>, List<?>> recipeOut = Maps.newIdentityHashMap();
        recipeOut.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(new ItemStack(Items.STONE)));
        CraftingJob craftingJob = new CraftingJob(CraftingHelpers.getGlobalCraftingJobIdentifier().getNext(), 0,
                new RecipeDefinition(recipeIn, new MixedIngredients(recipeOut)), 2, new MixedIngredients(Maps.newIdentityHashMap()));
        Map<IngredientComponent<?, ?>, List<?>> bufferRaw = Maps.newIdentityHashMap();
        bufferRaw.put(IngredientComponents.ITEMSTACK, Lists.newArrayList(buffer));
        craftingJob.setIngredientsStorageBuffer(new MixedIngredients(bufferRaw));
        return craftingJob;
    }

    protected static void assertBuffer(GameTestHelper helper, CraftingJob craftingJob, ItemStack... expected) {
        List<String> actual = craftingJob.getIngredientsStorageBuffer().getInstances(IngredientComponents.ITEMSTACK).stream()
                .filter(itemStack -> !itemStack.isEmpty()).map(ItemStack::toString).sorted().toList();
        helper.assertValueEqual(actual, List.of(expected).stream().map(ItemStack::toString).sorted().toList(), "Buffer");
    }
}
