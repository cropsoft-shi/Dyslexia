package ee.example.a.fragment

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import ee.example.a.ApiService
import ee.example.a.R
import ee.example.a.RealtimeDataHolder
import ee.example.a.SegmentUtils//工具函数
import ee.example.a.SerialManager
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class FragmentB : Fragment() {

    private lateinit var resultTextView: TextView // 显示预测结果的文本框
    private lateinit var timeTextView: TextView   // 显示采集时间信息的文本框
    private var startTimestamp: Long = 0L         // 记录采集开始时间戳
    private var startText: String = ""            // 存储格式化的开始时间文本
    private val timerHandler = Handler(Looper.getMainLooper()) // 用于动态计时的 handler
    private var isTiming = false                  // 控制是否处于计时中状态

    // 每秒更新一次动态计时显示
    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isTiming) {
                val elapsed = (System.currentTimeMillis() - startTimestamp) / 1000
                timeTextView.text = "$startText\n采集中：${elapsed}秒"
                timerHandler.postDelayed(this, 1000)
            }
        }
    }

    @SuppressLint("MissingInflatedId")
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_b, container, false)

        val startButton: Button = view.findViewById(R.id.startCollectionButton)     // 绑定“开始采集”按钮
        val predictButton: Button = view.findViewById(R.id.predictButton)           // 绑定“获取预测结果”按钮
        resultTextView = view.findViewById(R.id.resultTextView)                     // 绑定结果显示区域
        timeTextView = view.findViewById(R.id.collectionTimeTextView)              // 绑定时间显示区域

        // 启动串口数据接收，不做图像绘制，仅数据采集
        SerialManager.start(requireContext()) { }

        // 点击“开始采集”按钮后
        startButton.setOnClickListener {
            RealtimeDataHolder.isCollecting = true
            RealtimeDataHolder.clear() // 清除旧数据

            // 记录采集开始时间
            startTimestamp = System.currentTimeMillis()
            val startTimeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(startTimestamp))
            startText = "采集开始时间：$startTimeStr"
            timeTextView.text = startText

            // 启动动态计时器
            isTiming = true
            timerHandler.post(timerRunnable)
        }

        // 点击“预测”按钮后
        predictButton.setOnClickListener {
            RealtimeDataHolder.isCollecting = false // 停止采集标记
            isTiming = false
            timerHandler.removeCallbacks(timerRunnable) // 停止计时器

            // 计算采集结束时间和持续时间
            val endTimestamp = System.currentTimeMillis()
            val endTimeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(endTimestamp))
            val durationMillis = endTimestamp - startTimestamp
            val seconds = durationMillis / 1000
            val minutes = seconds / 60
            val remainingSeconds = seconds % 60
            val timeStr = "$startText\n采集结束时间：$endTimeStr\n采集时长：${minutes}分${remainingSeconds}秒"
            timeTextView.text = timeStr

            // 从实时缓存中获取原始数据
            val data = RealtimeDataHolder.getData()
            // 从原始数据中提取 segment 特征向量列表（每个 segment 是一个样本）
            val featureVectors = extractFeaturesFromRealtimeData(data)

            // 如果没有提取出任何特征
            if (featureVectors.isEmpty()) {
                resultTextView.text = "未提取到有效特征，请确认数据已采集"
                return@setOnClickListener
            }

            // 仅发送第一个段的特征（如你只训练单段模型）
            // 意思是：虽然可能提取出多个“峰谷段”（segment），但如果你的模型训练时是按每段特征作为一个样本训练的，
            // 那么预测时也最好按“一个段”来预测。这里选择第一个 segment 的特征向量作为预测输入。
            ApiService.sendPredictionRequest(featureVectors.first().toList()) { response ->
                activity?.runOnUiThread {
                    if (response != null && response.startsWith("Error:")) {
                        resultTextView.text = response
                    } else if (response != null) {
                        try {
                            val json = JSONObject(response)

                            val resultText = json.getString("预测结果")
                            resultTextView.text = "预测结果：$resultText"

                        } catch (e: Exception) {
                            e.printStackTrace()
                            resultTextView.text = "解析失败：${e.message}"
                        }
                    } else {
                        resultTextView.text = "网络请求失败"
                    }
                }
            }
        }

        return view
    }




    private fun extractFeaturesFromRealtimeData(data: List<Float>): List<FloatArray> {
        if (data.size < 3) return emptyList() // 数据太少则不处理

        //  调低峰谷识别的显著性阈值
        val (peaks, valleys) = SegmentUtils.findPeaksAndValleys(data, minProminence = 2f)

        //  打印调试信息查看是否找到了峰谷和段
        Log.d("FeatureDebug", "data size: ${data.size}")
        Log.d("FeatureDebug", "peaks: $peaks")
        Log.d("FeatureDebug", "valleys: $valleys")

        val segments = SegmentUtils.extractSegments(data, peaks, valleys)
        Log.d("FeatureDebug", "segments count: ${segments.size}")

        val featureVectors = mutableListOf<FloatArray>()
        for (segment in segments) {
            val featureMap = SegmentUtils.extractFeatures(segment)
            val vector = SegmentUtils.convertFeaturesToVector(featureMap)
            featureVectors.add(vector)
        }

        return featureVectors
    }



}
