package jp.tanalab.rep

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.pose.PoseLandmark
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private val viewModel: ExerciseViewModel by viewModels()
    private lateinit var feedbackManager: FeedbackManager
    private lateinit var cameraExecutor: ExecutorService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        feedbackManager = FeedbackManager(this)
        viewModel.initFeedback(feedbackManager)
        cameraExecutor = Executors.newSingleThreadExecutor()

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(viewModel)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        feedbackManager.release()
        cameraExecutor.shutdown()
    }
}

@Composable
fun MainScreen(viewModel: ExerciseViewModel) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        containerColor = Color.Black,
        bottomBar = {
            NavigationBar(
                containerColor = Color.Black,
                contentColor = Color.Cyan
            ) {
                NavigationBarItem(
                    selected = viewModel.currentMode == ExerciseMode.SQUAT,
                    onClick = { 
                        viewModel.resetWorkout()
                        viewModel.currentMode = ExerciseMode.SQUAT 
                    },
                    label = { Text("SQUAT", color = if (viewModel.currentMode == ExerciseMode.SQUAT) Color.Cyan else Color.Gray) },
                    icon = { Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = if (viewModel.currentMode == ExerciseMode.SQUAT) Color.Cyan else Color.Gray) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = Color.Cyan.copy(alpha = 0.2f)
                    )
                )
                NavigationBarItem(
                    selected = viewModel.currentMode == ExerciseMode.PUSH_UP,
                    onClick = { 
                        viewModel.resetWorkout()
                        viewModel.currentMode = ExerciseMode.PUSH_UP 
                    },
                    label = { Text("PUSH-UP", color = if (viewModel.currentMode == ExerciseMode.PUSH_UP) Color.Cyan else Color.Gray) },
                    icon = { Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = if (viewModel.currentMode == ExerciseMode.PUSH_UP) Color.Cyan else Color.Gray) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = Color.Cyan.copy(alpha = 0.2f)
                    )
                )
                NavigationBarItem(
                    selected = viewModel.currentMode == ExerciseMode.HISTORY,
                    onClick = { 
                        viewModel.resetWorkout()
                        viewModel.currentMode = ExerciseMode.HISTORY 
                        viewModel.loadHistory()
                    },
                    label = { Text("DATA", color = if (viewModel.currentMode == ExerciseMode.HISTORY) Color.Cyan else Color.Gray) },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = if (viewModel.currentMode == ExerciseMode.HISTORY) Color.Cyan else Color.Gray) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = Color.Cyan.copy(alpha = 0.2f)
                    )
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (viewModel.currentMode) {
                ExerciseMode.HISTORY -> {
                    HistoryScreen(viewModel)
                }
                else -> {
                    if (viewModel.status == WorkoutStatus.IDLE) {
                        WorkoutConfigScreen(viewModel)
                    } else {
                        WorkoutExecutionScreen(viewModel, hasCameraPermission)
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutConfigScreen(viewModel: ExerciseViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A237E), Color(0xFF000000)),
                    center = Offset(0.5f, 0.5f),
                    radius = 2000f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            
            Icon(
                imageVector = if (viewModel.currentMode == ExerciseMode.SQUAT) Icons.Default.AccessibilityNew else Icons.Default.FitnessCenter,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = Color.Cyan
            )
            
            Text(
                text = if (viewModel.currentMode == ExerciseMode.SQUAT) "SQUAT MISSION" else "PUSH-UP MISSION",
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "INITIALIZING PARAMETERS...",
                fontSize = 12.sp,
                color = Color.Cyan.copy(alpha = 0.7f),
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(48.dp))
            
            viewModel.sensorErrorMessage?.let {
                Text(it, color = Color.Red, modifier = Modifier.padding(bottom = 16.dp))
            }

            // Target Reps Card
            FuturisticSliderCard(
                label = "TARGET REPS",
                value = viewModel.targetReps.toFloat(),
                onValueChange = { viewModel.targetReps = it.toInt() },
                range = 5f..50f,
                unit = "reps"
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Target Sets Card
            FuturisticSliderCard(
                label = "TOTAL SETS",
                value = viewModel.targetSets.toFloat(),
                onValueChange = { viewModel.targetSets = it.toInt() },
                range = 1f..10f,
                unit = "sets"
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Rest Time Card
            FuturisticSliderCard(
                label = "REST DURATION",
                value = viewModel.restTimeSeconds.toFloat(),
                onValueChange = { viewModel.restTimeSeconds = it.toInt() },
                range = 10f..120f,
                unit = "sec"
            )

            Spacer(modifier = Modifier.weight(1f))
            
            Button(
                onClick = { viewModel.startWorkout() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Cyan,
                    contentColor = Color.Black
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Text("EXECUTE WORKOUT", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun FuturisticSliderCard(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    unit: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White.copy(alpha = 0.05f),
        shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.Cyan.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("${value.toInt()} $unit", color = Color.Cyan, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = Color.Cyan,
                    activeTrackColor = Color.Cyan,
                    inactiveTrackColor = Color.Cyan.copy(alpha = 0.2f)
                )
            )
        }
    }
}

@Composable
fun WorkoutExecutionScreen(viewModel: ExerciseViewModel, hasCameraPermission: Boolean) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (viewModel.currentMode) {
            ExerciseMode.SQUAT -> {
                if (hasCameraPermission) {
                    SquatModeScreen(viewModel)
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Camera permission required")
                    }
                }
            }
            ExerciseMode.PUSH_UP -> {
                PushUpModeScreen(viewModel)
            }
            else -> {}
        }
        
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomCenter) {
            OutlinedButton(
                onClick = { viewModel.resetWorkout() },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f)),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ABORT MISSION", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
        }
    }
}

@Composable
fun SquatModeScreen(viewModel: ExerciseViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    var poseData by remember { mutableStateOf<PoseData?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val executor = ContextCompat.getMainExecutor(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also {
                            it.setAnalyzer(
                                ContextCompat.getMainExecutor(ctx),
                                PoseAnalyzer(
                                    onPoseDetected = { data ->
                                        poseData = data
                                    },
                                    onSquat = {
                                        viewModel.onSquatPerformed()
                                    }
                                )
                            )
                        }

                    val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageAnalysis
                        )
                    } catch (e: Exception) {
                        Log.e("Rep", "Use case binding failed", e)
                    }
                }, executor)
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        poseData?.let { data ->
            PoseCanvas(data = data)
            StatusBorder(isVisible = data.isFullBodyVisible)
        } ?: run {
            StatusBorder(isVisible = false)
        }

        CounterOverlay(viewModel, poseData?.angle)
    }
}

@Composable
fun PushUpModeScreen(viewModel: ExerciseViewModel) {
    val context = LocalContext.current
    
    DisposableEffect(Unit) {
        val proximityManager = ProximityManager(
            context = context,
            onPushUp = { viewModel.onPushUpPerformed() },
            onSensorMissing = { viewModel.onSensorMissing() }
        )
        proximityManager.start()
        
        onDispose {
            proximityManager.stop()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CounterOverlay(viewModel)
    }
}

@Composable
fun StatusBorder(isVisible: Boolean) {
    val color = if (isVisible) Color.Green else Color.Red
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokeWidth = 60f
        drawRect(
            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.5f), Color.Transparent), startY = 0f, endY = strokeWidth),
            size = androidx.compose.ui.geometry.Size(size.width, strokeWidth)
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, color.copy(alpha = 0.5f)), startY = size.height - strokeWidth, endY = size.height),
            topLeft = Offset(0f, size.height - strokeWidth),
            size = androidx.compose.ui.geometry.Size(size.width, strokeWidth)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(color.copy(alpha = 0.5f), Color.Transparent), startX = 0f, endX = strokeWidth),
            size = androidx.compose.ui.geometry.Size(strokeWidth, size.height)
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, color.copy(alpha = 0.5f)), startX = size.width - strokeWidth, endX = size.width),
            topLeft = Offset(size.width - strokeWidth, 0f),
            size = androidx.compose.ui.geometry.Size(strokeWidth, size.height)
        )
    }
}

@Composable
fun PoseCanvas(data: PoseData) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scaleX = size.width / data.imageWidth
        val scaleY = size.height / data.imageHeight
        
        fun getOffset(type: Int): Offset? {
            val landmark = data.landmarks.find { it.type == type } ?: return null
            val x = size.width - (landmark.position.x * scaleX)
            val y = landmark.position.y * scaleY
            return Offset(x, y)
        }

        val connections = listOf(
            PoseLandmark.LEFT_EAR to PoseLandmark.LEFT_EYE,
            PoseLandmark.LEFT_EYE to PoseLandmark.NOSE,
            PoseLandmark.NOSE to PoseLandmark.RIGHT_EYE,
            PoseLandmark.RIGHT_EYE to PoseLandmark.RIGHT_EAR,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
            PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
            PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
            PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
            PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
            PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
            PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
            PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE
        )

        connections.forEach { (startType, endType) ->
            val start = getOffset(startType)
            val end = getOffset(endType)
            if (start != null && end != null) {
                drawLine(color = Color.Green, start = start, end = end, strokeWidth = 8f, cap = StrokeCap.Round)
            }
        }
        
        data.landmarks.forEach { landmark ->
            val x = size.width - (landmark.position.x * scaleX)
            val y = landmark.position.y * scaleY
            drawCircle(color = Color.Cyan, center = Offset(x, y), radius = 5f)
        }
    }
}

@Composable
fun CounterOverlay(viewModel: ExerciseViewModel, angle: Double? = null) {
    val label = if (viewModel.currentMode == ExerciseMode.SQUAT) "SQUAT MODE" else "PUSH-UP MODE"
    
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        if (viewModel.status == WorkoutStatus.COUNTDOWN) {
            Text("GET READY", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.Cyan)
            Text("${viewModel.countdownSeconds}", fontSize = 120.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("PREPARING SYSTEM...", fontSize = 14.sp, color = Color.Cyan.copy(alpha = 0.6f), letterSpacing = 4.sp)
        } else if (viewModel.status == WorkoutStatus.RESTING) {
            Text("REST PHASE", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.Yellow)
            Text("${viewModel.remainingRestTime}s", fontSize = 100.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("RECHARGING FOR SET ${viewModel.currentSet + 1}", fontSize = 14.sp, color = Color.Yellow.copy(alpha = 0.6f), letterSpacing = 2.sp)
        } else if (viewModel.status == WorkoutStatus.FINISHED) {
            Text("MISSION COMPLETE", fontSize = 36.sp, fontWeight = FontWeight.Black, color = Color.Green)
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(100.dp), tint = Color.Green)
            Text("ALL PARAMETERS ACHIEVED", fontSize = 14.sp, color = Color.Green.copy(alpha = 0.6f), letterSpacing = 2.sp)
        } else {
            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Cyan, letterSpacing = 4.sp)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Box(contentAlignment = Alignment.Center) {
                val progress = if (viewModel.targetReps > 0) viewModel.currentCount.toFloat() / viewModel.targetReps else 0f
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(220.dp),
                    color = Color.Cyan,
                    strokeWidth = 4.dp,
                    trackColor = Color.Cyan.copy(alpha = 0.1f)
                )
                // Outer glow effect simulated with another indicator
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(230.dp),
                    color = Color.Cyan.copy(alpha = 0.3f),
                    strokeWidth = 1.dp
                )
                
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        viewModel.currentCount.toString(), 
                        fontSize = 100.sp, 
                        fontWeight = FontWeight.Black, 
                        color = Color.White
                    )
                    Text("REPS", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Cyan)
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("SET ", fontSize = 18.sp, color = Color.Gray)
                Text("${viewModel.currentSet}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(" / ${viewModel.targetSets}", fontSize = 18.sp, color = Color.Gray)
            }
            
            if (angle != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = Color.Cyan.copy(alpha = 0.1f),
                    shape = MaterialTheme.shapes.small,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.Cyan.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "FLEX: ${angle.toInt()}°",
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Cyan,
                        letterSpacing = 2.sp
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(viewModel: ExerciseViewModel) {
    val history = viewModel.historyList
    val calendar = viewModel.calendarDate
    val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val monthYearText = monthFormat.format(calendar.time).uppercase()
    
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val tempCal = calendar.clone() as Calendar
    tempCal.set(Calendar.DAY_OF_MONTH, 1)
    val firstDayOfWeek = tempCal.get(Calendar.DAY_OF_WEEK) - 1 
    
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { viewModel.prevMonth() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Prev", tint = Color.Cyan)
            }
            Text(monthYearText, fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 2.sp)
            IconButton(onClick = { viewModel.nextMonth() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = Color.Cyan)
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = Color.Cyan.copy(alpha = 0.5f))
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier.weight(1f)
        ) {
            items(firstDayOfWeek) { Box(modifier = Modifier.aspectRatio(1f)) }
            
            items(daysInMonth) { day ->
                val dayNum = day + 1
                val checkCal = calendar.clone() as Calendar
                checkCal.set(Calendar.DAY_OF_MONTH, dayNum)
                val dateStr = dateFormat.format(checkCal.time)
                
                val dailyRecords = history.filter { it.date == dateStr }
                val squats = dailyRecords.find { it.type == "SQUAT" }?.reps ?: 0
                val pushups = dailyRecords.find { it.type == "PUSH_UP" }?.reps ?: 0
                
                Surface(
                    modifier = Modifier
                        .aspectRatio(0.8f)
                        .padding(2.dp),
                    color = if (squats > 0 || pushups > 0) Color.Cyan.copy(alpha = 0.15f) else Color.Transparent,
                    shape = MaterialTheme.shapes.small,
                    border = if (squats > 0 || pushups > 0) androidx.compose.foundation.BorderStroke(0.5.dp, Color.Cyan.copy(alpha = 0.3f)) else null
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(dayNum.toString(), fontWeight = FontWeight.Bold, color = if (squats > 0 || pushups > 0) Color.White else Color.Gray)
                        if (squats > 0) {
                            Text("S$squats", fontSize = 9.sp, color = Color.Green, fontWeight = FontWeight.Bold)
                        }
                        if (pushups > 0) {
                            Text("P$pushups", fontSize = 9.sp, color = Color(0xFF00B0FF), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        
        // Month Summary Card
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            color = Color.White.copy(alpha = 0.05f),
            shape = MaterialTheme.shapes.medium,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.Cyan.copy(alpha = 0.2f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("MONTHLY ARCHIVE", fontWeight = FontWeight.Black, color = Color.Cyan, fontSize = 12.sp, letterSpacing = 2.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    WorkoutSummaryItem("SQUATS", history.filter { it.type == "SQUAT" }.sumOf { it.reps }.toString(), Color.Green)
                    WorkoutSummaryItem("PUSH-UPS", history.filter { it.type == "PUSH_UP" }.sumOf { it.reps }.toString(), Color(0xFF00B0FF))
                }
            }
        }
    }
}

@Composable
fun WorkoutSummaryItem(label: String, value: String, color: Color) {
    Column {
        Text(label, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Black, color = color)
    }
}
