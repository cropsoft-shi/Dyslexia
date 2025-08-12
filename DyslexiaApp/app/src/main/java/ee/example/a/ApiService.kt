package ee.example.a

import android.util.Log
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

object ApiService {
    private val client = OkHttpClient()

    fun sendPredictionRequest(features: List<Float>, callback: (String?) -> Unit) {
        val json = JSONObject()
        json.put("features", JSONArray(features))
        Log.d("ApiRequest", "准备发送的特征向量: $features")

        val requestBody = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("http://47.96.128.209:5000/predict")  // 阿里云公网 IP
            .post(requestBody)
            .build()

        Log.d("ApiRequest", "请求地址: ${request.url}")

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                e.printStackTrace()
                callback(null)  // 如果请求失败，回调空值
            }

            override fun onResponse(call: Call, response: Response) {
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    Log.d("ApiResponse", "Response Body: $responseBody")

                    try {
                        val jsonResponse = JSONObject(responseBody)
                        if (jsonResponse.has("预测结果")) {
                            callback(responseBody)
                        } else {
                            callback("没有\"预测结果\"字段")
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        callback("响应失败")
                    }
                } else {
                    // 打印错误信息
                    val errorBody = response.body?.string()
                    Log.e("ApiError", "Error: ${response.code}, Body: $errorBody")
                    callback("Error: ${response.code}")
                }
            }
        })
    }
}