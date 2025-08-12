package ee.example.a

import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout


//展示 OCR 识别结果并提供动态文本高亮与可视化阅读干预
class RecognitionResultActivity : AppCompatActivity() {
    private val TAG = "RecognitionResult"
    private lateinit var tvResult: TextView
    private lateinit var ivImage: ImageView
    private lateinit var btnTextSettings: ImageButton
    private lateinit var btnPlayControl: ImageButton
    private lateinit var btnSpeedControl: ImageButton
    private lateinit var btnFullscreen: ImageButton
    private lateinit var btnExitFullscreen: ImageButton
    private lateinit var panelTextSettings: CardView
    private lateinit var panelSpeedSettings: CardView
    private lateinit var layoutNormalMode: ConstraintLayout
    private lateinit var layoutFullscreenMode: ConstraintLayout
    private lateinit var tvResultFullscreen: TextView
    
    // 文本设置控件
    private lateinit var seekBarTextSize: SeekBar
    private lateinit var tvTextSizeValue: TextView
    private lateinit var seekBarLineSpacing: SeekBar
    private lateinit var tvLineSpacingValue: TextView
    private lateinit var seekBarLetterSpacing: SeekBar
    private lateinit var tvLetterSpacingValue: TextView
    private lateinit var btnApply: Button
    private lateinit var btnCancel: Button
    
    // 颜色按钮
    private lateinit var colorBlack: ImageButton
    private lateinit var colorRed: ImageButton
    private lateinit var colorBlue: ImageButton
    private lateinit var colorGreen: ImageButton
    private lateinit var colorPurple: ImageButton
    
    // 背景颜色按钮
    private lateinit var bgWhite: ImageButton
    private lateinit var bgLightYellow: ImageButton
    private lateinit var bgLightBlue: ImageButton
    private lateinit var bgLightGreen: ImageButton
    private lateinit var bgLightGray: ImageButton
    
    // 速度设置控件
    private lateinit var seekBarSpeed: SeekBar
    private lateinit var tvSpeedValue: TextView
    
    private val handler = Handler(Looper.getMainLooper())
    private var highlightIndex = 0
    private var originalText = ""
    private var delay = 800L // 默认800毫秒切换一次高亮
    
    // 文本样式设置的配置
    private var textSize = 18f
    private var lineSpacing = 1.0f
    private var letterSpacing = 0.0f
    private var textColor = Color.BLACK
    private var backgroundColor = Color.WHITE
    
    // 动画控制
    private var isPlaying = false
    private var isPanelVisible = false
    private var isFullscreenMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recognition_result)

        // 设置返回按钮
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "识别结果"

        // 初始化视图
        initViews()
        setupListeners()

        // 获取传递的识别结果和图片路径
        val receivedText = intent.getStringExtra("RECOGNITION_RESULT") ?: ""
        // 确保文本编码正确
        originalText = ensureCorrectEncoding(receivedText)
        val imagePath = intent.getStringExtra("IMAGE_PATH")
        
        Log.d(TAG, "收到识别结果: $originalText")
        Log.d(TAG, "图片路径: $imagePath")

        // 显示图片
        loadImage(imagePath)

        // 先显示全部黑色文本
        tvResult.text = originalText
        tvResultFullscreen.text = originalText
        
        // 应用初始文本样式
        applyTextStyles()
    }
    
    private fun initViews() {
        // 基本视图
        layoutNormalMode = findViewById(R.id.layout_normal_mode)
        layoutFullscreenMode = findViewById(R.id.layout_fullscreen_mode)
        tvResult = findViewById(R.id.tv_result)
        tvResultFullscreen = findViewById(R.id.tv_result_fullscreen)
        ivImage = findViewById(R.id.iv_image)
        btnTextSettings = findViewById(R.id.btn_text_settings)
        btnPlayControl = findViewById(R.id.btn_play_control)
        btnSpeedControl = findViewById(R.id.btn_speed_control)
        btnFullscreen = findViewById(R.id.btn_fullscreen)
        btnExitFullscreen = findViewById(R.id.btn_exit_fullscreen)
        panelTextSettings = findViewById(R.id.panel_text_settings)
        panelSpeedSettings = findViewById(R.id.panel_speed_settings)
        
        // 文本设置控件
        seekBarTextSize = findViewById(R.id.seekbar_text_size)
        tvTextSizeValue = findViewById(R.id.tv_text_size_value)
        seekBarLineSpacing = findViewById(R.id.seekbar_line_spacing)
        tvLineSpacingValue = findViewById(R.id.tv_line_spacing_value)
        seekBarLetterSpacing = findViewById(R.id.seekbar_letter_spacing)
        tvLetterSpacingValue = findViewById(R.id.tv_letter_spacing_value)
        btnApply = findViewById(R.id.btn_apply)
        btnCancel = findViewById(R.id.btn_cancel)
        
        // 颜色按钮
        colorBlack = findViewById(R.id.color_black)
        colorRed = findViewById(R.id.color_red)
        colorBlue = findViewById(R.id.color_blue)
        colorGreen = findViewById(R.id.color_green)
        colorPurple = findViewById(R.id.color_purple)
        
        // 背景颜色按钮
        bgWhite = findViewById(R.id.bg_white)
        bgLightYellow = findViewById(R.id.bg_light_yellow)
        bgLightBlue = findViewById(R.id.bg_light_blue)
        bgLightGreen = findViewById(R.id.bg_light_green)
        bgLightGray = findViewById(R.id.bg_light_gray)
        
        // 速度设置控件
        seekBarSpeed = findViewById(R.id.seekbar_speed)
        tvSpeedValue = findViewById(R.id.tv_speed_value)
    }
    
    private fun setupListeners() {
        // 全屏按钮点击事件
        btnFullscreen.setOnClickListener {
            enterFullscreenMode()
        }
        
        // 退出全屏按钮点击事件
        btnExitFullscreen.setOnClickListener {
            exitFullscreenMode()
        }
        
        // 文本设置按钮
        btnTextSettings.setOnClickListener {
            // 切换文本设置面板显示状态
            if (panelTextSettings.visibility == View.VISIBLE) {
                panelTextSettings.visibility = View.GONE
                isPanelVisible = false
            } else {
                panelTextSettings.visibility = View.VISIBLE
                panelSpeedSettings.visibility = View.GONE
                isPanelVisible = true
            }
        }
        
        // 播放/暂停按钮
        btnPlayControl.setOnClickListener {
            togglePlayPause()
        }
        
        // 速度控制按钮
        btnSpeedControl.setOnClickListener {
            // 切换速度设置面板显示状态
            if (panelSpeedSettings.visibility == View.VISIBLE) {
                panelSpeedSettings.visibility = View.GONE
                isPanelVisible = false
            } else {
                panelSpeedSettings.visibility = View.VISIBLE
                panelTextSettings.visibility = View.GONE
                isPanelVisible = true
            }
        }
        
        // 应用按钮
        btnApply.setOnClickListener {
            applyTextStyles()
            panelTextSettings.visibility = View.GONE
            isPanelVisible = false
            
            // 如果动画正在播放，重新启动以应用新样式
            if (isPlaying) {
                restartAnimation()
            }
            
            Toast.makeText(this, "文本样式已应用", Toast.LENGTH_SHORT).show()
        }
        
        // 取消按钮
        btnCancel.setOnClickListener {
            // 恢复之前的设置
            resetSettingsToCurrentValues()
            panelTextSettings.visibility = View.GONE
            isPanelVisible = false
        }
        
        // 文字大小滑块
        seekBarTextSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val size = progress + 12 // 最小12sp
                tvTextSizeValue.text = "${size}sp"
            }
            
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        
        // 行间距滑块
        seekBarLineSpacing.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val spacing = progress / 10f + 1f // 1.0到4.0
                tvLineSpacingValue.text = String.format("%.1f", spacing)
            }
            
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        
        // 字间距滑块
        seekBarLetterSpacing.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val spacing = progress / 10f // 0.0到1.0
                tvLetterSpacingValue.text = String.format("%.1f", spacing)
            }
            
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        
        // 速度滑块
        seekBarSpeed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                // 根据progress设置delay
                delay = calculateDelay(progress)
                tvSpeedValue.text = "${delay}ms / 字"
                
                // 如果正在播放，重新启动动画以应用新速度
                if (isPlaying) {
                    restartAnimation()
                }
            }
            
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        
        // 文本颜色按钮
        val colorClickListener = View.OnClickListener { view ->
            when (view.id) {
                R.id.color_black -> textColor = Color.BLACK
                R.id.color_red -> textColor = Color.RED
                R.id.color_blue -> textColor = Color.BLUE
                R.id.color_green -> textColor = Color.GREEN
                R.id.color_purple -> textColor = Color.parseColor("#800080")
            }
            highlightSelectedTextColor(view.id)
        }
        
        colorBlack.setOnClickListener(colorClickListener)
        colorRed.setOnClickListener(colorClickListener)
        colorBlue.setOnClickListener(colorClickListener)
        colorGreen.setOnClickListener(colorClickListener)
        colorPurple.setOnClickListener(colorClickListener)
        
        // 背景颜色按钮
        val bgColorClickListener = View.OnClickListener { view ->
            when (view.id) {
                R.id.bg_white -> backgroundColor = Color.WHITE
                R.id.bg_light_yellow -> backgroundColor = Color.parseColor("#FFFFCC")
                R.id.bg_light_blue -> backgroundColor = Color.parseColor("#E6F2FF")
                R.id.bg_light_green -> backgroundColor = Color.parseColor("#E6FFE6")
                R.id.bg_light_gray -> backgroundColor = Color.parseColor("#F0F0F0")
            }
            highlightSelectedBgColor(view.id)
        }
        
        bgWhite.setOnClickListener(bgColorClickListener)
        bgLightYellow.setOnClickListener(bgColorClickListener)
        bgLightBlue.setOnClickListener(bgColorClickListener)
        bgLightGreen.setOnClickListener(bgColorClickListener)
        bgLightGray.setOnClickListener(bgColorClickListener)
    }
    
    /**
     * 进入全屏模式
     */
    private fun enterFullscreenMode() {
        // 隐藏标准布局，显示全屏布局
        layoutNormalMode.visibility = View.GONE
        layoutFullscreenMode.visibility = View.VISIBLE
        
        // 隐藏面板
        panelTextSettings.visibility = View.GONE
        panelSpeedSettings.visibility = View.GONE
        isPanelVisible = false
        
        // 隐藏ActionBar
        supportActionBar?.hide()
        
        // 更新状态
        isFullscreenMode = true
        
        // 应用当前文本样式到全屏文本视图
        applyTextStyles()
        
        // 如果在播放动画，更新到全屏文本视图
        if (isPlaying) {
            stopHighlightAnimation()
            startHighlightAnimation()
        }
    }
    
    /**
     * 退出全屏模式
     */
    private fun exitFullscreenMode() {
        // 显示标准布局，隐藏全屏布局
        layoutNormalMode.visibility = View.VISIBLE
        layoutFullscreenMode.visibility = View.GONE
        
        // 显示ActionBar
        supportActionBar?.show()
        
        // 更新状态
        isFullscreenMode = false
        
        // 如果在播放动画，更新回常规文本视图
        if (isPlaying) {
            stopHighlightAnimation()
            startHighlightAnimation()
        }
    }
    
    private fun loadImage(imagePath: String?) {
        if (imagePath != null) {
            try {
                val bitmap = BitmapFactory.decodeFile(imagePath)
                if (bitmap != null) {
                    ivImage.setImageBitmap(bitmap)
                    Log.d(TAG, "已加载图片")
                } else {
                    Log.e(TAG, "图片加载失败: 无法解析位图")
                    Toast.makeText(this, "无法加载图片", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "图片加载异常: ${e.message}", e)
                Toast.makeText(this, "图片加载异常", Toast.LENGTH_SHORT).show()
                e.printStackTrace()
            }
        } else {
            Log.e(TAG, "图片路径为空")
        }
    }
    
    private fun applyTextStyles() {
        // 获取设置的值
        textSize = seekBarTextSize.progress + 12f // 12sp到52sp
        lineSpacing = seekBarLineSpacing.progress / 10f + 1f // 1.0到4.0
        letterSpacing = seekBarLetterSpacing.progress / 10f // 0.0到1.0
        
        // 在全屏模式下使用更大的字体
        val fullscreenTextSize = textSize * 1.2f
        
        // 应用到TextView
        tvResult.textSize = textSize
        tvResult.setLineSpacing(0f, lineSpacing) // 行间距倍数
        tvResult.letterSpacing = letterSpacing // 字间距
        tvResult.setTextColor(textColor)
        tvResult.setBackgroundColor(backgroundColor)
        
        // 应用到全屏TextView
        tvResultFullscreen.textSize = fullscreenTextSize
        tvResultFullscreen.setLineSpacing(0f, lineSpacing) // 行间距倍数
        tvResultFullscreen.letterSpacing = letterSpacing // 字间距
        tvResultFullscreen.setTextColor(textColor)
        tvResultFullscreen.setBackgroundColor(backgroundColor)
    }
    
    private fun resetSettingsToCurrentValues() {
        // 重置滑块值为当前应用的值
        seekBarTextSize.progress = (textSize - 12).toInt()
        seekBarLineSpacing.progress = ((lineSpacing - 1f) * 10).toInt()
        seekBarLetterSpacing.progress = (letterSpacing * 10).toInt()
        
        // 更新显示的值
        tvTextSizeValue.text = "${textSize.toInt()}sp"
        tvLineSpacingValue.text = String.format("%.1f", lineSpacing)
        tvLetterSpacingValue.text = String.format("%.1f", letterSpacing)
    }
    
    private fun highlightSelectedTextColor(selectedId: Int) {
        // 重置所有颜色按钮样式
        colorBlack.foreground = null
        colorRed.foreground = null
        colorBlue.foreground = null
        colorGreen.foreground = null
        colorPurple.foreground = null
        
        // 高亮选中的颜色按钮
        when (selectedId) {
            R.id.color_black -> colorBlack.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.color_red -> colorRed.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.color_blue -> colorBlue.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.color_green -> colorGreen.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.color_purple -> colorPurple.foreground = getDrawable(android.R.drawable.picture_frame)
        }
    }
    
    private fun highlightSelectedBgColor(selectedId: Int) {
        // 重置所有背景颜色按钮样式
        bgWhite.foreground = null
        bgLightYellow.foreground = null
        bgLightBlue.foreground = null
        bgLightGreen.foreground = null
        bgLightGray.foreground = null
        
        // 高亮选中的背景颜色按钮
        when (selectedId) {
            R.id.bg_white -> bgWhite.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.bg_light_yellow -> bgLightYellow.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.bg_light_blue -> bgLightBlue.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.bg_light_green -> bgLightGreen.foreground = getDrawable(android.R.drawable.picture_frame)
            R.id.bg_light_gray -> bgLightGray.foreground = getDrawable(android.R.drawable.picture_frame)
        }
    }
    
    private fun togglePlayPause() {
        if (isPlaying) {
            // 暂停动画
            stopHighlightAnimation()
            btnPlayControl.setImageResource(android.R.drawable.ic_media_play)
            isPlaying = false
        } else {
            // 开始动画
            startHighlightAnimation()
            btnPlayControl.setImageResource(android.R.drawable.ic_media_pause)
            isPlaying = true
        }
    }
    
    private fun calculateDelay(progress: Int): Long {
        return when (progress) {
            0 -> 1600L // 最慢
            1 -> 1200L
            2 -> 800L  // 默认
            3 -> 400L
            4 -> 200L  // 最快
            else -> 800L
        }
    }
    
    private fun startHighlightAnimation() {
        // 初始显示所有文本为黑色
        highlightIndex = 0
        updateHighlight()
    }
    
    private fun stopHighlightAnimation() {
        // 移除所有回调，停止动画
        handler.removeCallbacksAndMessages(null)
        
        // 显示原始文本（不高亮）
        tvResult.text = originalText
        tvResultFullscreen.text = originalText
    }
    
    private fun restartAnimation() {
        if (isPlaying) {
            stopHighlightAnimation()
            startHighlightAnimation()
        }
    }
    
    private fun updateHighlight() {
        if (originalText.isEmpty()) {
            return
        }
        
        if (highlightIndex >= originalText.length) {
            // 如果已到达文本末尾，重新开始
            highlightIndex = 0
        }
        
        try {
            // 创建一个新的SpannableString
            val spannableText = SpannableString(originalText)
            
            // 设置当前字符为红色
            spannableText.setSpan(
                ForegroundColorSpan(Color.RED),
                highlightIndex,
                highlightIndex + 1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            
            // 更新TextView - 根据当前模式选择合适的TextView
            if (isFullscreenMode) {
                tvResultFullscreen.text = spannableText
            } else {
                tvResult.text = spannableText
            }
            
            // 移动到下一个字符
            highlightIndex++
            
            // 设置延迟后继续高亮下一个字符
            handler.postDelayed({ updateHighlight() }, delay)
            
            Log.d(TAG, "高亮字符索引: $highlightIndex")
        } catch (e: Exception) {
            Log.e(TAG, "高亮更新异常: ${e.message}", e)
        }
    }
    
    /**
     * 确保文本编码正确
     */
    private fun ensureCorrectEncoding(text: String): String {
        if (text.isEmpty()) return text
        
        try {
            // 如果文本可能包含乱码，尝试修复
            if (hasEncodingIssues(text)) {
                Log.d(TAG, "尝试修复文本编码")
                // 尝试转换编码
                val bytes = text.toByteArray(Charsets.UTF_8)
                return String(bytes, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            Log.e(TAG, "编码转换异常: ${e.message}", e)
        }
        
        return text
    }
    
    /**
     * 检测文本是否有编码问题
     */
    private fun hasEncodingIssues(text: String): Boolean {
        // 检查常见乱码字符
        val problematicChars = arrayOf("ï", "¿", "½", "", "ð", "â")
        for (char in problematicChars) {
            if (text.contains(char)) {
                return true
            }
        }
        
        // 检查是否有大量非ASCII且非中文字符
        var nonAsciiNonChineseCount = 0
        for (char in text) {
            val code = char.code
            // 如果不是ASCII且不在中文范围内
            if (code > 127 && !(code >= 0x4E00 && code <= 0x9FFF)) {
                nonAsciiNonChineseCount++
            }
        }
        
        // 如果非中文非ASCII字符占比超过30%，认为有编码问题
        return nonAsciiNonChineseCount > text.length * 0.3
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // 移除所有回调，防止内存泄漏
        handler.removeCallbacksAndMessages(null)
        Log.d(TAG, "Activity销毁，已移除回调")
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
    
    // 处理返回键
    override fun onBackPressed() {
        // 如果在全屏模式下，退出全屏
        if (isFullscreenMode) {
            exitFullscreenMode()
        }
        // 如果设置面板可见，则隐藏
        else if (isPanelVisible) {
            panelTextSettings.visibility = View.GONE
            panelSpeedSettings.visibility = View.GONE
            isPanelVisible = false
        } else {
            super.onBackPressed()
        }
    }
} 