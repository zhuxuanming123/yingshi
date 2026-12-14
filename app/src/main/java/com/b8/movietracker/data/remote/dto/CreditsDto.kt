package com.b8.movietracker.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * 演职员 DTO（详情接口通过 append_to_response=credits 附带返回）。
 *
 * 只用得到 cast（演员）与 crew 里的导演，其余字段不解析，避免过多无用反射。
 */
data class CreditsDto(
    @SerializedName("cast") val cast: List<CastDto> = emptyList(),
    @SerializedName("crew") val crew: List<CrewDto> = emptyList(),
)

/** 演员 */
data class CastDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    /** 饰演角色（如「保罗·厄崔迪」） */
    @SerializedName("character") val character: String?,
    /** 头像相对路径 */
    @SerializedName("profile_path") val profilePath: String?,
)

/** 剧组人员（只取导演） */
data class CrewDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    /** 职务：Director / Producer / Writer… */
    @SerializedName("job") val job: String?,
)