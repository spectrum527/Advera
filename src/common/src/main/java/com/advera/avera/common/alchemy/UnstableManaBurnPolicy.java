package com.advera.avera.common.alchemy;

import com.advera.avera.api.FluidContactEffect.FluidContactOutcome;
import com.advera.avera.common.AveraConstants;
import java.util.List;

/**
 * Pure Java suit-protection evaluation for {@code avera:unstable_mana} world fluid contact burns.
 *
 * <p>Decouples damage reduction and 20-tick throttling from loader/Machinera armor classes:
 *
 * <ul>
 *   <li>{@link SuitProtection#IMMUNE} (complete Quantum suit, including compatible addon helmets):
 *       cancels default burn completely with zero damage.
 *   <li>{@link SuitProtection#HALF_DAMAGE} (complete Hazmat or Nano suit): cancels default burn and
 *       applies 50% damage ({@code 1.0f}) strictly every {@value
 *       AveraConstants#UNSTABLE_MANA_BURN_INTERVAL_TICKS} ticks.
 *   <li>{@link SuitProtection#NONE}: passes through to Advera's standard 2.0 burn every 20 ticks.
 * </ul>
 */
public final class UnstableManaBurnPolicy {

    /** Protective tier resolved from a wearer's complete armor suit. */
    public enum SuitProtection {
        NONE,
        HALF_DAMAGE,
        IMMUNE
    }

    public static final float HALF_BURN_DAMAGE = AveraConstants.UNSTABLE_MANA_BURN_DAMAGE * 0.5f;

    private UnstableManaBurnPolicy() {}

    /**
     * Computes the {@link FluidContactOutcome} for an entity standing inside {@code
     * avera:unstable_mana}.
     *
     * @param protection resolved complete-suit protection level
     * @param entityTickCount entity's current {@code tickCount}
     * @return contact outcome enforcing throttling and burn mitigation
     */
    public static FluidContactOutcome evaluateBurn(SuitProtection protection, int entityTickCount) {
        if (protection == null || protection == SuitProtection.NONE) {
            return FluidContactOutcome.PASS;
        }
        if (protection == SuitProtection.IMMUNE) {
            return FluidContactOutcome.CANCEL_DEFAULT;
        }
        if (entityTickCount % AveraConstants.UNSTABLE_MANA_BURN_INTERVAL_TICKS == 0) {
            return new FluidContactOutcome(
                    true,
                    HALF_BURN_DAMAGE,
                    AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_ID,
                    0.0f,
                    List.of());
        }
        return FluidContactOutcome.CANCEL_DEFAULT;
    }
}
