package com.smarthome.iot.di

import android.content.Context
import com.smarthome.iot.data.api.HuaweiIoTApi
import com.smarthome.iot.data.repository.ConfigRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideConfigRepository(@ApplicationContext context: Context): ConfigRepository {
        return ConfigRepository(context)
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(configRepository: ConfigRepository): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        // 动态签名拦截器 - 从ConfigRepository读取配置
        val dynamicAuthInterceptor = DynamicHuaweiAuthInterceptor(configRepository)

        return OkHttpClient.Builder()
            .addInterceptor(dynamicAuthInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, configRepository: ConfigRepository): Retrofit {
        // 使用动态BaseUrl拦截器
        return Retrofit.Builder()
            .baseUrl("https://iotda.cn-north-4.myhuaweicloud.com/") // 默认值，会被拦截器覆盖
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideHuaweiIoTApi(retrofit: Retrofit): HuaweiIoTApi {
        return retrofit.create(HuaweiIoTApi::class.java)
    }
}

/**
 * 动态华为云认证拦截器
 * 从ConfigRepository读取AK/SK进行签名
 */
class DynamicHuaweiAuthInterceptor(
    private val configRepository: ConfigRepository
) : Interceptor {

    companion object {
        private const val ALGORITHM = "SDK-HMAC-SHA256"
        private const val SERVICE = "iotda"
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        // 同步获取配置（在IO线程中执行）
        val config = runCatching {
            kotlinx.coroutines.runBlocking {
                configRepository.getConfigSync()
            }
        }.getOrNull()

        // 如果没有配置，直接执行原请求（会失败，但不会崩溃）
        if (config == null || config.accessKey.isBlank() || config.secretKey.isBlank()) {
            return chain.proceed(originalRequest)
        }

        // 替换BaseUrl为配置的Endpoint
        val newUrl = if (config.endpoint.isNotBlank()) {
            val endpoint = config.endpoint.removeSuffix("/")
            originalRequest.url.toString().replace(
                "https://iotda.cn-north-4.myhuaweicloud.com",
                endpoint
            )
        } else {
            originalRequest.url.toString()
        }

        val newRequest = originalRequest.newBuilder()
            .url(newUrl)
            .build()

        // 签名请求
        val signedRequest = signRequest(newRequest, config.accessKey, config.secretKey)
        return chain.proceed(signedRequest)
    }

    private fun signRequest(request: Request, accessKey: String, secretKey: String): Request {
        val region = extractRegion(request.url.host)

        val dateFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        dateFormat.timeZone = TimeZone.getTimeZone("UTC")
        val timestamp = dateFormat.format(Date())
        val date = timestamp.substring(0, 8)

        val host = request.url.host
        val uri = request.url.encodedPath.ifEmpty { "/" }
        val query = request.url.encodedQuery ?: ""
        val method = request.method

        // 构建规范请求
        val bodyHash = hashBody(request)
        val canonicalHeaders = "host:$host\nx-sdk-date:$timestamp\n"
        val signedHeaders = "host;x-sdk-date"

        val canonicalRequest = buildString {
            append(method).append("\n")
            append(uri).append("\n")
            append(query).append("\n")
            append(canonicalHeaders).append("\n")
            append(signedHeaders).append("\n")
            append(bodyHash)
        }

        // 构建待签字符串
        val credentialScope = "$date/$region/$SERVICE/sdk_request"
        val hashedCanonicalRequest = sha256Hex(canonicalRequest)
        val stringToSign = "$ALGORITHM\n$timestamp\n$credentialScope\n$hashedCanonicalRequest"

        // 计算签名
        val signature = calculateSignature(secretKey, date, region, SERVICE, stringToSign)

        // 构建Authorization头
        val authorization = "$ALGORITHM Credential=$accessKey/$credentialScope, " +
                "SignedHeaders=$signedHeaders, Signature=$signature"

        return request.newBuilder()
            .header("Host", host)
            .header("X-Sdk-Date", timestamp)
            .header("Authorization", authorization)
            .header("Content-Type", "application/json")
            .build()
    }

    private fun extractRegion(host: String): String {
        // 从host中提取region，如 iotda.cn-north-4.myhuaweicloud.com -> cn-north-4
        val regex = Regex("iotda\\.([a-z]+-[a-z]+-\\d+)")
        val match = regex.find(host)
        return match?.groupValues?.get(1) ?: "cn-north-4"
    }

    private fun hashBody(request: Request): String {
        val body = request.body
        if (body == null || body.contentLength() == 0L) {
            return sha256Hex("")
        }

        val buffer = okio.Buffer()
        body.writeTo(buffer)
        return sha256Hex(buffer.readUtf8())
    }

    private fun sha256Hex(data: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(data.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    private fun calculateSignature(
        secretKey: String,
        date: String,
        region: String,
        service: String,
        stringToSign: String
    ): String {
        val kDate = hmacSha256("SDK$secretKey".toByteArray(Charsets.UTF_8), date)
        val kRegion = hmacSha256(kDate, region)
        val kService = hmacSha256(kRegion, service)
        val kSigning = hmacSha256(kService, "sdk_request")
        return hmacSha256(kSigning, stringToSign).joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256(key: ByteArray, data: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8))
    }
}
