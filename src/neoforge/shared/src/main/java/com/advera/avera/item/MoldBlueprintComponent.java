package com.advera.avera.item;

import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.mold.MoldTypeRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * NeoForge Data Component ({@code avera:mold_blueprint}) storing a sanitized {@link MoldBlueprint}.
 *
 * <p>Stores strictly {@code target}, {@code category}, {@code durability_kind}, {@code max_uses},
 * and {@code remaining_uses}—never enchantments or arbitrary NBT.
 */
public record MoldBlueprintComponent(
        String target, String category, String durabilityKind, int maxUses, int remainingUses) {

    public static final Codec<MoldBlueprintComponent> CODEC =
            RecordCodecBuilder.create(
                    inst ->
                            inst.group(
                                            Codec.STRING
                                                    .fieldOf("target")
                                                    .forGetter(MoldBlueprintComponent::target),
                                            Codec.STRING
                                                    .optionalFieldOf("category", "casting")
                                                    .forGetter(MoldBlueprintComponent::category),
                                            Codec.STRING
                                                    .optionalFieldOf("durability_kind", "infinite")
                                                    .forGetter(
                                                            MoldBlueprintComponent::durabilityKind),
                                            Codec.INT
                                                    .optionalFieldOf("max_uses", 0)
                                                    .forGetter(MoldBlueprintComponent::maxUses),
                                            Codec.INT
                                                    .optionalFieldOf("remaining_uses", 0)
                                                    .forGetter(
                                                            MoldBlueprintComponent::remainingUses))
                                    .apply(inst, MoldBlueprintComponent::new));

    public static final StreamCodec<ByteBuf, MoldBlueprintComponent> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8,
                    MoldBlueprintComponent::target,
                    ByteBufCodecs.STRING_UTF8,
                    MoldBlueprintComponent::category,
                    ByteBufCodecs.STRING_UTF8,
                    MoldBlueprintComponent::durabilityKind,
                    ByteBufCodecs.VAR_INT,
                    MoldBlueprintComponent::maxUses,
                    ByteBufCodecs.VAR_INT,
                    MoldBlueprintComponent::remainingUses,
                    MoldBlueprintComponent::new);

    public static MoldBlueprintComponent fromBlueprint(MoldBlueprint blueprint) {
        return new MoldBlueprintComponent(
                blueprint.targetItemId(),
                blueprint.moldTypeId(),
                blueprint.durabilityKind().serializedName(),
                blueprint.maxUses(),
                blueprint.remainingUses());
    }

    public MoldBlueprint toBlueprint() {
        MoldCategory cat =
                MoldTypeRegistry.findById(category)
                        .map(MoldType::toLegacyCategory)
                        .orElse(
                                "assembling".equalsIgnoreCase(category)
                                        ? MoldCategory.ASSEMBLING
                                        : MoldCategory.CASTING);
        MoldDurabilityKind kind =
                "fragile_artifact".equalsIgnoreCase(durabilityKind)
                        ? MoldDurabilityKind.FRAGILE_ARTIFACT
                        : MoldDurabilityKind.INFINITE;
        int max = kind == MoldDurabilityKind.FRAGILE_ARTIFACT ? Math.max(1, maxUses) : 0;
        int rem =
                kind == MoldDurabilityKind.FRAGILE_ARTIFACT
                        ? Math.max(0, Math.min(max, remainingUses))
                        : 0;
        return new MoldBlueprint(target, cat, kind, max, rem, category);
    }
}
