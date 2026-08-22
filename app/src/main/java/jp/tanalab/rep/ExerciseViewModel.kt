package jp.tanalab.rep

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ExerciseMode {
    SQUAT, PUSH_UP, HISTORY
}

enum class WorkoutStatus {
    IDLE, COUNTDOWN, ACTIVE, RESTING, FINISHED
}

class ExerciseViewModel(application: Application) : AndroidViewModel(application) {
    var currentCount by mutableIntStateOf(0)
        private set
    
    var currentSet by mutableIntStateOf(1)
        private set

    var targetReps by mutableIntStateOf(10)
    var targetSets by mutableIntStateOf(3)
    var restTimeSeconds by mutableIntStateOf(30)
    
    var remainingRestTime by mutableIntStateOf(0)
        private set

    var countdownSeconds by mutableIntStateOf(0)
        private set

    var currentMode by mutableStateOf(ExerciseMode.SQUAT)
    var status by mutableStateOf(WorkoutStatus.IDLE)
        private set
    
    var sensorErrorMessage by mutableStateOf<String?>(null)

    private var feedbackManager: FeedbackManager? = null
    private var timerJob: Job? = null
    private val historyManager = HistoryManager(application)
    
    var historyList by mutableStateOf(emptyList<WorkoutRecord>())
        private set

    var calendarDate by mutableStateOf<Calendar>(Calendar.getInstance())
        private set

    fun initFeedback(manager: FeedbackManager) {
        this.feedbackManager = manager
    }
    
    fun nextMonth() {
        val newCal = calendarDate.clone() as Calendar
        newCal.add(Calendar.MONTH, 1)
        calendarDate = newCal
    }

    fun prevMonth() {
        val newCal = calendarDate.clone() as Calendar
        newCal.add(Calendar.MONTH, -1)
        calendarDate = newCal
    }

    fun loadHistory() {
        historyList = historyManager.getHistory()
    }

    fun startWorkout() {
        sensorErrorMessage = null
        status = WorkoutStatus.COUNTDOWN
        countdownSeconds = 5
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (countdownSeconds > 0) {
                feedbackManager?.playLowBeep()
                delay(1000)
                countdownSeconds--
            }
            feedbackManager?.playHighBeep()
            currentCount = 0
            currentSet = 1
            status = WorkoutStatus.ACTIVE
        }
    }

    fun onSquatPerformed() {
        if (status != WorkoutStatus.ACTIVE || currentMode != ExerciseMode.SQUAT) return
        incrementCount()
    }

    fun onPushUpPerformed() {
        if (status != WorkoutStatus.ACTIVE || currentMode != ExerciseMode.PUSH_UP) return
        incrementCount()
    }
    
    fun onSensorMissing() {
        sensorErrorMessage = "Proximity sensor not found on this device."
        status = WorkoutStatus.IDLE
    }

    private fun incrementCount() {
        currentCount++
        feedbackManager?.playBeep()
        
        historyManager.saveRecord(currentMode, 1)
        
        if (currentCount >= targetReps) {
            if (currentSet < targetSets) {
                startRest()
            } else {
                status = WorkoutStatus.FINISHED
                feedbackManager?.playHighBeep()
            }
        }
    }

    private fun startRest() {
        status = WorkoutStatus.RESTING
        remainingRestTime = restTimeSeconds
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (remainingRestTime > 0) {
                delay(1000)
                remainingRestTime--
                
                if (remainingRestTime in 1..3) {
                    feedbackManager?.playLowBeep()
                } else if (remainingRestTime == 0) {
                    feedbackManager?.playHighBeep()
                }
            }
            currentCount = 0
            currentSet++
            status = WorkoutStatus.ACTIVE
        }
    }
    
    fun resetWorkout() {
        timerJob?.cancel()
        currentCount = 0
        currentSet = 1
        status = WorkoutStatus.IDLE
        sensorErrorMessage = null
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
