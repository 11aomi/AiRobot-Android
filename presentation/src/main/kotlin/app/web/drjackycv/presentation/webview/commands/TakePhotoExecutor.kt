package app.web.drjackycv.presentation.webview.commands

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.Lifecycle
import app.web.drjackycv.presentation.webview.WebResponse
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 拍照命令执行器
 * 
 * 功能说明：
 * - 使用CameraX进行拍照
 * - 检查相机权限
 * - 保存照片并返回路径
 * - 自动压缩图片
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "takePhoto",
 *   data: {
 *     id: 12345  // 照片关联ID（可选）
 *   }
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 * 
 * 响应示例：
 * ```json
 * {
 *   "code": 1,
 *   "data": {
 *     "id": 12345,
 *     "photoPath": "/storage/emulated/0/Android/data/app.web.drjackycv.presentation/files/Pictures/robot_photo_12345_20250115_153045.jpg",
 *     "timestamp": 1234567890,
 *     "message": "拍照成功"
 *   }
 * }
 * ```
 */
class TakePhotoExecutor @Inject constructor(
    @ApplicationContext private val context: Context
) : CommandExecutor {
    
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    // 存储临时的LifecycleOwner，以便后续修改状态
    private var currentLifecycleOwner: LifecycleOwner? = null
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            // 获取照片ID
            val photoId = data["id"]?.jsonPrimitive?.int ?: System.currentTimeMillis().toInt()
            
            Timber.d("takePhoto: photoId=$photoId")
            
            // 1. 检查相机权限
            if (!hasCameraPermission()) {
                return WebResponse.error(
                    message = "相机权限未授予，请在设置中授予相机权限"
                )
            }
            
            // 2. 使用CameraX拍照
            val photoFile = capturePhoto(photoId)
            
            if (photoFile == null || !photoFile.exists()) {
                return WebResponse.error(
                    message = "拍照失败，无法保存照片"
                )
            }
            
            // 3. 压缩图片（如果需要）
            val compressedFile = compressImageIfNeeded(photoFile)
            
            // 4. 添加到MediaStore（Android 10+），使其在相册中可见
            val mediaStoreUri = addPhotoToMediaStore(compressedFile)
            
            val timestamp = System.currentTimeMillis()
            val photoPath = compressedFile.absolutePath
            
            Timber.d("takePhoto成功: photoPath=$photoPath, mediaStoreUri=$mediaStoreUri")
            
            WebResponse.success(
                data = buildJsonObject {
                    put("id", photoId)
                    put("photoPath", photoPath)
                    put("timestamp", timestamp)
                    put("message", "拍照成功")
                    put("fileSize", compressedFile.length())
                    mediaStoreUri?.let { put("mediaStoreUri", it.toString()) }
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "takePhoto失败")
            WebResponse.error(
                message = "拍照失败: ${e.message}"
            )
        }
    }
    
    /**
     * 检查相机权限
     */
    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * 使用CameraX拍照
     */
    private suspend fun capturePhoto(photoId: Int): File? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            try {
                // 创建临时LifecycleOwner
                val lifecycleOwner = createLifecycleOwner()
                currentLifecycleOwner = lifecycleOwner
                
                // 获取CameraProvider
                val cameraProviderFuture: ListenableFuture<ProcessCameraProvider> = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        
                        // 创建ImageCapture用例
                        val imageCapture = ImageCapture.Builder()
                            .setTargetRotation(context.resources.configuration.orientation)
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        
                        // 选择相机（优先使用后置摄像头）
                        val cameraSelector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        } else if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            continuation.resumeWithException(
                                IllegalStateException("没有可用的摄像头")
                            )
                            return@addListener
                        }
                        
                        // 绑定用例到生命周期
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            imageCapture
                        )
                        
                        Timber.d("相机已绑定，准备拍照...")
                        
                        // 创建输出文件
                        val outputFile = createPhotoFile(photoId)
                        
                        // 创建输出选项
                        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                        
                        // 拍照
                        imageCapture.takePicture(
                            outputFileOptions,
                            cameraExecutor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    Timber.d("拍照成功: ${output.savedUri}")
                                    
                                    // 在主线程中解绑相机
                                    mainScope.launch {
                                        try {
                                            cameraProvider.unbindAll()
                                            (lifecycleOwner.lifecycle as? LifecycleRegistry)?.currentState = Lifecycle.State.DESTROYED
                                            currentLifecycleOwner = null
                                        } catch (e: Exception) {
                                            Timber.e(e, "解绑相机失败")
                                        }
                                    }
                                    
                                    continuation.resume(outputFile)
                                }
                                
                                override fun onError(exception: ImageCaptureException) {
                                    Timber.e(exception, "拍照失败")
                                    
                                    // 在主线程中解绑相机
                                    mainScope.launch {
                                        try {
                                            cameraProvider.unbindAll()
                                            (lifecycleOwner.lifecycle as? LifecycleRegistry)?.currentState = Lifecycle.State.DESTROYED
                                            currentLifecycleOwner = null
                                        } catch (e: Exception) {
                                            Timber.e(e, "解绑相机失败")
                                        }
                                    }
                                    
                                    continuation.resumeWithException(exception)
                                }
                            }
                        )
                        
                    } catch (e: Exception) {
                        Timber.e(e, "初始化相机失败")
                        continuation.resumeWithException(e)
                    }
                }, ContextCompat.getMainExecutor(context))
                
            } catch (e: Exception) {
                Timber.e(e, "获取CameraProvider失败")
                continuation.resumeWithException(e)
            }
        }
    }
    
    /**
     * 创建临时LifecycleOwner
     */
    private fun createLifecycleOwner(): LifecycleOwner {
        return object : LifecycleOwner {
            private val lifecycleRegistry = LifecycleRegistry(this).apply {
                currentState = androidx.lifecycle.Lifecycle.State.STARTED
            }
            override val lifecycle: androidx.lifecycle.Lifecycle = lifecycleRegistry
        }
    }
    
    /**
     * 创建照片文件
     * 优先保存到公共Pictures目录，如果失败则保存到应用私有目录
     */
    private fun createPhotoFile(photoId: Int): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            .format(System.currentTimeMillis())
        val fileName = "robot_photo_${photoId}_${timestamp}.jpg"
        
        // 尝试保存到公共Pictures目录（Android 10+使用MediaStore，Android 9及以下使用传统方式）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ 使用MediaStore，但ImageCapture需要File对象
            // 先保存到临时位置，拍照后再复制到MediaStore
            val tempDir = context.getExternalFilesDir("Pictures") 
                ?: context.filesDir.resolve("Pictures").apply { mkdirs() }
            return File(tempDir, fileName)
        } else {
            // Android 9及以下，直接保存到公共Pictures目录
            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val robotPicturesDir = File(picturesDir, "AiRobot")
            if (!robotPicturesDir.exists()) {
                robotPicturesDir.mkdirs()
            }
            return File(robotPicturesDir, fileName)
        }
    }
    
    /**
     * 将照片添加到MediaStore（Android 10+），使其在相册中可见
     */
    private suspend fun addPhotoToMediaStore(photoFile: File): Uri? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Android 9及以下，文件已经在公共目录，不需要额外操作
            return@withContext null
        }
        
        try {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, photoFile.name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AiRobot")
            }
            
            val uri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: return@withContext null
            
            // 复制文件内容到MediaStore
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                photoFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            
            // 通知MediaStore更新
            context.contentResolver.notifyChange(uri, null)
            
            Timber.d("照片已添加到MediaStore: $uri")
            return@withContext uri
        } catch (e: Exception) {
            Timber.e(e, "添加照片到MediaStore失败")
            return@withContext null
        }
    }
    
    /**
     * 压缩图片（如果文件大小超过2MB）
     */
    private suspend fun compressImageIfNeeded(originalFile: File): File = withContext(Dispatchers.IO) {
        val maxSizeBytes = 2 * 1024 * 1024 // 2MB
        
        if (originalFile.length() <= maxSizeBytes) {
            return@withContext originalFile
        }
        
        try {
            Timber.d("图片过大(${originalFile.length()} bytes)，开始压缩...")
            
            // 读取原始图片
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(originalFile.absolutePath, options)
            
            // 计算缩放比例
            val scale = calculateInSampleSize(options, maxSizeBytes.toLong())
            
            // 重新加载图片
            val scaledOptions = BitmapFactory.Options().apply {
                inSampleSize = scale
            }
            var bitmap = BitmapFactory.decodeFile(originalFile.absolutePath, scaledOptions)
                ?: return@withContext originalFile
            
            // 如果还是太大，进一步压缩质量
            var quality = 90
            var compressedFile = originalFile
            var outputStream: FileOutputStream? = null
            
            while (compressedFile.length() > maxSizeBytes && quality > 50) {
                outputStream?.close()
                
                val compressedPath = originalFile.absolutePath.replace(
                    ".jpg",
                    "_compressed_${quality}.jpg"
                )
                compressedFile = File(compressedPath)
                
                outputStream = FileOutputStream(compressedFile)
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                outputStream.flush()
                
                quality -= 10
                Timber.d("压缩质量: $quality%, 文件大小: ${compressedFile.length()} bytes")
            }
            
            outputStream?.close()
            
            // 如果压缩后的文件更小，替换原文件
            if (compressedFile.exists() && compressedFile.length() < originalFile.length()) {
                originalFile.delete()
                compressedFile.renameTo(originalFile)
                Timber.d("压缩完成: ${originalFile.length()} bytes")
                return@withContext originalFile
            } else {
                compressedFile.delete()
                return@withContext originalFile
            }
            
        } catch (e: Exception) {
            Timber.e(e, "压缩图片失败")
            return@withContext originalFile
        }
    }
    
    /**
     * 计算图片采样率
     */
    private fun calculateInSampleSize(options: BitmapFactory.Options, maxSizeBytes: Long): Int {
        val imageHeight = options.outHeight.toLong()
        val imageWidth = options.outWidth.toLong()
        var inSampleSize = 1
        
        // 估算原始图片大小（每个像素4字节）
        val estimatedSize = imageHeight * imageWidth * 4
        
        if (estimatedSize > maxSizeBytes) {
            val halfHeight = imageHeight / 2
            val halfWidth = imageWidth / 2
            
            while ((halfHeight / inSampleSize) * (halfWidth / inSampleSize) * 4 > maxSizeBytes) {
                inSampleSize *= 2
            }
        }
        
        return inSampleSize
    }
}
