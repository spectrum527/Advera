package com.advera.avera.qa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Live dedicated-server 2-phase QA harness ({@code avera_qa}) exercising all 8 end-to-end Advera +
 * Machinera runtime scenarios across {@code qaWrite} and cold-restart {@code qaRead}.
 */
@Mod("avera_qa")
public final class AveraQaHarness {

    private static final Logger LOGGER = LoggerFactory.getLogger(AveraQaHarness.class);

    private final String phase = System.getProperty("avera.qa.phase", "write");
    private final QaChecks checks = new QaChecks();

    private final Suite1RegistriesAndMixins suite1 = new Suite1RegistriesAndMixins();
    private final Suite2FluidsBehavior suite2 = new Suite2FluidsBehavior();
    private final Suite3Converters suite3 = new Suite3Converters();
    private final Suite4GeneratorAndGrid suite4 = new Suite4GeneratorAndGrid();
    private final Suite5MoldAndFabricators suite5 = new Suite5MoldAndFabricators();
    private final Suite6Executioner suite6 = new Suite6Executioner();
    private final Suite7QuencherAndCombat suite7 = new Suite7QuencherAndCombat();
    private final Suite8AlchemyAndPersistence suite8 = new Suite8AlchemyAndPersistence();

    private int activeSuite = 1;
    private int ticks = 0;
    private boolean finished = false;

    public AveraQaHarness(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, this::onServerTick);
    }

    private void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        checks.putMeta("mcVersion", System.getProperty("avera.qa.mcVersion", "unknown"));
        checks.putMeta("phase", phase);
        try {
            verifyProductionJars();
            QaPlatform.ensureDaytimeClear(server, level);
            QaChecks.setChunkRangeForced(level, 0, 5, 0, 5, true);

            if ("read".equals(phase)) {
                suite8.startRead(level, checks);
                server.tickRateManager().requestGameToSprint(500);
            } else {
                suite1.run(level, checks);
                activeSuite = 2;
                server.tickRateManager().requestGameToSprint(8_000);
            }
        } catch (Throwable t) {
            complete(server, t);
        }
    }

    private void verifyProductionJars() throws IOException {
        Path averaJar =
                ModList.get()
                        .getModContainerById("avera")
                        .orElseThrow(() -> new AssertionError("Mod 'avera' is not loaded"))
                        .getModInfo()
                        .getOwningFile()
                        .getFile()
                        .getFilePath();
        Path mheraJar =
                ModList.get()
                        .getModContainerById("mhera")
                        .orElseThrow(() -> new AssertionError("Mod 'mhera' is not loaded"))
                        .getModInfo()
                        .getOwningFile()
                        .getFile()
                        .getFilePath();
        String expectedAvera =
                System.getProperty("avera.qa.expectedAveraJar", averaJar.getFileName().toString());
        String expectedMhera =
                System.getProperty("avera.qa.expectedMheraJar", mheraJar.getFileName().toString());
        checks.putMeta("averaArtifact", averaJar.getFileName().toString());
        checks.putMeta("mheraArtifact", mheraJar.getFileName().toString());
        checks.check(
                phase + ".jar.avera_loaded_from_mods",
                Files.isSameFile(averaJar, Path.of("mods", expectedAvera)),
                averaJar.getFileName().toString());
        checks.check(
                phase + ".jar.mhera_loaded_from_mods",
                Files.isSameFile(mheraJar, Path.of("mods", expectedMhera)),
                mheraJar.getFileName().toString());
    }

    private void onServerTick(ServerTickEvent.Post event) {
        if (finished) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        ticks++;
        try {
            if ("read".equals(phase)) {
                if (suite8.tickRead(level, ticks, checks)) {
                    checks.check("read.world_saved", server.saveEverything(false, true, true));
                    complete(server, null);
                }
                return;
            }

            if (ticks > 7_500) {
                throw new AssertionError(
                        "Global QA write-phase tick budget exceeded at suite " + activeSuite);
            }

            if (activeSuite == 2 && !allForcedChunksEntityTicking(level)) {
                return;
            }

            boolean suiteDone =
                    switch (activeSuite) {
                        case 2 -> suite2.tick(level, ticks, checks);
                        case 3 -> suite3.tick(level, ticks, checks);
                        case 4 -> suite4.tick(level, ticks, checks);
                        case 5 -> suite5.tick(level, ticks, checks);
                        case 6 -> suite6.tick(level, ticks, checks);
                        case 7 -> suite7.tick(level, ticks, checks);
                        case 8 -> suite8.tickWrite(level, ticks, checks);
                        default -> true;
                    };

            if (suiteDone) {
                LOGGER.info("[avera-qa] Completed Suite {} at tick {}", activeSuite, ticks);
                activeSuite++;
                if (activeSuite > 8) {
                    checks.check("write.world_saved", server.saveEverything(false, true, true));
                    complete(server, null);
                }
            }
        } catch (Throwable t) {
            complete(server, t);
        }
    }

    private static boolean allForcedChunksEntityTicking(ServerLevel level) {
        for (int cx = 0; cx <= 5; cx++) {
            for (int cz = 0; cz <= 5; cz++) {
                if (!level.isPositionEntityTicking(
                        new net.minecraft.core.BlockPos(cx * 16 + 8, QaChecks.FLOOR_Y + 1, cz * 16 + 8))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void complete(MinecraftServer server, Throwable failure) {
        if (finished) {
            return;
        }
        finished = true;
        if (failure != null) {
            LOGGER.error(
                    "[avera-qa] Suite failed in phase {} at tick {}: {}",
                    phase,
                    ticks,
                    failure.toString(),
                    failure);
        } else {
            LOGGER.info(
                    "[avera-qa] Phase {} PASSED all {} checks in {} ticks",
                    phase,
                    checks.passedCount(),
                    ticks);
        }
        try {
            checks.writeReports(phase, ticks, failure);
        } catch (IOException e) {
            LOGGER.error("[avera-qa] Failed writing QA reports", e);
        } finally {
            server.halt(false);
        }
    }
}
