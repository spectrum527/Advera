package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Forge gear bootstrap. */
public final class GearRegistration {
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, AveraConstants.MOD_ID);
    static final RegistryObject<RecipeSerializer<CopperUpgrade>> UPGRADE =
            RECIPES.register("radiant_copper_upgrade", () -> CopperUpgrade.SERIALIZER);

    private GearRegistration() {}

    /** Install the items and the loader-specific hooks before registry events fire. */
    public static void install(IEventBus bus) {
        for (String path : java.util.List.of(INGOT, DUST, POWDER)) register(path);
        BASIC.forEach(kind -> register(PREFIX + kind));
        if (ModList.get().isLoaded("aether") && com.advera.avera.compat.AetherGloves.available())
            register(PREFIX + "gloves");
        RECIPES.register(bus);
        MinecraftForge.EVENT_BUS.addListener(
                (PlayerContainerEvent.Open event) ->
                        CopperResultSlot.install(event.getContainer()));
        GearBrewing.install(bus);
        MinecraftForge.EVENT_BUS.register(new GearEvents());
    }

    private static void register(String path) {
        Gear.ITEMS.put(
                path,
                AveraRegistries.ITEMS.register(
                        path, () -> GearItems.create(path, AveraForgeCompat.tabItemProperties())));
    }

    static net.minecraft.world.entity.LightningBolt bolt(
            net.minecraft.server.level.ServerLevel level) {
        return new net.minecraft.world.entity.LightningBolt(
                net.minecraft.world.entity.EntityType.LIGHTNING_BOLT, level);
    }

    static String id(ItemStack stack) {
        return String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    static boolean isCopperUpgrade(ResultContainer result) {
        var recipe = result.getRecipeUsed();
        return recipe instanceof CopperUpgrade;
    }

    static ItemStack upgraded(ItemStack base, Item item) {
        var output = new ItemStack(item);
        if (base.hasTag()) output.setTag(base.getTag().copy());
        return output;
    }
}
