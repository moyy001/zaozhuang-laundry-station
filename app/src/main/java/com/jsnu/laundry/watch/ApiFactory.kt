package com.jsnu.laundry.watch

import android.content.Context
import com.jsnu.laundry.data.api.HaierApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Retrofit / OkHttp 工厂：直连海乐公开接口，无鉴权 */
object ApiFactory {

    const val BASE_URL = "https://yshz-user.haier-ioc.com/"

    fun create(context: Context): HaierApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "LaundryStation/1.0 Android")
                    .build()
                chain.proceed(req)
            }
            .build()
        val json = Json { encodeDefaults = true; explicitNulls = false; ignoreUnknownKeys = true; coerceInputValues = true }
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(HaierApi::class.java)
    }
}
