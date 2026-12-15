package com.advera.avera.platform;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.network.FuelSync;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachinePorts;
import com.machinera.mhera.access.ProcessingItemPort;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** NeoForge 26.x platform bindings for Advera. */
public final class AveraPlatform {

    private static final String NETWORK_VERSION = "4";
    private static final GameProfile EXECUTIONER_PROFILE =
            new GameProfile(
                    UUID.nameUUIDFromBytes(
                            "avera:high_voltage_executioner".getBytes(StandardCharsets.UTF_8)),
                    "[AdveraExecutioner]");

    private AveraPlatform() {}

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(
            String path) {
        return new CustomPacketPayload.Type<>(
                Identifier.fromNamespaceAndPath(AveraConstants.MOD_ID, path));
    }

    public static <T extends Block> DeferredBlock<T> registerBlock(
            DeferredRegister.Blocks blocks,
            String path,
            Function<BlockBehaviour.Properties, T> factory,
            Supplier<BlockBehaviour.Properties> properties) {
        return blocks.registerBlock(path, factory, properties);
    }

    public static <T extends Item> DeferredHolder<Item, T> registerItem(
            DeferredRegister.Items items,
            String path,
            Function<Item.Properties, T> factory,
            Supplier<Item.Properties> properties) {
        return items.registerItem(path, factory, properties);
    }

    public static DeferredHolder<Item, Item> registerSimpleItem(
            DeferredRegister.Items items, String path) {
        return items.registerSimpleItem(path);
    }

    public static <T extends BlockEntity> BlockEntityType<T> blockEntityType(
            BlockEntityType.BlockEntitySupplier<T> factory, Block... blocks) {
        return new BlockEntityType<>(factory, blocks);
    }

    public static <T extends Entity> EntityType<T> buildEntityType(
            String path, EntityType.Builder<T> builder) {
        return builder.build(
                ResourceKey.create(
                        Registries.ENTITY_TYPE,
                        Identifier.fromNamespaceAndPath(AveraConstants.MOD_ID, path)));
    }

    public static BlockBehaviour.Properties fluidNonSolid(BlockBehaviour.Properties properties) {
        return properties.noCollision();
    }

    /**
     * Creates a {@link FluidType} implementing smooth water-like swim physics so players and mobs
     * can swim, rise with jump, and climb out of custom Advera fluids on NeoForge 26.x instead of
     * freezing in {@code LivingEntity#travelInFluid}.
     */
    public static FluidType createFluidType(FluidProperties props) {
        boolean extinguishesFire = AveraConstants.HEALING_HOT_SPRING_PATH.equals(props.path());
        return new FluidType(
                FluidType.Properties.create()
                        .descriptionId("fluid_type.avera." + props.path())
                        .density(props.density())
                        .viscosity(props.viscosity())
                        .temperature(props.temperatureKelvin())
                        .lightLevel(props.lightLevel())
                        .canSwim(true)
                        .canExtinguish(extinguishesFire)
                        .canConvertToSource(false)) {
            @Override
            public boolean move(LivingEntity entity, Vec3 movementVector, double gravity) {
                return swimMove(entity, movementVector, gravity);
            }

            @Override
            public boolean move(
                    FluidState state, LivingEntity entity, Vec3 movementVector, double gravity) {
                return swimMove(entity, movementVector, gravity);
            }
        };
    }

    private static boolean swimMove(LivingEntity entity, Vec3 movementVector, double gravity) {
        double startY = entity.getY();
        boolean falling = entity.getDeltaMovement().y <= 0.0;
        float drag = entity.isSprinting() ? 0.9F : 0.8F;
        entity.moveRelative(0.02F, movementVector);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        Vec3 motion = entity.getDeltaMovement();
        if (entity.horizontalCollision && entity.onClimbable()) {
            motion = new Vec3(motion.x, 0.2, motion.z);
        }
        motion = motion.multiply(drag, 0.8, drag);
        Vec3 adjusted = entity.getFluidFallingAdjustedMovement(gravity, falling, motion);
        entity.setDeltaMovement(adjusted);
        if (entity.horizontalCollision
                && entity.level()
                        .noCollision(
                                entity,
                                entity.getBoundingBox()
                                        .move(
                                                adjusted.x,
                                                adjusted.y + 0.6 - entity.getY() + startY,
                                                adjusted.z))) {
            entity.setDeltaMovement(adjusted.x, 0.3, adjusted.z);
        }
        return true;
    }

    /** Register the catalog against the registry snapshot belonging to this reload. */
    public static void registerCatalogReloadListener(IEventBus gameBus, String path) {
        gameBus.addListener(
                AddServerReloadListenersEvent.class,
                event -> {
                    // BuiltInRegistries still contains the previous tag bindings during reload.
                    var conditions = event.getConditionContext();
                    var enchantments =
                            event.getRegistryAccess().lookup(Registries.ENCHANTMENT).stream()
                                    .flatMap(lookup -> lookup.listElementIds())
                                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
                    event.addListener(
                            Identifier.fromNamespaceAndPath(AveraConstants.MOD_ID, path),
                            new com.advera.avera.bridge.AveraDataLoader(
                                    id -> {
                                        var key = Identifier.tryParse(id);
                                        return key != null
                                                && enchantments.contains(
                                                        ResourceKey.create(
                                                                Registries.ENCHANTMENT, key));
                                    },
                                    id -> {
                                        var key = Identifier.tryParse(id);
                                        return key != null
                                                && !conditions
                                                        .getTag(TagKey.create(Registries.ITEM, key))
                                                        .isEmpty();
                                    }));
                });
    }

    /** Resolve a data-driven enchantment in the current server registry. */
    public static boolean enchantmentExists(
            net.minecraft.core.RegistryAccess registries, String id) {
        var key = Identifier.tryParse(id);
        return key != null
                && registries
                        .lookup(Registries.ENCHANTMENT)
                        .flatMap(
                                lookup ->
                                        lookup.get(ResourceKey.create(Registries.ENCHANTMENT, key)))
                        .isPresent();
    }

    public static void registerReloadListener(
            IEventBus gameBus, String path, ResourceManagerReloadListener listener) {
        gameBus.addListener(
                AddServerReloadListenersEvent.class,
                event ->
                        event.addListener(
                                Identifier.fromNamespaceAndPath(AveraConstants.MOD_ID, path),
                                listener));
    }

    public static void registerWrenchListener(IEventBus gameBus) {
        gameBus.addListener(
                EventPriority.LOW,
                PlayerInteractEvent.RightClickBlock.class,
                event -> {
                    if (event.isCanceled() || event.getUseBlock() == TriState.FALSE) {
                        return;
                    }
                    var level = event.getLevel();
                    var pos = event.getPos();
                    var state = level.getBlockState(pos);
                    if (!AveraWrenchHelper.isAveraWrenchTarget(state.getBlock())) {
                        return;
                    }
                    if (AveraWrenchHelper.tryHandleThirdPartyWrench(
                            state.getBlock(),
                            state,
                            level,
                            pos,
                            event.getEntity(),
                            event.getHand(),
                            event.getFace())) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerCapabilities(
            IEventBus modBus, List<Supplier<? extends BlockEntityType<?>>> beTypes) {
        modBus.addListener(
                RegisterCapabilitiesEvent.class,
                event -> {
                    for (var supplier : beTypes) {
                        BlockEntityType type = supplier.get();
                        event.registerBlockEntity(
                                Capabilities.Energy.BLOCK,
                                type,
                                (be, side) ->
                                        be instanceof com.machinera.mhera.power.WorldPowerPort
                                                ? MachinePorts.energy(be, side)
                                                : null);
                        event.registerBlockEntity(
                                Capabilities.Item.BLOCK,
                                type,
                                (be, side) -> {
                                    if (!(be instanceof AveraCapabilityProvider provider)) {
                                        return null;
                                    }
                                    var slots = provider.itemCapabilitySlots(side);
                                    if (slots == null) {
                                        return null;
                                    }
                                    if (provider.usesMachineAccess()) {
                                        if (!MachineAccess.connects(be, side)) {
                                            return null;
                                        }
                                        return MachinePorts.item(
                                                be, side, new ProcessingItemPort(slots, side));
                                    }
                                    return new ProcessingItemPort(slots, side);
                                });
                        event.registerBlockEntity(
                                Capabilities.Fluid.BLOCK,
                                type,
                                (be, side) -> {
                                    if (!(be instanceof AveraCapabilityProvider provider)) {
                                        return null;
                                    }
                                    var view = provider.fluidCapabilityTank(side);
                                    if (view == null || view.tankCount() <= 0) {
                                        return null;
                                    }
                                    if (provider.usesMachineAccess()) {
                                        if (!MachineAccess.connects(be, side)) {
                                            return null;
                                        }
                                        return MachinePorts.fluid(be, side, new TankHandler(view));
                                    }
                                    return new TankHandler(view);
                                });
                    }
                    // Named cell item fluid capabilities are registered automatically by Machinera
                    // >= 3.0.0's TransportPlatform for all cells registered via CellFamily.
                });
    }

    /** Register the optional generator display channel. */
    public static void registerFuelSync(IEventBus modBus, boolean client) {
        modBus.addListener(
                RegisterPayloadHandlersEvent.class,
                event ->
                        event.registrar("1")
                                .optional()
                                .executesOn(HandlerThread.MAIN)
                                .playToClient(FuelSync.TYPE, FuelSync.CODEC));
        if (client) ClientFuelHandler.install(modBus);
    }

    private static final class ClientFuelHandler {
        static void install(IEventBus modBus) {
            modBus.addListener(
                    net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent
                            .class,
                    event -> event.register(FuelSync.TYPE, HandlerThread.MAIN, FuelSync::handle));
        }
    }

    public static <T extends CustomPacketPayload> void registerServerboundPayload(
            IEventBus modBus,
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler) {
        modBus.addListener(
                RegisterPayloadHandlersEvent.class,
                event -> {
                    var registrar = event.registrar(NETWORK_VERSION).executesOn(HandlerThread.MAIN);
                    registrar.playToServer(type, codec, handler);
                });
    }

    public static boolean isModLoaded(String modId) {
        return modId != null && !modId.isBlank() && ModList.get().isLoaded(modId);
    }

    public static Item findItem(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        var key = Identifier.tryParse(id);
        return key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
    }

    public static boolean itemExists(String id) {
        if (id == null || id.isEmpty()) {
            return false;
        }
        var key = Identifier.tryParse(id);
        return key != null && BuiltInRegistries.ITEM.containsKey(key);
    }

    public static boolean entityExists(String id) {
        if (id == null || id.isEmpty()) {
            return false;
        }
        var key = Identifier.tryParse(id);
        return key != null && BuiltInRegistries.ENTITY_TYPE.containsKey(key);
    }

    public static boolean fluidExists(String id) {
        if (id == null || id.isEmpty()) {
            return false;
        }
        var key = Identifier.tryParse(id);
        if (key == null || !BuiltInRegistries.FLUID.containsKey(key)) {
            return false;
        }
        return BuiltInRegistries.FLUID.getOptional(key).map(f -> f != Fluids.EMPTY).orElse(false);
    }

    public static boolean itemTagHasEntries(String tagId) {
        if (tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = Identifier.tryParse(raw);
        if (key == null) {
            return false;
        }
        var tagKey = TagKey.create(Registries.ITEM, key);
        var opt = BuiltInRegistries.ITEM.get(tagKey);
        return opt.map(set -> set.size() > 0).orElse(true);
    }

    public static List<ItemStack> resolveTagExamples(String tagId) {
        if (tagId == null || tagId.isEmpty()) {
            return List.of();
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = Identifier.tryParse(raw);
        if (key == null) {
            return List.of();
        }
        var tagKey = TagKey.create(Registries.ITEM, key);
        var opt = BuiltInRegistries.ITEM.get(tagKey);
        if (opt.isEmpty()) {
            return List.of();
        }
        var list = new ArrayList<ItemStack>();
        for (var holder : opt.get()) {
            list.add(new ItemStack(holder.value()));
        }
        return list;
    }

    public static ItemStack itemStack(String id, int count) {
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        Item item = findItem(id);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    public static Fluid findFluid(String id) {
        if (id == null || id.isEmpty()) {
            return Fluids.EMPTY;
        }
        var key = Identifier.tryParse(id);
        return key == null
                ? Fluids.EMPTY
                : BuiltInRegistries.FLUID.getOptional(key).orElse(Fluids.EMPTY);
    }

    public static FluidStack fluidStack(String id, int amount) {
        if (amount <= 0) {
            return FluidStack.EMPTY;
        }
        Fluid fluid = findFluid(id);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public static String itemId(ItemStack stack) {
        return stack == null || stack.isEmpty()
                ? ""
                : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String fluidId(Fluid fluid) {
        return fluid == null || fluid == Fluids.EMPTY
                ? ""
                : BuiltInRegistries.FLUID.getKey(fluid).toString();
    }

    public static String fluidId(FluidStack stack) {
        return stack == null || stack.isEmpty() ? "" : fluidId(stack.getFluid());
    }

    public static String entityId(Entity entity) {
        return entity == null
                ? ""
                : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
    }

    public static int fluidRegistryId(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        return fluid == Fluids.EMPTY ? 0 : BuiltInRegistries.FLUID.getId(fluid);
    }

    public static String fluidIdByRegistryId(int numericId) {
        if (numericId <= 0) {
            return "";
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(numericId);
        return fluid == null || fluid == Fluids.EMPTY ? "" : fluidId(fluid);
    }

    public static Component fluidDisplayName(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        if (fluid == Fluids.EMPTY) {
            return Component.translatable("gui.avera.fluid.empty", 0);
        }
        return fluid.getFluidType().getDescription();
    }

    public static boolean hasItemTag(ItemStack stack, String tagId) {
        if (stack == null || stack.isEmpty() || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = Identifier.tryParse(raw);
        return key != null && stack.is(TagKey.create(Registries.ITEM, key));
    }

    public static boolean hasFluidTag(Fluid fluid, String tagId) {
        if (fluid == null || fluid == Fluids.EMPTY || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = Identifier.tryParse(raw);
        return key != null && fluid.defaultFluidState().is(TagKey.create(Registries.FLUID, key));
    }

    public static boolean hasEntityTag(Entity entity, String tagId) {
        if (entity == null || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = Identifier.tryParse(raw);
        return key != null
                && entity.getType()
                        .builtInRegistryHolder()
                        .is(TagKey.create(Registries.ENTITY_TYPE, key));
    }

    public static boolean isTamedOrOwned(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.TamableAnimal tamable
                && tamable.isTame()) {
            return true;
        }
        if (entity instanceof net.minecraft.world.entity.OwnableEntity ownable) {
            return ownable.getOwnerReference() != null || ownable.getOwner() != null;
        }
        return false;
    }

    public static boolean isPlayerCreatedIronGolem(Entity entity) {
        return entity instanceof net.minecraft.world.entity.animal.golem.IronGolem golem
                && golem.isPlayerCreated();
    }

    public static boolean isUndead(LivingEntity entity) {
        return entity != null && entity.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD);
    }

    public static String dimensionId(Level level) {
        return level == null ? "" : level.dimension().identifier().toString();
    }

    public static void applyStatusEffect(
            LivingEntity entity,
            String effectId,
            int durationTicks,
            int amplifier,
            boolean ambient,
            boolean visible) {
        if (entity == null || effectId == null || effectId.isBlank() || durationTicks < 1) {
            return;
        }
        var key = Identifier.tryParse(effectId);
        if (key == null) {
            return;
        }
        BuiltInRegistries.MOB_EFFECT
                .get(key)
                .ifPresent(
                        holder ->
                                entity.addEffect(
                                        new MobEffectInstance(
                                                holder,
                                                durationTicks,
                                                Math.max(0, amplifier),
                                                ambient,
                                                visible)));
    }

    /**
     * Scans {@code data/<any_namespace>/avera_data/<subFolder>/*.json} across all loaded mod files.
     */
    public static void scanAllModAveraData(String subFolder, BiConsumer<String, String> consumer) {
        if (subFolder == null || subFolder.isBlank() || consumer == null) {
            return;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (var modFileInfo : ModList.get().getModFiles()) {
            var modFile = modFileInfo.getFile();
            try {
                Path filePath = modFile.getFilePath();
                if (filePath != null && Files.isRegularFile(filePath)) {
                    scanZipForAveraData(filePath, subFolder, seen, consumer);
                } else if (filePath != null && Files.isDirectory(filePath)) {
                    Path dataDir = filePath.resolve("data");
                    if (Files.isDirectory(dataDir)) {
                        scanDataRootPath(dataDir, subFolder, seen, consumer);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        ClassLoader cl = AveraPlatform.class.getClassLoader();
        if (cl != null) {
            Set<String> namespaces = new LinkedHashSet<>();
            namespaces.add(AveraConstants.MOD_ID);
            for (var modInfo : ModList.get().getMods()) {
                namespaces.add(modInfo.getModId());
            }
            for (String ns : namespaces) {
                scanClasspathFolder(cl, ns, subFolder, seen, consumer);
            }
        }
    }

    private static void scanDataRootPath(
            Path dataRoot, String subFolder, Set<String> seen, BiConsumer<String, String> consumer)
            throws IOException {
        try (var nsStream = Files.list(dataRoot)) {
            for (Path nsDir : nsStream.toList()) {
                if (!Files.isDirectory(nsDir)) {
                    continue;
                }
                String ns = nsDir.getFileName().toString();
                Path targetDir = nsDir.resolve("avera_data").resolve(subFolder);
                if (!Files.isDirectory(targetDir)) {
                    continue;
                }
                try (var walk = Files.walk(targetDir)) {
                    for (Path file : walk.toList()) {
                        if (!Files.isRegularFile(file)) {
                            continue;
                        }
                        String rel = targetDir.relativize(file).toString().replace('\\', '/');
                        if (!rel.endsWith(".json")) {
                            continue;
                        }
                        String stem = rel.substring(0, rel.length() - 5);
                        String id = ns + ":" + stem;
                        if (seen.add(id)) {
                            consumer.accept(id, Files.readString(file, StandardCharsets.UTF_8));
                        }
                    }
                }
            }
        }
    }

    private static void scanZipForAveraData(
            Path jarPath, String subFolder, Set<String> seen, BiConsumer<String, String> consumer) {
        String needle = "/avera_data/" + subFolder + "/";
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (!name.startsWith("data/") || !name.endsWith(".json")) {
                    continue;
                }
                int idx = name.indexOf(needle);
                if (idx <= 5) {
                    continue;
                }
                String ns = name.substring(5, idx);
                if (ns.contains("/")) {
                    continue;
                }
                String rel = name.substring(idx + needle.length());
                String stem = rel.substring(0, rel.length() - 5);
                String id = ns + ":" + stem;
                if (seen.add(id)) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        consumer.accept(id, new String(in.readAllBytes(), StandardCharsets.UTF_8));
                    }
                }
            }
        } catch (IOException ignored) {
        }
    }

    private static void scanClasspathFolder(
            ClassLoader cl,
            String ns,
            String subFolder,
            Set<String> seen,
            BiConsumer<String, String> consumer) {
        String resourceDir = "data/" + ns + "/avera_data/" + subFolder;
        try {
            var urls = cl.getResources(resourceDir);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                String protocol = url.getProtocol();
                if ("file".equals(protocol) || "union".equals(protocol)) {
                    try {
                        Path dir =
                                "file".equals(protocol)
                                        ? Path.of(url.toURI())
                                        : Path.of(URI.create(url.toString()));
                        if (Files.isDirectory(dir)) {
                            try (var walk = Files.walk(dir)) {
                                for (Path p : walk.toList()) {
                                    if (!Files.isRegularFile(p)) continue;
                                    String rel = dir.relativize(p).toString().replace('\\', '/');
                                    if (!rel.endsWith(".json")) continue;
                                    String id = ns + ":" + rel.substring(0, rel.length() - 5);
                                    if (seen.add(id)) {
                                        consumer.accept(
                                                id, Files.readString(p, StandardCharsets.UTF_8));
                                    }
                                }
                            }
                        }
                    } catch (Exception ignored) {
                    }
                } else if ("jar".equals(protocol)) {
                    JarURLConnection conn = (JarURLConnection) url.openConnection();
                    String prefix = resourceDir + "/";
                    try (var jar = conn.getJarFile()) {
                        var entries = jar.entries();
                        while (entries.hasMoreElements()) {
                            var entry = entries.nextElement();
                            String name = entry.getName();
                            if (!entry.isDirectory()
                                    && name.startsWith(prefix)
                                    && name.endsWith(".json")) {
                                String rel = name.substring(prefix.length());
                                String id = ns + ":" + rel.substring(0, rel.length() - 5);
                                if (seen.add(id)) {
                                    try (InputStream in = jar.getInputStream(entry)) {
                                        consumer.accept(
                                                id,
                                                new String(
                                                        in.readAllBytes(), StandardCharsets.UTF_8));
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static boolean isDaytime(ServerLevel level) {
        return level.isBrightOutside();
    }

    public static void sendActionBar(Player player, Component message) {
        player.sendOverlayMessage(message);
    }

    public static void addCooldown(Player player, ItemStack stack, int ticks) {
        if (player != null && !stack.isEmpty() && ticks > 0) {
            player.getCooldowns().addCooldown(stack, ticks);
        }
    }

    public static void openMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        player.openMenu(provider, buf -> buf.writeBlockPos(pos));
    }

    public static FakePlayer getFakePlayer(ServerLevel level) {
        return FakePlayerFactory.get(level, EXECUTIONER_PROFILE);
    }

    public static DamageSource damageSource(
            ServerLevel level, String damageTypeId, Entity directEntity, Entity causingEntity) {
        var key = Identifier.tryParse(damageTypeId);
        if (key != null) {
            var reg = level.registryAccess().lookup(Registries.DAMAGE_TYPE);
            if (reg.isPresent()) {
                var holder = reg.get().get(ResourceKey.create(Registries.DAMAGE_TYPE, key));
                if (holder.isPresent()) {
                    if (directEntity != null || causingEntity != null) {
                        return new DamageSource(holder.get(), directEntity, causingEntity);
                    }
                    return new DamageSource(holder.get());
                }
            }
        }
        return level.damageSources().magic();
    }

    public static boolean hurtEntity(
            LivingEntity target, ServerLevel level, DamageSource source, float amount) {
        return target.hurtServer(level, source, amount);
    }

    /**
     * Temporarily immobilizes a mob currently acted upon by the High-Voltage Executioner so it
     * cannot walk, jump, or fly out of the 3x3x2 strike zone while the machine is powered.
     */
    public static void applyExecutionerImmobilize(LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return;
        }
        Vec3 motion = target.getDeltaMovement();
        double clampedY = motion.y > 0.0 ? 0.0 : motion.y;
        if (Math.abs(motion.x) > 1.0E-4 || Math.abs(motion.z) > 1.0E-4 || motion.y > 0.0) {
            target.setDeltaMovement(0.0, clampedY, 0.0);
            target.hurtMarked = true;
        }
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setJumping(false);
        }
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 127, true, false, false));
    }

    public static boolean spawnEntity(ServerLevel level, String entityId, BlockPos pos) {
        return spawnEntityReturning(level, entityId, pos) != null;
    }

    public static Entity spawnEntityReturning(ServerLevel level, String entityId, BlockPos pos) {
        var key = Identifier.tryParse(entityId);
        if (key == null) {
            return null;
        }
        var opt = BuiltInRegistries.ENTITY_TYPE.getOptional(key);
        if (opt.isEmpty()) {
            return null;
        }
        Entity entity = opt.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (entity == null) {
            return null;
        }
        entity.setPos(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(pos),
                    EntitySpawnReason.SPAWN_ITEM_USE,
                    null);
            mob.setPersistenceRequired();
        }
        return level.addFreshEntity(entity) ? entity : null;
    }

    public static int enchantmentLevel(Level level, ItemStack stack, String enchantId) {
        if (level == null
                || stack == null
                || stack.isEmpty()
                || enchantId == null
                || enchantId.isBlank()) {
            return 0;
        }
        var key = Identifier.tryParse(enchantId);
        if (key == null) {
            return 0;
        }
        var lookupOpt = level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookupOpt.isEmpty()) {
            return 0;
        }
        var holderOpt = lookupOpt.get().get(ResourceKey.create(Registries.ENCHANTMENT, key));
        if (holderOpt.isEmpty()) {
            return 0;
        }
        Holder<Enchantment> holder = holderOpt.get();
        DataComponentType<ItemEnchantments> comp = enchantmentComponentType(stack);
        ItemEnchantments enchants = stack.getOrDefault(comp, ItemEnchantments.EMPTY);
        return enchants.getLevel(holder);
    }

    public static boolean setEnchantmentLevel(
            Level level, ItemStack stack, String enchantId, int newLevel) {
        if (level == null
                || stack == null
                || stack.isEmpty()
                || enchantId == null
                || enchantId.isBlank()) {
            return false;
        }
        var key = Identifier.tryParse(enchantId);
        if (key == null) {
            return false;
        }
        var lookupOpt = level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookupOpt.isEmpty()) {
            return false;
        }
        var holderOpt = lookupOpt.get().get(ResourceKey.create(Registries.ENCHANTMENT, key));
        if (holderOpt.isEmpty()) {
            return false;
        }
        DataComponentType<ItemEnchantments> comp = enchantmentComponentType(stack);
        ItemEnchantments current = stack.getOrDefault(comp, ItemEnchantments.EMPTY);
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(current);
        mutable.set(holderOpt.get(), Math.max(0, newLevel));
        stack.set(comp, mutable.toImmutable());
        return true;
    }

    public static List<EnchantmentEntry> listItemEnchantments(Level level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty()) {
            return List.of();
        }
        DataComponentType<ItemEnchantments> comp = enchantmentComponentType(stack);
        ItemEnchantments enchants = stack.getOrDefault(comp, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) {
            return List.of();
        }
        var forbiddenTag =
                TagKey.create(
                        Registries.ENCHANTMENT,
                        Identifier.fromNamespaceAndPath(
                                AveraConstants.MOD_ID, "upgrade_forbidden_enchantments"));
        var list = new ArrayList<EnchantmentEntry>();
        for (var entry : enchants.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int lvl = entry.getIntValue();
            String id = holder.unwrapKey().map(k -> k.identifier().toString()).orElse("");
            if (id.isEmpty()) {
                continue;
            }
            Enchantment value = holder.value();
            list.add(
                    new EnchantmentEntry(
                            id,
                            value.description(),
                            lvl,
                            value.getMaxLevel(),
                            holder.is(forbiddenTag)));
        }
        list.sort((a, b) -> a.id().compareTo(b.id()));
        return list;
    }

    private static DataComponentType<ItemEnchantments> enchantmentComponentType(ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK)
                ? DataComponents.STORED_ENCHANTMENTS
                : DataComponents.ENCHANTMENTS;
    }

    public static boolean isDrainableContainer(ItemStack stack, Predicate<String> fluidFilter) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        var scratch = new SimpleContainer(stack.copyWithCount(1));
        var handler =
                ItemAccess.forHandlerIndex(VanillaContainerWrapper.of(scratch), 0)
                        .getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) {
            return false;
        }
        for (int i = 0; i < handler.size(); i++) {
            var res = handler.getResource(i);
            if (!res.isEmpty()
                    && res.getComponentsPatch().isEmpty()
                    && handler.getAmountAsLong(i) > 0
                    && fluidFilter.test(fluidId(res.toStack(1)))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isFillableContainer(ItemStack stack, String fluidId) {
        if (stack == null || stack.isEmpty() || fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        var probe = fluidStack(fluidId, CellFamily.CAPACITY);
        if (probe.isEmpty()) {
            return false;
        }
        var scratch = new SimpleContainer(stack.copyWithCount(1));
        var handler =
                ItemAccess.forHandlerIndex(VanillaContainerWrapper.of(scratch), 0)
                        .getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) {
            return false;
        }
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            return handler.insert(FluidResource.of(probe), CellFamily.CAPACITY, tx) > 0;
        }
    }

    public static AveraFluidContainerResult drainFluidContainer(
            ItemStack containerStack, Predicate<String> fluidFilter, int maxSpaceMb) {
        if (containerStack == null || containerStack.isEmpty() || maxSpaceMb <= 0) {
            return null;
        }
        var scratch = new SimpleContainer(containerStack.copyWithCount(1));
        var handler =
                ItemAccess.forHandlerIndex(VanillaContainerWrapper.of(scratch), 0)
                        .getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) {
            return null;
        }
        String matchedId = "";
        int totalAmount = 0;
        for (int i = 0; i < handler.size(); i++) {
            var res = handler.getResource(i);
            int amt = handler.getAmountAsInt(i);
            if (res.isEmpty() || amt <= 0) {
                continue;
            }
            if (!res.getComponentsPatch().isEmpty()) {
                return null;
            }
            String fid = fluidId(res.toStack(1));
            if (!fluidFilter.test(fid)) {
                return null;
            }
            if (matchedId.isEmpty()) {
                matchedId = fid;
            } else if (!matchedId.equals(fid)) {
                return null;
            }
            totalAmount += amt;
        }
        if (matchedId.isEmpty() || totalAmount <= 0 || totalAmount > maxSpaceMb) {
            return null;
        }
        var expected = FluidResource.of(fluidStack(matchedId, totalAmount));
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            int extracted = handler.extract(expected, totalAmount, tx);
            if (extracted != totalAmount) {
                return null;
            }
            tx.commit();
            return new AveraFluidContainerResult(scratch.getItem(0).copy(), matchedId, totalAmount);
        }
    }

    public static AveraFluidContainerResult fillFluidContainer(
            ItemStack containerStack, String fluidId, int availableMb) {
        if (containerStack == null
                || containerStack.isEmpty()
                || fluidId == null
                || fluidId.isEmpty()
                || availableMb <= 0) {
            return null;
        }
        boolean requireFullUnit =
                containerStack.getItem() instanceof CellItem || containerStack.is(Items.BUCKET);
        if (requireFullUnit && availableMb < CellFamily.CAPACITY) {
            return null;
        }
        int offer = requireFullUnit ? CellFamily.CAPACITY : availableMb;
        var fluid = fluidStack(fluidId, offer);
        if (fluid.isEmpty()) {
            return null;
        }
        var scratch = new SimpleContainer(containerStack.copyWithCount(1));
        var handler =
                ItemAccess.forHandlerIndex(VanillaContainerWrapper.of(scratch), 0)
                        .getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) {
            return null;
        }
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            int filled = handler.insert(FluidResource.of(fluid), offer, tx);
            if (filled <= 0 || (requireFullUnit && filled != CellFamily.CAPACITY)) {
                return null;
            }
            tx.commit();
            return new AveraFluidContainerResult(scratch.getItem(0).copy(), fluidId, filled);
        }
    }

    public static boolean interactPlayerFluid(
            BlockEntity be,
            Player player,
            InteractionHand hand,
            Direction side,
            AveraFluidTankView view) {
        if (view == null || view.tankCount() <= 0) {
            return false;
        }
        var itemHandler =
                ItemAccess.forPlayerInteraction(player, hand)
                        .getCapability(Capabilities.Fluid.ITEM);
        if (itemHandler == null) {
            return false;
        }
        if (!(be.getLevel() instanceof ServerLevel)) {
            return canClientAttemptFluidExchange(itemHandler, view);
        }
        return FluidUtil.interactWithFluidHandler(
                player, hand, be.getBlockPos(), new TankHandler(view));
    }

    private static boolean canClientAttemptFluidExchange(
            ResourceHandler<FluidResource> itemHandler, AveraFluidTankView view) {
        boolean itemHasFluid = false;
        for (int i = 0; i < itemHandler.size(); i++) {
            var res = itemHandler.getResource(i);
            if (!res.isEmpty() && itemHandler.getAmountAsLong(i) > 0L) {
                itemHasFluid = true;
                if (view.allowsInput() && res.getComponentsPatch().isEmpty()) {
                    String fid = fluidId(res.toStack(1));
                    for (int t = 0; t < view.tankCount(); t++) {
                        if (view.acceptsFluid(t, fid)) {
                            return true;
                        }
                    }
                }
            }
        }
        return !itemHasFluid && view.allowsOutput();
    }

    public static int pushItemToNeighbor(
            ServerLevel level, BlockPos neighborPos, Direction targetFace, ItemStack stack) {
        if (stack.isEmpty() || !level.hasChunkAt(neighborPos)) {
            return 0;
        }
        var handler = level.getCapability(Capabilities.Item.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return 0;
        }
        try (var tx = Transaction.openRoot()) {
            int accepted =
                    ResourceHandlerUtil.insertStacking(
                            handler, ItemResource.of(stack), stack.getCount(), tx);
            if (accepted > 0) {
                tx.commit();
            }
            return accepted;
        }
    }

    public static ItemStack pullItemFromNeighbor(
            ServerLevel level,
            BlockPos neighborPos,
            Direction targetFace,
            int maxAmount,
            Predicate<ItemStack> filter) {
        if (maxAmount <= 0 || !level.hasChunkAt(neighborPos)) {
            return ItemStack.EMPTY;
        }
        var handler = level.getCapability(Capabilities.Item.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (resource.isEmpty() || handler.getAmountAsLong(slot) <= 0L) {
                continue;
            }
            ItemStack probe = resource.toStack(1);
            if (!filter.test(probe)) {
                continue;
            }
            int capped = Math.min(maxAmount, probe.getMaxStackSize());
            if (capped <= 0) {
                continue;
            }
            try (var tx = Transaction.openRoot()) {
                int extracted = handler.extract(slot, resource, capped, tx);
                if (extracted > 0) {
                    tx.commit();
                    return resource.toStack(extracted);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public static int pushFluidToNeighbor(
            ServerLevel level,
            BlockPos neighborPos,
            Direction targetFace,
            String fluidId,
            int amount) {
        if (amount <= 0 || fluidId == null || fluidId.isEmpty() || !level.hasChunkAt(neighborPos)) {
            return 0;
        }
        var handler = level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return 0;
        }
        var resource = FluidResource.of(fluidStack(fluidId, amount));
        if (resource.isEmpty()) {
            return 0;
        }
        try (var tx = Transaction.openRoot()) {
            int accepted = handler.insert(resource, amount, tx);
            if (accepted > 0) {
                tx.commit();
            }
            return accepted;
        }
    }

    public static AveraFluidContainerResult pullFluidFromNeighbor(
            ServerLevel level,
            BlockPos neighborPos,
            Direction targetFace,
            Predicate<String> fluidFilter,
            int maxAmount) {
        if (maxAmount <= 0 || !level.hasChunkAt(neighborPos)) {
            return null;
        }
        var handler = level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return null;
        }
        try (var tx = Transaction.openRoot()) {
            var batch =
                    ResourceHandlerUtil.extractFirst(
                            handler,
                            resource ->
                                    resource.getComponentsPatch().isEmpty()
                                            && fluidFilter.test(fluidId(resource.toStack(1))),
                            maxAmount,
                            tx);
            if (batch == null) {
                return null;
            }
            tx.commit();
            return new AveraFluidContainerResult(
                    ItemStack.EMPTY, fluidId(batch.resource().toStack(1)), batch.amount());
        }
    }

    private static final class TankHandler extends SnapshotJournal<AveraFluidTankView.Snapshot>
            implements ResourceHandler<FluidResource> {

        private final AveraFluidTankView view;

        TankHandler(AveraFluidTankView view) {
            this.view = view;
        }

        @Override
        protected AveraFluidTankView.Snapshot createSnapshot() {
            return view.captureSnapshot();
        }

        @Override
        protected void revertToSnapshot(AveraFluidTankView.Snapshot snapshot) {
            view.restoreSnapshot(snapshot);
        }

        @Override
        protected void onRootCommit(AveraFluidTankView.Snapshot snapshot) {
            view.markChanged();
        }

        @Override
        public int size() {
            return view.tankCount();
        }

        @Override
        public FluidResource getResource(int slot) {
            String fid = view.fluidId(slot);
            int amt = view.fluidAmount(slot);
            return fid.isEmpty() || amt <= 0
                    ? FluidResource.EMPTY
                    : FluidResource.of(fluidStack(fid, amt));
        }

        @Override
        public long getAmountAsLong(int slot) {
            return view.fluidAmount(slot);
        }

        @Override
        public long getCapacityAsLong(int slot, FluidResource resource) {
            return view.tankCapacity(slot);
        }

        @Override
        public boolean isValid(int slot, FluidResource resource) {
            return view.allowsInput()
                    && !resource.isEmpty()
                    && resource.getComponentsPatch().isEmpty()
                    && view.acceptsFluid(slot, fluidId(resource.toStack(1)));
        }

        @Override
        public int insert(
                int slot, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isValid(slot, resource) || amount <= 0) {
                return 0;
            }
            String fid = fluidId(resource.toStack(1));
            int accepted = view.fillFluid(slot, fid, amount, true);
            if (accepted > 0) {
                updateSnapshots(transaction);
                return view.fillFluid(slot, fid, accepted, false);
            }
            return 0;
        }

        @Override
        public int extract(
                int slot, FluidResource resource, int amount, TransactionContext transaction) {
            if (!view.allowsOutput() || resource.isEmpty() || amount <= 0) {
                return 0;
            }
            if (!resource.equals(getResource(slot))) {
                return 0;
            }
            String fid = fluidId(resource.toStack(1));
            int drained = view.drainFluid(slot, fid, amount, true);
            if (drained > 0) {
                updateSnapshots(transaction);
                return view.drainFluid(slot, fid, drained, false);
            }
            return 0;
        }
    }
}
