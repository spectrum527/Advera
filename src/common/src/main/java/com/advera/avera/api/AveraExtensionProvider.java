package com.advera.avera.api;

/**
 * Service Provider Interface (SPI) for external mods and addons extending Advera ({@code avera}).
 *
 * <p>Implementations are discovered automatically at mod initialization via {@link
 * java.util.ServiceLoader} by declaring the implementation class name in {@code
 * META-INF/services/com.advera.avera.api.AveraExtensionProvider}, or registered explicitly via
 * {@link AveraApi#registerProvider(AveraExtensionProvider)}.
 *
 * <p>All registrations contributed through {@link #register(AveraCatalogRegistry)} are retained
 * across server datapack reloads, while datapack JSON files under {@code data/*\/avera_data/**}
 * take precedence on matching IDs so modpack authors remain in control.
 */
public interface AveraExtensionProvider {

    /**
     * Stable identifier for diagnostics and deduplication (defaults to the implementation's fully
     * qualified class name).
     */
    default String providerId() {
        return getClass().getName();
    }

    /**
     * Registers custom recipes, generator fuels, quench enchantments, bomb recipes, mold types,
     * upgrader overrides, BOSS seals, and gameplay hooks with Advera.
     *
     * @param registry Advera registration facade
     */
    void register(AveraCatalogRegistry registry);
}
