package com.treasure.treasurebackend.util

/**
 * Enumeration representing dynamic deal categorization tiers in the Treasure game catalog.
 *
 * Each category corresponds to a curated deal feed presented in the client interface,
 * and is persisted as an element-collection tag on [com.treasure.treasurebackend.entity.GameEntity].
 *
 * @property categoryName Canonical display or serialization name for the category.
 */
enum class DealCategory(val categoryName: String) {

    /**
     * Highly popular or heavily discounted deals across verified storefronts.
     */
    HOT_DEALS("HotDeals"),

    /**
     * Titles currently listed at or near historical low price points.
     */
    LOWEST_PRICE("LowestPrice"),

    /**
     * Transient or search-result titles populated dynamically from user query execution.
     */
    SEARCH("Search"),

    /**
     * Unreleased or upcoming video game titles with top community hype scores.
     */
    MOST_ANTICIPATED("MostAnticated"),

    /**
     * Game deals verified for Apple macOS operating system compatibility.
     */
    MAC_COMPATIBLE("MacCompatible"),

    /**
     * Game deals verified for Linux and SteamOS operating system compatibility.
     */
    LINUX_COMPATIBLE("LinuxCompatible"),

    /**
     * Default or unassigned category placeholder.
     */
    NONE("None")
}
