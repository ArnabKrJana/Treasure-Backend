package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty


data class ItadGameInfoDto(
    @JsonProperty("id") val id: String,               //
    @JsonProperty("title") val title: String,         //
    @JsonProperty("appid") val steamAppId: Int?,      // Crucial for Steam Call
    @JsonProperty("assets") val assets: ItadAssetsDto?, //
    @JsonProperty("developers") val developers: List<ItadCompanyDto>?, //]
    @JsonProperty("publishers") val publishers: List<ItadCompanyDto>?  //]
)

data class ItadCompanyDto(
    @JsonProperty("name") val name: String            //
)