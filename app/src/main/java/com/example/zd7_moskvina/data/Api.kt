package com.example.zd7_moskvina.data

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/** Ответ http://universities.hipolabs.com/search?country=Belarus */
data class UniversityDto(
    val name: String?,
    @SerializedName("state-province") val stateProvince: String?,
    val domains: List<String>?,
    @SerializedName("web_pages") val webPages: List<String>?,
    val country: String?
)

interface UniversityApi {
    // name = null -> параметр не отправляется
    @GET("search")
    suspend fun search(
        @Query("country") country: String,
        @Query("name") name: String?
    ): List<UniversityDto>
}

object ApiFactory {
    val api: UniversityApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://universities.hipolabs.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(UniversityApi::class.java)
    }
}

/** В API нет фото, поэтому берём логотип сайта вуза по домену. */
fun faviconUrl(domain: String) = "https://www.google.com/s2/favicons?domain=$domain&sz=128"
