package com.treasure.treasurebackend.util

/**
 * Enumeration representing the classification tier of PC system hardware requirements.
 *
 * Distinguishes baseline runnable specifications from recommended or high-performance configurations.
 *
 * @property displayName Human-readable label for front-end presentation.
 */
enum class RequirementType(val displayName: String) {

    /**
     * Minimum hardware and software specifications required to launch and play the game.
     */
    MINIMUM("Minimum"),

    /**
     * Recommended hardware specifications to achieve target visual fidelity and frame rates.
     */
    MAXIMUM("Maximum")
}
