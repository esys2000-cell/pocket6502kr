package com.pocket6502.apple.core

import java.util.concurrent.atomic.AtomicReference

/** Something only one [T] can have at a time, such as the process's one native IIgs ([KegsBridge]). */
internal class OneOwner<T : Any> {
    private val owner = AtomicReference<T?>(null)

    /** True when [claimant] has it now: it was free, or [claimant] already had it. */
    fun claim(claimant: T): Boolean = owner.compareAndSet(null, claimant) || owner.get() === claimant

    /** Frees it if [claimant] has it. */
    fun release(claimant: T) {
        owner.compareAndSet(claimant, null)
    }
}
