package ee.example.a.fragment

import android.content.Context
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import ee.example.a.LiveLineChartView
import ee.example.a.R
import ee.example.a.RealtimeDataHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.nio.charset.Charset

//实时显示动态图、处理串口通信
class FragmentA : Fragment() {

    companion object {
        private const val TAG = "SerialChartFragment"
        private const val READ_WAIT_MILLIS = 2000
        private const val HANDLER_RECEIVE_MESSAGE_WHAT = 124
        private const val HANDLER_RECEIVE_BUNDLE = "serialReceive"
    }

    private lateinit var chartView: LiveLineChartView
    private lateinit var serialPort: UsbSerialPort//// 串口对象
    private var serialConnected = false
    private var encodingFormat = "GBK"

    private val windowSize = 50 // 平滑数据  调整窗口大小（点数
    private val smoothingWindow = ArrayDeque<Float>()  // 使用 ArrayDeque 实现滑动窗口，存储最近的原始数据

    //主线程 Handler，处理串口接收的数据并更新 图表
    private val handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (msg.what == HANDLER_RECEIVE_MESSAGE_WHAT) {
                val rawString = msg.data.getString(HANDLER_RECEIVE_BUNDLE)?.trim() ?: return

                rawString
                    .split("\n", "\r")
                    .mapNotNull { it.substringAfterLast(":").toFloatOrNull() }
                    .forEach { rawValue ->

                        // 原始数据中心化
                        val centered = rawValue - 500f

                        // 更新滑动窗口
                        smoothingWindow.addLast(centered)
                        if (smoothingWindow.size > windowSize) {
                            smoothingWindow.removeFirst()
                        }

                        // 计算当前滑动窗口的均值
                        val average = smoothingWindow.average().toFloat()

                        // 去均值后的值（正居中）
                        val finalValue = centered - average

                        chartView.addPoint(finalValue)

                        //数据写入 RealtimeDataHolder
                        RealtimeDataHolder.add(rawValue)
                        Log.d(TAG, "去基线后添加点: $finalValue")
                    }


            }
        }
    }

    // 创建 Fragment 视图
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = inflater.inflate(R.layout.fragment_a, container, false)
        chartView = root.findViewById(R.id.liveLineChartView)

        setupChart()
        connectSerialPort()

        return root
    }
//配置图表视图的样式和参数
    private fun setupChart() {
        chartView.setDrawCurve(true)
        chartView.setAutoAmplitude(true)
        chartView.setPointSpace(2f)
        chartView.setLimitLineCount(10, 11)// 设置限制线数量


        //  设置初始 Y 轴刻度
        val yAxisList = listOf(
            ee.example.a.AxisInfo(100f, "100"),
            ee.example.a.AxisInfo(50f, "50"),
            ee.example.a.AxisInfo(0f, "0"),
            ee.example.a.AxisInfo(-50f, "-50"),
            ee.example.a.AxisInfo(-100f, "-100")
        )
        chartView.setData(yAxisList, autoAmplitude = false)// 禁用自动幅度调整

        //chartView.setData(yAxisList, true) // true = autoAmplitude
    }

    // 连接串口设备
    private fun connectSerialPort() {
        val usbManager = requireContext().getSystemService(Context.USB_SERVICE) as UsbManager// 获取 USB 管理器
        val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)

        if (drivers.isEmpty()) {
            Log.e(TAG, "没有找到可用串口设备")
            return
        }

        // 获取第一个驱动
        val driver = drivers[0]
        val connection = usbManager.openDevice(driver.device)
        if (connection == null) {
            Log.e(TAG, "未授权访问USB设备")
            return
        }

        serialPort = driver.ports[0]
        try {
            serialPort.open(connection)
            serialPort.setParameters(115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            serialConnected = true

            // 启动协程以异步接收串口数据
            GlobalScope.launch(Dispatchers.IO) {
                receiveSerialData()
            }

        } catch (e: Exception) {
            Log.e(TAG, "串口打开失败: ${e.message}")
            serialConnected = false
        }
    }
    // 异步接收串口数据
    private fun receiveSerialData() {
        val buffer = ByteArray(8192)// 缓冲区，用于存储串口数据
        while (serialConnected) {
            try {
                val len = serialPort.read(buffer, READ_WAIT_MILLIS)
                if (len > 0) {
                    // 将字节数组转换为字符串
                    val string = String(buffer, 0, len, Charset.forName(encodingFormat))
                    if (string.isNotBlank()) {
                        // 创建消息并通过 Handler 发送到主线程
                        val message = Message()
                        val bundle = Bundle()
                        bundle.putString(HANDLER_RECEIVE_BUNDLE, string)
                        message.what = HANDLER_RECEIVE_MESSAGE_WHAT
                        message.data = bundle
                        handler.sendMessage(message)//数据传递给主线程
                    }
                }
            } catch (e: IOException) {
                Log.e(TAG, "读取串口失败: ${e.message}")
                serialConnected = false
                break
            }
        }
    }
    // 在 Fragment 销毁时关闭串口连接
    override fun onDestroyView() {
        super.onDestroyView()
        if (this::serialPort.isInitialized && serialPort.isOpen) {
            serialPort.close()
        }
        serialConnected = false
    }
}
