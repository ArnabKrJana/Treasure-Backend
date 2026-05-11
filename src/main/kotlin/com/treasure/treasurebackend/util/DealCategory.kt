package com.treasure.treasurebackend.util

enum class DealCategory(val categoryName: String) {
    HOT_DEALS("HotDeals"),
    LOWEST_PRICE("LowestPrice"),
    SEARCH("Search"),
    MOST_ANTICIPATED("MostAnticated"),
    MAC_COMPATIBLE("MacCompatible"),
    LINUX_COMPATIBLE("LinuxCompatible"),
    NONE("None")
}