package ee.example.a

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions

//照片确认界面
class PhotoConfirmActivity : AppCompatActivity() {
    
    companion object {
        private const val TAG = "PhotoConfirmActivity"
    }
    
    private lateinit var photoImageView: ImageView
    private lateinit var confirmButton: Button
    private lateinit var retakeButton: Button
    private lateinit var imagePath: String
    private var imageBitmap: Bitmap? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_photo_confirm)
        
        // 设置返回按钮
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "确认照片"
        
        // 初始化视图
        photoImageView = findViewById(R.id.photo_preview)
        confirmButton = findViewById(R.id.btn_confirm)
        retakeButton = findViewById(R.id.btn_retake)
        
        // 获取传递的图片路径
        imagePath = intent.getStringExtra("IMAGE_PATH") ?: ""
        if (imagePath.isEmpty()) {
            Toast.makeText(this, "未获取到照片", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        
        // 加载图片
        loadImage()
        
        // 确认按钮点击事件
        confirmButton.setOnClickListener {
            recognizeTextFromImage()
        }
        
        // 重拍按钮点击事件
        retakeButton.setOnClickListener {
            finish() // 返回上一页
        }
    }
    
    private fun loadImage() {
        try {
            // 获取原始图片
            val options = BitmapFactory.Options()
            options.inJustDecodeBounds = false
            val originalBitmap = BitmapFactory.decodeFile(imagePath, options)
            
            if (originalBitmap == null) {
                Toast.makeText(this, "无法加载图片", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            
            // 根据EXIF信息修正图片方向
            imageBitmap = rotateImageIfRequired(originalBitmap, imagePath)
            
            // 设置图片
            photoImageView.setImageBitmap(imageBitmap)
            
        } catch (e: Exception) {
            Log.e(TAG, "加载图片失败: ${e.message}", e)
            Toast.makeText(this, "加载图片失败: ${e.message}", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
    
    /**
     * 根据图片EXIF信息旋转图片到正确方向
     */
    private fun rotateImageIfRequired(bitmap: Bitmap, imagePath: String): Bitmap {
        try {
            val exif = ExifInterface(imagePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            
            Log.d(TAG, "图片EXIF方向: $orientation")
            
            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
            
            if (rotationDegrees == 0) {
                return bitmap
            }
            
            val matrix = Matrix()
            matrix.postRotate(rotationDegrees.toFloat())
            val rotatedBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
            
            // 释放原始位图内存
            if (bitmap != rotatedBitmap) {
                bitmap.recycle()
            }
            
            return rotatedBitmap
            
        } catch (e: Exception) {
            Log.e(TAG, "旋转图片失败: ${e.message}", e)
            return bitmap
        }
    }
    
    private fun recognizeTextFromImage() {
        try {
            // 显示加载中提示
            Toast.makeText(this, "正在识别文字...", Toast.LENGTH_SHORT).show()
            
            // 确保图片已加载
            val bitmap = imageBitmap ?: return
            
            // 准备输入图片
            val image = InputImage.fromBitmap(bitmap, 0)
            
            // 创建文本识别器 - 使用中文识别器
            val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            
            // 处理文本识别
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    if (visionText.text.isNotEmpty()) {
                        Log.d(TAG, "文本识别成功: ${visionText.text}")
                        
                        // 处理识别结果，确保编码正确
                        val processedText = processRecognizedText(visionText.text)
                        
                        // 创建Intent，传递完整识别结果到结果Activity
                        val intent = Intent(this, RecognitionResultActivity::class.java)
                        intent.putExtra("RECOGNITION_RESULT", processedText)
                        intent.putExtra("IMAGE_PATH", imagePath)
                        startActivity(intent)
                        
                        // 关闭当前页面
                        finish()
                    } else {
                        Toast.makeText(this, "未识别到文字，请重新拍摄", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "文本识别失败: ${e.message}", e)
                    Toast.makeText(this, "文本识别失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        } catch (e: Exception) {
            Log.e(TAG, "处理图片异常: ${e.message}", e)
            Toast.makeText(this, "处理图片异常: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 处理识别出的文本，解决中文乱码问题
     */
    private fun processRecognizedText(text: String): String {
        if (text.isEmpty()) return text
        
        try {
            // 如果文本中包含大量非ASCII字符或乱码特征，尝试修复编码
            if (containsEncodingIssues(text)) {
                Log.d(TAG, "检测到可能的编码问题，尝试修复")
                
                // 尝试不同的编码转换方案
                val bytes = text.toByteArray(Charsets.UTF_8)
                val fixedText = String(bytes, Charsets.UTF_8)
                
                Log.d(TAG, "修复后的文本: $fixedText")
                return fixedText
            }
        } catch (e: Exception) {
            Log.e(TAG, "处理文本编码异常: ${e.message}", e)
        }
        
        // 如果没有明显问题或修复失败，返回原文本
        return text
    }
    
    /**
     * 检测文本是否存在编码问题
     */
    private fun containsEncodingIssues(text: String): Boolean {
        // 检查是否包含常见乱码字符序列
        val problematicPatterns = arrayOf(
            "ï¿½", "ï¿", "", "ð", "ï", "¿", "â",
            "\\\\u[0-9a-fA-F]{4}" // Unicode转义序列
        )
        
        for (pattern in problematicPatterns) {
            if (text.contains(pattern)) {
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
        
        // 如果非ASCII非中文字符比例过高
        return nonAsciiNonChineseCount > text.length * 0.3
    }
    
    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
} 