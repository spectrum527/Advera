package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.registries.*;

/** NeoForge gear bootstrap. */
public final class GearRegistration {
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(AveraConstants.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, AveraConstants.MOD_ID);
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CopperUpgrade>> UPGRADE =
            RECIPES.register("radiant_copper_upgrade", () -> CopperUpgrade.SERIALIZER);

    private GearRegistration() {}

    /** Bind the appropriate material definitions, items and event handlers for this version. */
    public static void install(IEventBus bus) {
        GearItems.install(bus);
        for (String path : java.util.List.of(INGOT, DUST, POWDER)) register(path);
        BASIC.forEach(kind -> register(PREFIX + kind));
        if (AveraPlatform.isModLoaded("aether")
                && com.advera.avera.compat.AetherGloves.available()) {
            register(PREFIX + "gloves");
            bus.addListener(
                    (net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                            event.enqueueWork(
                                    () ->
                                            com.advera.avera.compat.AetherGloves.bind(
                                                    Gear.get(PREFIX + "gloves"))));
        }
        ITEMS.register(bus);
        RECIPES.register(bus);
        NeoForge.EVENT_BUS.addListener(
                (PlayerContainerEvent.Open event) ->
                        CopperResultSlot.install(event.getContainer()));
        GearBrewing.install(bus);
        GearEvents.install(NeoForge.EVENT_BUS);
    }

    static void register(String path) {
        Gear.ITEMS.put(
                path,
                AveraPlatform.registerItem(
                        ITEMS, path, p -> GearItems.create(path, p), Item.Properties::new));
    }

    static net.minecraft.world.entity.LightningBolt bolt(
            net.minecraft.server.level.ServerLevel level) {
        return GearItems.bolt(level);
    }

    static String id(ItemStack stack) {
        return AveraPlatform.itemId(stack);
    }

    static boolean isCopperUpgrade(ResultContainer result) {
        var recipe = result.getRecipeUsed();
        return recipe != null && recipe.value() instanceof CopperUpgrade;
    }

    static ItemStack upgraded(ItemStack base, Item item) {
        return base.transmuteCopy(item, 1);
    }
}
