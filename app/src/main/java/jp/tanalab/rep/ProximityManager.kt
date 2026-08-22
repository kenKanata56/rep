package jp.tanalab.rep

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

class ProximityManager(
    context: Context, 
    private val onPushUp: () -> Unit,
    private val onSensorMissing: () -> Unit = {}
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    
    private var isNear = false

    fun start() {
        if (proximitySensor == null) {
            onSensorMissing()
            return
        }
        sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_PROXIMITY) {
            val distance = event.values[0]
            val maxRange = event.sensor.maximumRange
            
            // Note: Some sensors only return 0 or maxRange
            if (distance < maxRange && distance < 5.0) { 
                if (!isNear) {
                    isNear = true
                }
            } else {
                if (isNear) {
                    isNear = false
                    onPushUp()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
