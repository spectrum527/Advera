package com.advera.avera.qa;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Isolated Forge 1.19.2 QA mod ({@code avera_qa}) for 2-phase headless dedicated server
 * verification ({@code write} -> cold restart -> {@code read}). Never packaged into production
 * {@code avera-forge-1.19.2-*.jar}.
 */
@Mod(AveraQaMod.MOD_ID)
public final class AveraQaMod {

    public static final String MOD_ID = "avera_qa";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public AveraQaMod() {
        String phase = System.getProperty("avera.qa.phase", "").trim().toLowerCase();
        if ("write".equals(phase) || "read".equals(phase)) {
            LOGGER.info(
                    "[avera-qa] Registering Forge 1.19.2 headless server QA runner (phase={})",
                    phase);
            MinecraftForge.EVENT_BUS.register(new AveraQaRunner(phase));
        } else {
            LOGGER.info("[avera-qa] Idle (avera.qa.phase='{}')", phase);
        }
    }
}
