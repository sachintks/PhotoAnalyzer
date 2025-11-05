package com.example.photoanalyzer


import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Size
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                App()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // Add this annotation
@Composable
fun App() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var results by remember { mutableStateOf<List<Pair<String, Float>>>(emptyList()) }
    val scope = rememberCoroutineScope()

    // Photo picker launcher
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? -> imageUri = uri; results = emptyList()  }
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("AI Image Labeling Demo") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Button(onClick = {
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                Text("Pick an Image")
            }

            Spacer(Modifier.height(16.dp))

            // Display chosen image
            if (imageUri != null) {
                val painter = rememberAsyncImagePainter(
                    ImageRequest.Builder(context)
                        .data(imageUri)
                        .size(Size.ORIGINAL)
                        .build()
                )

                Image(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                )

                Spacer(Modifier.height(12.dp))

                Button(onClick = {
                    val drawable = (painter.state as? coil.compose.AsyncImagePainter.State.Success)?.result?.drawable
                    val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: drawable?.toBitmap()
                    if (bitmap != null) {
                        scope.launch {
                            results = labelImageOnDevice(bitmap)
                        }
                    }
                }) {
                    Text("Run AI Model")
                }
            }

            Spacer(Modifier.height(24.dp))

            if (results.isNotEmpty()) {
                Text("Predictions:", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                results.take(5).forEach { (label, score) ->
                    Text("• $label  ${(score * 100).format(1)}%")
                }
            }
        }
    }
}

suspend fun labelImageOnDevice(bitmap: Bitmap): List<Pair<String, Float>> {
    val image = InputImage.fromBitmap(bitmap, 0)
    val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
    val labels = labeler.process(image).await()
    return labels.map { it.text to it.confidence }
}

fun Float.format(digits: Int) = "%.${digits}f".format(this)
