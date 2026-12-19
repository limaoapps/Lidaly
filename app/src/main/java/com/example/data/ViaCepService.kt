package com.example.data

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class ViaCepResponse(
    val cep: String? = null,
    val logradouro: String? = null,
    val complemento: String? = null,
    val bairro: String? = null,
    val localidade: String? = null,
    val uf: String? = null,
    val erro: Boolean? = null,
)

interface ViaCepApi {
    @GET("ws/{cep}/json/")
    suspend fun fetchAddress(@Path("cep") cepDigits: String): ViaCepResponse
}

object ViaCepService {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val api: ViaCepApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://viacep.com.br/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ViaCepApi::class.java)
    }

    suspend fun lookup(rawCep: String): Result<ViaCepResponse> {
        val digits = rawCep.filter { it.isDigit() }
        if (digits.length != 8) {
            return Result.failure(IllegalArgumentException("CEP deve conter 8 dígitos."))
        }
        return try {
            val response = api.fetchAddress(digits)
            if (response.erro == true || response.localidade.isNullOrBlank()) {
                Result.failure(IllegalArgumentException("CEP não encontrado."))
            } else {
                Result.success(response)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Não foi possível consultar o CEP. Verifique sua conexão.", e))
        }
    }
}
