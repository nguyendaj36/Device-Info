package com.example.data.collector

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.model.CameraSpecInfo
import com.example.data.model.LocationTelemetry
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

class CameraAndLocationCollector(private val context: Context) {

    fun collectCameraSpecs(): List<CameraSpecInfo> {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
        return runCatching {
            cm.cameraIdList.map { id ->
                val chars = cm.getCameraCharacteristics(id)
                val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "Camera trước"
                    CameraCharacteristics.LENS_FACING_BACK -> "Camera sau"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "Camera ngoài"
                    else -> "Camera #$id"
                }

                val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val maxOutput = streamMap?.getOutputSizes(ImageFormat.JPEG)
                    ?.maxByOrNull { it.width * it.height }
                    ?: pixelArray

                val mpValue = if (maxOutput != null) {
                    (maxOutput.width.toDouble() * maxOutput.height.toDouble()) / 1_000_000.0
                } else 0.0

                val physicalSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val sensorMm = if (physicalSize != null) {
                    String.format(Locale.getDefault(), "%.2f × %.2f mm", physicalSize.width, physicalSize.height)
                } else "Không rõ"

                val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    ?.joinToString(", ") { String.format(Locale.getDefault(), "%.1f mm", it) }
                    ?: "Không rõ"

                val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                    ?.joinToString(", ") { String.format(Locale.getDefault(), "f/%.1f", it) }
                    ?: "Không rõ"

                val hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "Level 3 (RAW/YUV)"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "External"
                    else -> "Tiêu chuẩn"
                }

                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val hasOis = oisModes?.any { it == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON } == true

                CameraSpecInfo(
                    cameraId = id,
                    facingLabel = facing,
                    megapixels = if (mpValue > 0.0) String.format(Locale.getDefault(), "%.1f MP", mpValue) else "Không rõ",
                    maxResolution = if (maxOutput != null) "${maxOutput.width} × ${maxOutput.height}" else "Không rõ",
                    sensorSizeMm = sensorMm,
                    focalLengthsMm = focals,
                    apertures = apertures,
                    hardwareLevel = hwLevel,
                    hasFlash = hasFlash,
                    hasOis = hasOis
                )
            }
        }.getOrDefault(emptyList())
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun collectSnapshotLocation(): LocationTelemetry {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val gpsEnabled = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
        val netEnabled = lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true

        if (!hasLocationPermission() || lm == null) {
            return LocationTelemetry(
                hasPermission = false,
                isGpsEnabled = gpsEnabled,
                isNetworkEnabled = netEnabled,
                latitude = null,
                longitude = null,
                altitudeMeters = null,
                accuracyMeters = null,
                speedMps = null,
                providerName = null,
                lastUpdatedMs = null
            )
        }

        val lastLoc = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        return LocationTelemetry(
            hasPermission = true,
            isGpsEnabled = gpsEnabled,
            isNetworkEnabled = netEnabled,
            latitude = lastLoc?.latitude,
            longitude = lastLoc?.longitude,
            altitudeMeters = lastLoc?.takeIf { it.hasAltitude() }?.altitude,
            accuracyMeters = lastLoc?.takeIf { it.hasAccuracy() }?.accuracy,
            speedMps = lastLoc?.takeIf { it.hasSpeed() }?.speed,
            providerName = lastLoc?.provider,
            lastUpdatedMs = lastLoc?.time
        )
    }

    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(): Flow<LocationTelemetry> = callbackFlow {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null || !hasLocationPermission()) {
            trySend(collectSnapshotLocation())
            close()
            return@callbackFlow
        }

        trySend(collectSnapshotLocation())

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(
                    LocationTelemetry(
                        hasPermission = true,
                        isGpsEnabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER),
                        isNetworkEnabled = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                        accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                        speedMps = if (location.hasSpeed()) location.speed else null,
                        providerName = location.provider,
                        lastUpdatedMs = location.time
                    )
                )
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }

        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 1f, listener, Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 1f, listener, Looper.getMainLooper())
            }
        }

        awaitClose {
            runCatching { lm.removeUpdates(listener) }
        }
    }
}
