package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.UserPreferences
import com.example.ui.components.BoardBox3DButton
import com.example.ui.components.BoardBox3DOutlinedButton
import com.example.ui.components.BoardBoxBackdrop
import com.example.ui.components.BoardBoxTopBar
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.ThemeSurfaceCard
import java.io.File

@Composable
fun ProfileSelfieScreen(
    prefs: UserPreferences,
    isFirstLaunchOnboarding: Boolean,
    onSaveName: (String) -> Unit,
    onSaveCameraFile: (File) -> Unit,
    onSaveGalleryUri: (Uri) -> Unit,
    onDeleteAvatar: () -> Unit,
    onToggleShareAvatar: (Boolean) -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var nameDraft by remember(prefs.playerName) { mutableStateOf(prefs.playerName) }
    var showCameraCapture by remember { mutableStateOf(false) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        if (granted) showCameraCapture = true
    }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSaveGalleryUri(uri)
    }

    BackHandler(enabled = showCameraCapture || pendingCaptureFile != null) {
        if (pendingCaptureFile != null) {
            pendingCaptureFile = null
        } else {
            showCameraCapture = false
        }
    }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = if (isFirstLaunchOnboarding) "خوش آمدید به میزِ بازی" else "پروفایل و سلفی بازیکن",
                    subtitleFa = "تصویر شما به‌جای آواتار معمولی در بازی‌ها نمایش داده می‌شود",
                    onBack = if (isFirstLaunchOnboarding) null else onFinish
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (showCameraCapture && hasCameraPerm && pendingCaptureFile == null) {
                    FrontCameraCaptureBox(
                        onCaptured = { file -> pendingCaptureFile = file },
                        onCancel = { showCameraCapture = false }
                    )
                } else if (pendingCaptureFile != null) {
                    ThemeSurfaceCard(highlighted = true) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("پیش‌نمایش سلفی", style = MaterialTheme.typography.titleMedium)
                            AsyncImage(
                                model = pendingCaptureFile,
                                contentDescription = "پیش‌نمایش سلفی",
                                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(24.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BoardBox3DButton(
                                    onClick = {
                                        onSaveCameraFile(pendingCaptureFile!!)
                                        pendingCaptureFile = null
                                        showCameraCapture = false
                                    },
                                    modifier = Modifier.weight(1f).testTag("confirm_selfie_btn")
                                ) {
                                    Text("تأیید عکس")
                                }
                                BoardBox3DOutlinedButton(
                                    onClick = { pendingCaptureFile = null },
                                    modifier = Modifier.weight(1f).testTag("retake_selfie_btn")
                                ) {
                                    Text("گرفتن مجدد")
                                }
                            }
                        }
                    }
                } else {
                    PlayerAvatarBadge(
                        name = nameDraft,
                        avatarPathOrBase64 = prefs.avatarPath,
                        colorIndex = 0,
                        isBot = false,
                        size = 112.dp,
                        isHighlighted = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BoardBox3DButton(
                            onClick = {
                                if (hasCameraPerm) showCameraCapture = true
                                else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).testTag("open_selfie_camera_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (prefs.avatarPath == null) "گرفتن سلفی" else "تغییر سلفی")
                        }
                        BoardBox3DOutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("pick_gallery_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("از گالری")
                        }
                    }

                    if (prefs.avatarPath != null) {
                        BoardBox3DOutlinedButton(
                            onClick = onDeleteAvatar,
                            contentColor = MaterialTheme.colorScheme.error,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                            modifier = Modifier.testTag("delete_avatar_btn")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(4.dp))
                            Text("حذف تصویر پروفایل", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                ThemeSurfaceCard(modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = {
                                nameDraft = it
                                onSaveName(it)
                            },
                            label = { Text("نام بازیکن") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ارسال تصویر فشرده در بازی محلی", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "تصویر اصلی فقط در حافظه خصوصی دستگاه می‌ماند. هیچ تشخیص بیومتریکی انجام نمی‌شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.shareAvatarInMultiplayer,
                                onCheckedChange = onToggleShareAvatar
                            )
                        }
                    }
                }

                BoardBox3DButton(
                    onClick = {
                        onSaveName(nameDraft)
                        onFinish()
                    },
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).heightIn(min = 52.dp).testTag("profile_done_btn")
                ) {
                    Text(if (isFirstLaunchOnboarding) "ورود به میزِ بازی" else "ذخیره و بازگشت")
                }
            }
        }
    }
}

@Composable
private fun FrontCameraCaptureBox(
    onCaptured: (File) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }

    ThemeSurfaceCard(highlighted = true) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("دوربین سلفی", style = MaterialTheme.typography.titleMedium)
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        runCatching {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview,
                                imageCapture
                            )
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(18.dp))
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BoardBox3DButton(
                    onClick = {
                        val outFile = File(context.cacheDir, "selfie_tmp_${System.currentTimeMillis()}.jpg")
                        val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
                        imageCapture.takePicture(
                            outputOptions,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    onCaptured(outFile)
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    onCancel()
                                }
                            }
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Camera, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("ثبت عکس")
                }
                BoardBox3DOutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("انصراف")
                }
            }
        }
    }
}
