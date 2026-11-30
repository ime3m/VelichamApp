package com.example.data.qibla

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference
import kotlin.math.PI
import kotlin.math.abs

enum class CompassAccuracyLevel(
    val label: String,
    val summary: String
) {
    HIGH("High accuracy", "Compass sensor is well calibrated."),
    MEDIUM("Moderate accuracy", "Consider figure-8 calibration away from metal."),
    LOW("Low accuracy", "Calibration recommended for steady readings."),
    UNRELIABLE("Unreliable signal", "Strong magnetic interference detected. Please calibrate."),
    UNAVAILABLE("No compass sensor", "Magnetometer or rotation sensor unavailable on this device.")
}

data class CompassSensorState(
    val hasCompassSensor: Boolean = false,
    val usingRotationVector: Boolean = false,
    val magneticAzimuthDegrees: Float? = null,
    val trueAzimuthDegrees: Float? = null,
    val magneticDeclinationDegrees: Float = 0f,
    val accuracyLevel: CompassAccuracyLevel = CompassAccuracyLevel.UNAVAILABLE,
    val needsCalibration: Boolean = false
)

object QiblaMath {

    fun normalizeDegrees(degrees: Float): Float {
        val mod = degrees % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    /**
     * Signed shortest angular difference in (-180, 180] from [fromDegrees] to [toDegrees].
     */
    fun shortestAngleDelta(fromDegrees: Float, toDegrees: Float): Float {
        return ((toDegrees - fromDegrees + 540f) % 360f) - 180f
    }

    /**
     * Circular exponential moving average filter avoiding 359° <-> 0° wraparound glitches.
     */
    fun lowPassFilterAngle(
        currentDegrees: Float?,
        targetDegrees: Float,
        alpha: Float = 0.22f
    ): Float {
        val normalizedTarget = normalizeDegrees(targetDegrees)
        if (currentDegrees == null) return normalizedTarget
        val delta = shortestAngleDelta(currentDegrees, normalizedTarget)
        return normalizeDegrees(currentDegrees + alpha * delta)
    }

    fun magneticToTrueNorth(magneticAzimuthDegrees: Float, declinationDegrees: Float): Float {
        return normalizeDegrees(magneticAzimuthDegrees + declinationDegrees)
    }

    fun calculateMagneticDeclination(
        latitude: Double,
        longitude: Double,
        timeMillis: Long = System.currentTimeMillis()
    ): Float {
        return runCatching {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                0f,
                timeMillis
            ).declination
        }.getOrDefault(0f)
    }

    fun cardinalDirection(degrees: Double): String {
        val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = ((degrees % 360.0) + 360.0) % 360.0
        val index = (((normalized + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
        return directions[index]
    }
}

class QiblaCompassController(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val displayContextRef = WeakReference(context)
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val rotationVectorSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometerSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val hasFusedRotation = rotationVectorSensor != null
    private val hasFallbackSensors = accelerometerSensor != null && magnetometerSensor != null
    val hasCompassSensor: Boolean = hasFusedRotation || hasFallbackSensors

    private val _state = MutableStateFlow(
        CompassSensorState(
            hasCompassSensor = hasCompassSensor,
            usingRotationVector = hasFusedRotation,
            accuracyLevel = if (hasCompassSensor) CompassAccuracyLevel.MEDIUM else CompassAccuracyLevel.UNAVAILABLE,
            needsCalibration = false
        )
    )
    val state: StateFlow<CompassSensorState> = _state.asStateFlow()

    private var declinationDegrees: Float = 0f
    private var smoothedMagneticAzimuth: Float? = null
    private var isRegistered: Boolean = false

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false

    private val rotationMatrix = FloatArray(9)
    private val remappedRotationMatrix = FloatArray(9)
    private val inclinationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    fun updateLocation(latitude: Double, longitude: Double) {
        val nextDeclination = QiblaMath.calculateMagneticDeclination(latitude, longitude)
        declinationDegrees = nextDeclination
        _state.update { current ->
            val updatedTrue = current.magneticAzimuthDegrees?.let { mag ->
                QiblaMath.magneticToTrueNorth(mag, nextDeclination)
            }
            current.copy(
                magneticDeclinationDegrees = nextDeclination,
                trueAzimuthDegrees = updatedTrue
            )
        }
    }

    fun start() {
        val manager = sensorManager ?: return
        if (!hasCompassSensor || isRegistered) return

        if (hasFusedRotation && rotationVectorSensor != null) {
            manager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelerometerSensor?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            magnetometerSensor?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        sensorManager?.unregisterListener(this)
        isRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        var computed = false
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                computed = true
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.15f
                if (!hasGravity) {
                    System.arraycopy(event.values, 0, gravity, 0, 3)
                    hasGravity = true
                } else {
                    gravity[0] += alpha * (event.values[0] - gravity[0])
                    gravity[1] += alpha * (event.values[1] - gravity[1])
                    gravity[2] += alpha * (event.values[2] - gravity[2])
                }
                if (hasGeomagnetic) {
                    computed = SensorManager.getRotationMatrix(
                        rotationMatrix,
                        inclinationMatrix,
                        gravity,
                        geomagnetic
                    )
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                val alpha = 0.15f
                if (!hasGeomagnetic) {
                    System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                    hasGeomagnetic = true
                } else {
                    geomagnetic[0] += alpha * (event.values[0] - geomagnetic[0])
                    geomagnetic[1] += alpha * (event.values[1] - geomagnetic[1])
                    geomagnetic[2] += alpha * (event.values[2] - geomagnetic[2])
                }
                if (hasGravity) {
                    computed = SensorManager.getRotationMatrix(
                        rotationMatrix,
                        inclinationMatrix,
                        gravity,
                        geomagnetic
                    )
                }
            }
        }

        if (!computed) return

        remapForDisplayRotation(rotationMatrix, remappedRotationMatrix)
        SensorManager.getOrientation(remappedRotationMatrix, orientationAngles)
        val rawAzimuthDeg = (orientationAngles[0] * 180.0 / PI).toFloat()
        val smoothedMag = QiblaMath.lowPassFilterAngle(smoothedMagneticAzimuth, rawAzimuthDeg)
        smoothedMagneticAzimuth = smoothedMag
        val trueNorth = QiblaMath.magneticToTrueNorth(smoothedMag, declinationDegrees)

        _state.update { current ->
            current.copy(
                hasCompassSensor = true,
                magneticAzimuthDegrees = smoothedMag,
                trueAzimuthDegrees = trueNorth,
                magneticDeclinationDegrees = declinationDegrees
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type != Sensor.TYPE_MAGNETIC_FIELD &&
            sensor.type != Sensor.TYPE_ROTATION_VECTOR
        ) {
            return
        }
        val mapped = when (accuracy) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracyLevel.HIGH
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracyLevel.MEDIUM
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracyLevel.LOW
            SensorManager.SENSOR_STATUS_UNRELIABLE -> CompassAccuracyLevel.UNRELIABLE
            else -> CompassAccuracyLevel.MEDIUM
        }
        val needsCal = mapped == CompassAccuracyLevel.LOW || mapped == CompassAccuracyLevel.UNRELIABLE
        _state.update { current ->
            current.copy(
                accuracyLevel = mapped,
                needsCalibration = needsCal
            )
        }
    }

    private fun remapForDisplayRotation(inR: FloatArray, outR: FloatArray) {
        val displayRotation = getDisplayRotationSafely()
        val (axisX, axisY) = when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        val remapped = SensorManager.remapCoordinateSystem(inR, axisX, axisY, outR)
        if (!remapped) {
            System.arraycopy(inR, 0, outR, 0, inR.size)
        }
    }

    @Suppress("DEPRECATION")
    private fun getDisplayRotationSafely(): Int {
        return runCatching {
            val ctx = displayContextRef.get() ?: appContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ctx.display.rotation
            } else {
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
        }.getOrDefault(Surface.ROTATION_0)
    }

    companion object {
        fun formatDeclination(declinationDeg: Float): String {
            val dir = if (declinationDeg >= 0f) "E" else "W"
            return String.format(java.util.Locale.ENGLISH, "%.1f° %s", abs(declinationDeg), dir)
        }
    }
}
