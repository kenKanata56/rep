package jp.tanalab.rep

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.*

data class WorkoutRecord(
    val date: String, // yyyy-MM-dd
    val type: String, // SQUAT or PUSH_UP
    val reps: Int
)

class HistoryManager(context: Context) {
    private val prefs = context.getSharedPreferences("workout_history", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun saveRecord(type: ExerciseMode, reps: Int) {
        val date = dateFormat.format(Date())
        val history = getHistory().toMutableList()
        
        // Find if record for this day and type already exists, if so, add to it
        val existingIndex = history.indexOfFirst { it.date == date && it.type == type.name }
        if (existingIndex != -1) {
            val existing = history[existingIndex]
            history[existingIndex] = existing.copy(reps = existing.reps + reps)
        } else {
            history.add(WorkoutRecord(date, type.name, reps))
        }
        
        prefs.edit().putString("history_json", gson.toJson(history)).apply()
    }

    fun getHistory(): List<WorkoutRecord> {
        val json = prefs.getString("history_json", null) ?: return emptyList()
        val type = object : TypeToken<List<WorkoutRecord>>() {}.type
        return gson.fromJson(json, type)
    }
}
