package com.advera.avera.item;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Casting / Assembly mold item (infinite or fragile artifact variant) storing a strictly sanitized
 * {@link MoldBlueprint} in NBT under {@code avera:mold_blueprint}.
 *
 * <p>Fragile molds display a durability bar reflecting remaining uses and unconditionally forbid
 * enchanting, mending, and anvil repair.
 */
public class MoldItem extends Item {

    public static final String NBT_BLUEPRINT = AveraConstants.MOLD_BLUEPRINT_COMPONENT_ID;
    private static final String KEY_TARGET = "target";
    private static final String KEY_CATEGORY = "category";
    private static final String KEY_DURABILITY_KIND = "durability_kind";
    private static final String KEY_MAX_USES = "max_uses";
    private static final String KEY_REMAINING_USES = "remaining_uses";

    private final MoldCategory category;
    private final MoldDurabilityKind durabilityKind;

    public MoldItem(
            MoldCategory category, MoldDurabilityKind durabilityKind, Properties properties) {
        super(properties.stacksTo(1));
        this.category = category;
        this.durabilityKind = durabilityKind;
    }

    public MoldCategory category() {
        return category;
    }

    public MoldDurabilityKind durabilityKind() {
        return durabilityKind;
    }

    public boolean isFragile() {
        return durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT;
    }

    /**
     * Writes a strictly sanitized {@link MoldBlueprint} to a mold stack, stripping all other NBT.
     */
    public static ItemStack createStack(MoldBlueprint blueprint) {
        Item moldItem = AveraBridgePlatform.findItem(blueprint.moldItemId());
        if (moldItem == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(moldItem, 1);
        writeBlueprint(stack, blueprint);
        return stack;
    }

    public static void writeBlueprint(ItemStack stack, MoldBlueprint blueprint) {
        CompoundTag root = new CompoundTag();
        CompoundTag bp = new CompoundTag();
        bp.putString(KEY_TARGET, blueprint.targetItemId());
        bp.putString(KEY_CATEGORY, blueprint.moldTypeId());
        bp.putString(KEY_DURABILITY_KIND, blueprint.durabilityKind().name().toLowerCase());
        if (blueprint.isFragile()) {
            bp.putInt(KEY_MAX_USES, blueprint.maxUses());
            bp.putInt(KEY_REMAINING_USES, blueprint.remainingUses());
        }
        root.put(NBT_BLUEPRINT, bp);
        stack.setTag(root);
    }

    public static Optional<MoldBlueprint> readBlueprint(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(NBT_BLUEPRINT)) {
            return Optional.empty();
        }
        CompoundTag bp = tag.getCompound(NBT_BLUEPRINT);
        String target = bp.getString(KEY_TARGET);
        if (target.isBlank()) {
            return Optional.empty();
        }
        MoldItem moldItem = stack.getItem() instanceof MoldItem mi ? mi : null;
        try {
            String rawCategory =
                    bp.contains(KEY_CATEGORY)
                            ? bp.getString(KEY_CATEGORY)
                            : (moldItem != null
                                    ? moldItem.category().serializedName()
                                    : MoldCategory.ASSEMBLING.serializedName());
            MoldCategory cat;
            try {
                cat = MoldCategory.fromName(rawCategory);
            } catch (IllegalArgumentException ignored) {
                cat = moldItem != null ? moldItem.category() : null;
            }
            MoldDurabilityKind kind =
                    bp.contains(KEY_DURABILITY_KIND)
                            ? MoldDurabilityKind.fromName(bp.getString(KEY_DURABILITY_KIND))
                            : (moldItem != null
                                    ? moldItem.durabilityKind()
                                    : MoldDurabilityKind.INFINITE);
            if (kind == MoldDurabilityKind.FRAGILE_ARTIFACT) {
                int max = Math.max(1, bp.getInt(KEY_MAX_USES));
                int rem = Mth.clamp(bp.getInt(KEY_REMAINING_USES), 0, max);
                return Optional.of(new MoldBlueprint(target, cat, kind, max, rem, rawCategory));
            }
            return Optional.of(
                    new MoldBlueprint(target, cat, MoldDurabilityKind.INFINITE, 0, 0, rawCategory));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return isFragile() && readBlueprint(stack).map(MoldBlueprint::isFragile).orElse(false);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return readBlueprint(stack)
                .map(bp -> Math.round((float) bp.remainingRatio() * 13.0F))
                .orElse(0);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = readBlueprint(stack).map(bp -> (float) bp.remainingRatio()).orElse(1.0F);
        return Mth.hsvToRgb(Math.max(0.0F, ratio) / 3.0F, 1.0F, 1.0F);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    @Override
    public boolean isRepairable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Optional<MoldBlueprint> blueprint = readBlueprint(stack);
        if (blueprint.isEmpty()) {
            tooltip.add(
                    Component.translatable("tooltip.avera.mold.blank")
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
        MoldBlueprint bp = blueprint.get();
        Item targetItem = AveraBridgePlatform.findItem(bp.targetItemId());
        Component targetName =
                targetItem != null
                        ? new ItemStack(targetItem).getHoverName()
                        : Component.literal(bp.targetItemId());
        tooltip.add(
                Component.translatable("tooltip.avera.mold.target", targetName)
                        .withStyle(ChatFormatting.AQUA));
        if (bp.isFragile()) {
            tooltip.add(
                    Component.translatable(
                                    "tooltip.avera.mold.fragile", bp.remainingUses(), bp.maxUses())
                            .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(
                    Component.translatable("tooltip.avera.mold.infinite")
                            .withStyle(ChatFormatting.GREEN));
        }
    }
}
