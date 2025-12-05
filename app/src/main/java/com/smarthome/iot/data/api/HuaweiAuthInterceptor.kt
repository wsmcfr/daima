package com.smarthome.iot.data.api

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 华为云API签名拦截器
 * 实现AK/SK签名认证
 */
class HuaweiAuthInterceptor(
    private val accessKey: String,
    private val secretKey: String,
    private val region: String = "cn-north-4"
) : Interceptor {

    companion object {
        private const val ALGORITHM = "SDK-HMAC-SHA256"
        private const val SERVICE = "iotda"
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val signedRequest = signRequest(originalRequest)
        return chain.proceed(signedRequest)
    }

    private fun signRequest(request: Request): Request {
        val dateFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        dateFormat.timeZone = TimeZone.getTimeZone("UTC")
        val timestamp = dateFormat.format(Date())
        val date = timestamp.substring(0, 8)

        val host = request.url.host
        val uri = request.url.encodedPath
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
