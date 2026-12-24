package org.cyclops.integratedcrafting.gametest;

import com.google.common.collect.Maps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.cyclopscore.ingredient.collection.IngredientCollectionPrototypeMap;
import org.cyclops.integratedcrafting.Reference;
import org.cyclops.integratedcrafting.api.crafting.CraftingJobDependencyGraph;
import org.cyclops.integratedcrafting.core.CraftingCalculationCheckpoint;

import java.util.Map;

/**
 * Tests for {@link CraftingCalculationCheckpoint} with item stacks,
 * as these can not hold negative quantities, unlike the ingredients in unit tests.
 *
 * @author rubensworks
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public class GameTestsCraftingCalculationCheckpoint {

    public static final String TEMPLATE_EMPTY = "empty10";

    @GameTest(template = TEMPLATE_EMPTY)
    public void testCheckpointRestoresSurplus(GameTestHelper helper) {
        IngredientCollectionPrototypeMap<ItemStack, Integer> memory = new IngredientCollectionPrototypeMap<>(IngredientComponents.ITEMSTACK, true);
        memory.setQuantity(new ItemStack(Items.WHITE_WOOL), -5);
        memory.setQuantity(new ItemStack(Items.STRING), 4);
        Map<IngredientComponent<?, ?>, IngredientCollectionPrototypeMap<?, ?>> memories = Maps.newIdentityHashMap();
        memories.put(IngredientComponents.ITEMSTACK, memory);

        CraftingCalculationCheckpoint checkpoint = new CraftingCalculationCheckpoint(memories, Maps.newIdentityHashMap(), new CraftingJobDependencyGraph());
        memory.add(new ItemStack(Items.WHITE_WOOL, 3));
        memory.add(new ItemStack(Items.STRING, 4));
        checkpoint.restoreExtractionMemories();

        IngredientCollectionPrototypeMap<ItemStack, Integer> restored = (IngredientCollectionPrototypeMap<ItemStack, Integer>) memories.get(IngredientComponents.ITEMSTACK);
        helper.assertValueEqual(restored.getQuantity(new ItemStack(Items.WHITE_WOOL)), -5L, "White wool surplus was not restored");
        helper.assertValueEqual(restored.getQuantity(new ItemStack(Items.STRING)), 4L, "String reservation was not restored");
        helper.succeed();
    }

}
