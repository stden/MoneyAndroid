package stden.money.data.network

import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class RemoteTransaction(
    val id: Long = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val type: String,
    val date: Long
)

interface MoneyApiService {
    @GET("budget/api/public/meters")
    suspend fun getPublicMeters(): HaraMetersResponse

    @GET("budget/api/public/where-to-buy")
    suspend fun getPublicWhereToBuy(): HaraWhereToBuyResponse

    @GET("budget/api/public/places")
    suspend fun getPublicPlaces(): HaraPlacesResponse

    @GET("healthz")
    suspend fun getHealthz(): Response<ResponseBody>

    @GET("transactions")
    suspend fun getTransactions(@Query("q") query: String? = null): List<RemoteTransaction>

    @GET("projects")
    suspend fun searchProjects(@Query("q") query: String? = null): List<RemoteTransaction>

    @POST("transactions")
    suspend fun addTransaction(@Body transaction: RemoteTransaction): RemoteTransaction

    @DELETE("transactions/{id}")
    suspend fun deleteTransaction(@Path("id") id: Long): Response<Unit>
}
