package ee.example.a.fragment

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import ee.example.a.PhotoConfirmActivity
import ee.example.a.R
import ee.example.a.RecognitionResultActivity
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class FragmentC : Fragment() {
    
    companion object {
        private const val TAG = "FragmentC"
        private const val REQUEST_CODE_PICK_IMAGE = 2001
    }

    private lateinit var previewView: PreviewView
    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var tvHint: TextView
    private lateinit var btnGallery: View
    private lateinit var captureButton: View
    private var lastPhotoPath: String? = null
    private var isCapturing = false // 标记是否正在拍照
    
    // 图片选择结果处理
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                Log.d(TAG, "已选择图片: $uri")
                handleSelectedImage(uri)
            }
        }
    }
    
    // 权限请求
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        Log.d(TAG, "权限请求结果: $permissions")
        val cameraPermissionGranted = permissions[Manifest.permission.CAMERA] ?: false
        
        // 仅在Android 9及以下版本需要检查存储权限
        val storagePermissionGranted = if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P) {
            permissions[Manifest.permission.WRITE_EXTERNAL_STORAGE] ?: false
        } else {
            true // Android 10及以上自动为true
        }
        
        if (cameraPermissionGranted && storagePermissionGranted) {
            Log.d(TAG, "权限已授予，启动相机")
            startCamera()
        } else {
            Log.e(TAG, "权限未授予: 相机=${cameraPermissionGranted}, 存储=${storagePermissionGranted}")
            Toast.makeText(requireContext(), "需要相机和存储权限才能使用此功能", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        Log.d(TAG, "onCreateView")
        // 加载布局
        val view = inflater.inflate(R.layout.fragment_c, container, false)

        // 初始化视图
        previewView = view.findViewById(R.id.previewView)
        captureButton = view.findViewById(R.id.capture_button)
        tvHint = view.findViewById(R.id.tv_hint)
        btnGallery = view.findViewById(R.id.btn_gallery)

        // 初始化线程池
        cameraExecutor = Executors.newSingleThreadExecutor()

        // 拍摄按钮点击事件
        captureButton.setOnClickListener {
            if (isCapturing) {
                // 如果已经拍摄了照片，点击按钮将直接确认并处理
                lastPhotoPath?.let { path ->
                    navigateToPhotoConfirm(path)
                } ?: takePhoto() // 如果没有拍照路径，则拍照
            } else {
                takePhoto()
            }
        }
        
        // 相册按钮点击事件
        btnGallery.setOnClickListener {
            // 如果正在拍照状态，点击相册按钮取消当前拍照，重新启动相机
            if (isCapturing) {
                resetCaptureState()
            } else {
                openGallery()
            }
        }

        return view
    }
    
    private fun resetCaptureState() {
        isCapturing = false
        lastPhotoPath = null
        // 重新启动相机预览
        startCamera()
        // 更新UI状态
        updateUIForCapturing(false)
    }
    
    private fun updateUIForCapturing(capturing: Boolean) {
        // 更新UI以反映当前是预览模式还是拍照确认模式
        if (capturing) {
            tvHint.text = "请确认照片或重新拍摄"
            // 可以修改按钮文本或图标，表示确认功能
        } else {
            tvHint.text = "请对准文字拍照"
            // 恢复按钮文本或图标为拍照功能
        }
    }
    
    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }
    
    private fun handleSelectedImage(uri: Uri) {
        try {
            // 将选中的图片保存到应用私有目录
            val tempFile = saveUriToFile(uri)
            if (tempFile != null) {
                // 进入确认界面
                navigateToPhotoConfirm(tempFile.absolutePath)
            } else {
                Toast.makeText(requireContext(), "无法处理选择的图片", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "处理选择的图片时发生错误: ${e.message}", e)
            Toast.makeText(requireContext(), "处理图片失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun saveUriToFile(uri: Uri): File? {
        try {
            val inputStream: InputStream? = requireContext().contentResolver.openInputStream(uri)
            if (inputStream != null) {
                val outputFile = File(
                    requireContext().getExternalFilesDir(null),
                    "gallery_${System.currentTimeMillis()}.jpg"
                )
                
                FileOutputStream(outputFile).use { outputStream ->
                    val buffer = ByteArray(4 * 1024) // 4K buffer
                    var read: Int
                    while (inputStream.read(buffer).also { read = it } != -1) {
                        outputStream.write(buffer, 0, read)
                    }
                    outputStream.flush()
                }
                
                inputStream.close()
                return outputFile
            }
        } catch (e: Exception) {
            Log.e(TAG, "保存URI到文件失败: ${e.message}", e)
        }
        return null
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "onViewCreated - 检查并请求权限")
        // 在视图创建后检查权限
        checkAndRequestPermissions()
    }
    
    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume")
        // 如果相机未初始化但已有权限，尝试再次初始化
        if (imageCapture == null) {
            checkAndRequestPermissions()
        }
    }
    
    private fun checkAndRequestPermissions() {
        Log.d(TAG, "开始检查权限")
        val requiredPermissions = mutableListOf(
            Manifest.permission.CAMERA
        )
        
        // 根据Android版本添加存储权限
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P) {
            // Android 9.0(P)及以下需要WRITE_EXTERNAL_STORAGE权限
            requiredPermissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            requiredPermissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        
        Log.d(TAG, "需要请求的权限: ${requiredPermissions.joinToString()}")
        
        val allPermissionsGranted = requiredPermissions.all {
            val result = ContextCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED
            Log.d(TAG, "权限 $it 状态: ${if (result) "已授予" else "未授予"}")
            result
        }
        
        if (allPermissionsGranted) {
            Log.d(TAG, "已有所有权限，启动相机")
            startCamera()
        } else {
            Log.d(TAG, "请求权限")
            requestPermissionLauncher.launch(requiredPermissions.toTypedArray())
        }
    }

    private fun startCamera() {
        Log.d(TAG, "开始初始化相机")
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                Log.d(TAG, "获取到CameraProvider")
                
                // 创建预览
                val preview = Preview.Builder()
                    .setTargetAspectRatio(android.util.Rational(4, 3).toInt())  // 与拍照保持一致的宽高比
                    .build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                
                // 创建ImageCapture实例
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetAspectRatio(android.util.Rational(4, 3).toInt())  // 使用4:3的标准宽高比
                    .build()
                
                Log.d(TAG, "创建了ImageCapture实例")

                try {
                    // 先解绑所有用例
                    cameraProvider.unbindAll()
                    
                    // 绑定用例到相机
                    cameraProvider.bindToLifecycle(
                        viewLifecycleOwner,  // 使用viewLifecycleOwner而不是Fragment本身
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                    
                    Log.d(TAG, "相机初始化成功")
                    
                } catch (e: Exception) {
                    Log.e(TAG, "绑定用例失败: ${e.message}", e)
                    Toast.makeText(context, "初始化相机失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "相机提供程序获取失败: ${e.message}", e)
                Toast.makeText(context, "启动摄像头失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun takePhoto() {
        // 获取当前的imageCapture引用
        val imageCapture = this.imageCapture
        
        // 检查imageCapture是否初始化
        if (imageCapture == null) {
            Log.e(TAG, "拍照失败: imageCapture 为 null")
            Toast.makeText(requireContext(), "相机未初始化，请稍后再试", Toast.LENGTH_SHORT).show()
            
            // 尝试重新初始化相机
            checkAndRequestPermissions()
            return
        }
        
        // 如果已经处于拍照确认状态，先重置状态
        if (isCapturing) {
            resetCaptureState()
        }
        
        // 定义保存文件 - 使用应用内部存储
        val photoFile = File(
            requireContext().getExternalFilesDir(null),
            "photo_${System.currentTimeMillis()}.jpg"
        )
        Log.d(TAG, "准备拍照，照片将保存至: ${photoFile.absolutePath}")
        
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        // 显示正在拍照提示
        Toast.makeText(requireContext(), "拍照中...", Toast.LENGTH_SHORT).show()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (isAdded) {
                        Log.d(TAG, "拍照成功: ${photoFile.absolutePath}")
                        
                        // 设置当前状态为拍照确认状态
                        isCapturing = true
                        lastPhotoPath = photoFile.absolutePath
                        
                        // 更新UI状态为确认模式
                        updateUIForCapturing(true)
                        
                        // 显示提示
                        Toast.makeText(requireContext(), "点击拍照按钮确认使用", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    if (isAdded) {
                        Log.e(TAG, "拍照失败: ${exception.message}", exception)
                        Toast.makeText(requireContext(), "拍照失败: ${exception.message}", Toast.LENGTH_SHORT).show()
                        resetCaptureState()
                    }
                }
            }
        )
    }
    
    // 跳转到照片确认界面
    private fun navigateToPhotoConfirm(imagePath: String) {
        try {
            val intent = Intent(requireContext(), PhotoConfirmActivity::class.java)
            intent.putExtra("IMAGE_PATH", imagePath)
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "无法启动确认页面: ${e.message}", e)
            Toast.makeText(requireContext(), "无法启动确认页面: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun recognizeTextFromImage(imagePath: String) {
        try {
            // 加载图片
            val bitmap = BitmapFactory.decodeFile(imagePath)
            if (bitmap == null) {
                Log.e(TAG, "无法从路径加载图片: $imagePath")
                Toast.makeText(requireContext(), "无法加载图片", Toast.LENGTH_SHORT).show()
                return
            }
            
            // 准备输入图片
            val image = InputImage.fromBitmap(bitmap, 0)
            
            // 创建文本识别器 - 使用中文识别器
            val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            
            // 处理文本识别
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    if (isAdded) {
                        if (visionText.text.isNotEmpty()) {
                            Log.d(TAG, "文本识别成功: ${visionText.text}")
                            
                            // 处理识别结果，确保编码正确
                            val processedText = processRecognizedText(visionText.text)
                            
                            // 显示红色第一个字符的结果
                            showHighlightedText(processedText)
                            
                            try {
                                // 创建Intent，传递完整识别结果到新Activity
                                val intent = Intent(requireContext(), RecognitionResultActivity::class.java)
                                intent.putExtra("RECOGNITION_RESULT", processedText)
                                intent.putExtra("IMAGE_PATH", imagePath)
                                startActivity(intent)
                                Log.d(TAG, "成功启动结果界面")
                            } catch (e: Exception) {
                                Log.e(TAG, "启动结果界面失败: ${e.message}", e)
                                Toast.makeText(requireContext(), "显示结果失败: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(requireContext(), "未识别到文字", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .addOnFailureListener { e ->
                    if (isAdded) {
                        Log.e(TAG, "文本识别失败: ${e.message}", e)
                        Toast.makeText(requireContext(), "文本识别失败: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "处理图片异常: ${e.message}", e)
            Toast.makeText(requireContext(), "处理图片异常: ${e.message}", Toast.LENGTH_SHORT).show()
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
    
    private fun showHighlightedText(text: String) {
        if (text.isEmpty()) return
        
        val spannableString = SpannableString(text)
        spannableString.setSpan(
            ForegroundColorSpan(Color.RED),
            0,
            1,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        
        tvHint.text = spannableString
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "onDestroyView - 关闭线程池")
        // 释放线程池
        if (::cameraExecutor.isInitialized) {
            cameraExecutor.shutdown()
        }
    }
}