package com.advera.avera.common.quench;

import java.util.Objects;

/**
 * Thread-local re-entrancy guard preventing bonus magic damage (such as {@code
 * avera:arcane_strike}) from recursively triggering itself inside damage event hooks.
 */
public final class RecursionGuard {

    /** Shared guard instance for Arcane Strike combat hooks. */
    public static final RecursionGuard ARCANE_STRIKE = new RecursionGuard();

    private final ThreadLocal<Boolean> active = new ThreadLocal<>();

    /**
     * Attempts to enter the guarded section on the current thread.
     *
     * @return {@code true} if entered (caller must pair with {@link #exit()}), {@code false} if
     *     already active on this thread
     */
    public boolean tryEnter() {
        if (Boolean.TRUE.equals(active.get())) {
            return false;
        }
        active.set(Boolean.TRUE);
        return true;
    }

    /** Exits the guarded section on the current thread and clears thread-local storage. */
    public void exit() {
        active.remove();
    }

    /**
     * Returns whether the current thread is inside this guard.
     *
     * @return {@code true} if active on the current thread
     */
    public boolean isActive() {
        return Boolean.TRUE.equals(active.get());
    }

    /**
     * Executes {@code action} only if not already inside this guard on the current thread, always
     * clearing the guard in a {@code finally} block even if {@code action} throws.
     *
     * @param action guarded runnable
     * @return {@code true} if {@code action} executed, {@code false} if skipped due to re-entrancy
     */
    public boolean runGuarded(Runnable action) {
        Objects.requireNonNull(action, "action");
        if (!tryEnter()) {
            return false;
        }
        try {
            action.run();
            return true;
        } finally {
            exit();
        }
    }
}
