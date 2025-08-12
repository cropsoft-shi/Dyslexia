package ee.example.a

import android.content.Context
import android.hardware.usb.UsbManager
import android.util.Log
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.nio.charset.Charset


//将“串口数据接收”独立出来，脱离 Fragment 生命周期
object SerialManager {
    private var serialPort: UsbSerialPort? = null
    private var isRunning = false

    private const val TAG = "SerialManager"

    private val smoothingWindow = ArrayDeque<Float>()
    private const val windowSize = 50

    fun start(context: Context, onFilteredData: (Float) -> Unit) {
        if (isRunning) return

        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
        if (drivers.isEmpty()) return

        val driver = drivers[0]
        val connection = usbManager.openDevice(driver.device) ?: return

        serialPort = driver.ports[0]
        serialPort?.apply {
            open(connection)
            setParameters(115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
        }

        isRunning = true
        GlobalScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(8192)
            while (isRunning) {
                try {
                    val len = serialPort?.read(buffer, 2000) ?: 0
                    if (len > 0) {
                        val raw = String(buffer, 0, len, Charset.forName("GBK"))
                        raw.split("\n", "\r")
                            .mapNotNull { it.substringAfterLast(":").toFloatOrNull() }
                            .forEach { rawValue ->
                                val centered = rawValue - 500f

                                smoothingWindow.addLast(centered)
                                if (smoothingWindow.size > windowSize) {
                                    smoothingWindow.removeFirst()
                                }

                                val average = smoothingWindow.average().toFloat()
                                val finalValue = centered - average

                                // 回调给 UI 显示图
                                onFilteredData(finalValue)

                                // 存入实时数据缓存池
                                //RealtimeDataHolder.add(finalValue)

                                // 存入未处理数据用于预测
                                RealtimeDataHolder.add(rawValue)


                                Log.d(TAG, "采集点：原始=$rawValue，去基线=$finalValue")
                            }
                    }
                } catch (e: IOException) {
                    isRunning = false
                    Log.e(TAG, "读取串口失败: ${e.message}")
                    break
                }
            }
        }
    }

    fun stop() {
        isRunning = false
        serialPort?.close()
    }
}
