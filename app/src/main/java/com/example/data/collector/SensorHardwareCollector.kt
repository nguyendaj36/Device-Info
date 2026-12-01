package com.example.data.collector

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.model.SensorDetail
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class SensorHardwareCollector(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun getAllSensors(): List<SensorDetail> {
        val list = sensorManager.getSensorList(Sensor.TYPE_ALL)
        return list.mapIndexed { index, sensor ->
            SensorDetail(
                id = index,
                name = sensor.name,
                vendor = sensor.vendor,
                type = sensor.type,
                typeName = mapSensorTypeName(sensor.type),
                powerMa = sensor.power,
                isWakeUp = sensor.isWakeUpSensor,
                resolution = sensor.resolution,
                maxRange = sensor.maximumRange,
                minDelayUs = sensor.minDelay,
                version = sensor.version
            )
        }
    }

    fun observeSensor(sensorType: Int, sensorName: String? = null): Flow<FloatArray> = callbackFlow {
        val candidates = sensorManager.getSensorList(sensorType)
        val target = candidates.firstOrNull { sensorName == null || it.name == sensorName }
            ?: sensorManager.getDefaultSensor(sensorType)

        if (target == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(event.values.copyOf())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(listener, target, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    fun hasSensor(sensorType: Int): Boolean = sensorManager.getDefaultSensor(sensorType) != null

    @Suppress("DEPRECATION")
    private fun mapSensorTypeName(type: Int): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "Gia tốc kế (Accelerometer)"
        Sensor.TYPE_MAGNETIC_FIELD -> "Từ trường (Magnetometer)"
        Sensor.TYPE_GYROSCOPE -> "Con quay hồi chuyển (Gyroscope)"
        Sensor.TYPE_LIGHT -> "Cảm biến ánh sáng (Light)"
        Sensor.TYPE_PRESSURE -> "Áp suất (Barometer)"
        Sensor.TYPE_PROXIMITY -> "Cảm biến tiệm cận (Proximity)"
        Sensor.TYPE_GRAVITY -> "Trọng lực (Gravity)"
        Sensor.TYPE_LINEAR_ACCELERATION -> "Gia tốc tuyến tính"
        Sensor.TYPE_ROTATION_VECTOR -> "Vector xoay"
        Sensor.TYPE_RELATIVE_HUMIDITY -> "Độ ẩm tương đối"
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "Nhiệt độ môi trường"
        Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> "Từ trường chưa hiệu chỉnh"
        Sensor.TYPE_GAME_ROTATION_VECTOR -> "Vector xoay trò chơi"
        Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> "Con quay chưa hiệu chỉnh"
        Sensor.TYPE_SIGNIFICANT_MOTION -> "Chuyển động đáng kể"
        Sensor.TYPE_STEP_DETECTOR -> "Phát hiện bước chân"
        Sensor.TYPE_STEP_COUNTER -> "Đếm bước chân"
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> "Vector xoay địa từ"
        Sensor.TYPE_HEART_RATE -> "Nhịp tim"
        Sensor.TYPE_POSE_6DOF -> "Tư thế 6DOF"
        Sensor.TYPE_STATIONARY_DETECT -> "Phát hiện đứng yên"
        Sensor.TYPE_MOTION_DETECT -> "Phát hiện chuyển động"
        Sensor.TYPE_HEART_BEAT -> "Nhịp đập tim"
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> "Gia tốc kế chưa hiệu chỉnh"
        Sensor.TYPE_HINGE_ANGLE -> "Góc bản lề (Foldable)"
        Sensor.TYPE_ORIENTATION -> "Định hướng (Cũ)"
        Sensor.TYPE_TEMPERATURE -> "Nhiệt độ (Cũ)"
        else -> "Cảm biến loại #$type"
    }
}
