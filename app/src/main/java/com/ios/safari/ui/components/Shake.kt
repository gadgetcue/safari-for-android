package com.ios.safari.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Calls [onShake] when the phone is shaken. Listens only while the app is in front. */
@Composable
fun OnShake(onShake: () -> Unit) {
    val context = LocalContext.current
    val shaken by rememberUpdatedState(onShake)
    LifecycleResumeEffect(Unit) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val listener = object : SensorEventListener {
            private var first = 0L
            private var last = 0L
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                val force = kotlin.math.sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                if (force < 2.2f) return
                val now = SystemClock.elapsedRealtime()
                if (now - last < 1500) return
                // Two jolts close together, so that setting the phone down is not a shake
                if (now - first in 100..600) {
                    last = now
                    shaken()
                } else if (now - first > 600) first = now
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
        }
        onPauseOrDispose { sensors?.unregisterListener(listener) }
    }
}
