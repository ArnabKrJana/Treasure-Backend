package com.treasure.treasurebackend.util

data class SystemRequirement(
    val specName: String,
    val specValue: String,
    val type: RequirementType
)