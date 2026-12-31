package com.mapwrapped.ui

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure 3D orthographic spherical projection and great-circle interpolation
 * helpers shared by the live animated Flight Globe slide and PNG exporter.
 */
object GlobeMath {

    private const val DEG_TO_RAD = Math.PI / 180.0
    private const val RAD_TO_DEG = 180.0 / Math.PI

    data class ProjectedPoint(
        val x: Float,
        val y: Float,
        val z: Float, // > 0 means front hemisphere (visible)
        val visible: Boolean
    )

    data class Vec3(val x: Double, val y: Double, val z: Double)

    fun latLngToVec3(latDeg: Double, lngDeg: Double): Vec3 {
        val lat = latDeg * DEG_TO_RAD
        val lng = lngDeg * DEG_TO_RAD
        val cosLat = cos(lat)
        return Vec3(
            x = cosLat * sin(lng),
            y = sin(lat),
            z = cosLat * cos(lng)
        )
    }

    fun vec3ToLatLng(v: Vec3): Pair<Double, Double> {
        val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(1e-9)
        val lat = Math.asin((v.y / len).coerceIn(-1.0, 1.0)) * RAD_TO_DEG
        val lng = atan2(v.x, v.z) * RAD_TO_DEG
        return lat to lng
    }

    /**
     * Spherical linear interpolation (SLERP) along the great circle between two points.
     * Optionally lifts the point radially by [altitudeScale] to create an elevated flight arc.
     */
    fun slerp(a: Vec3, b: Vec3, t: Double, altitudeScale: Double = 1.0): Vec3 {
        val dot = (a.x * b.x + a.y * b.y + a.z * b.z).coerceIn(-1.0, 1.0)
        val omega = acos(dot)
        if (omega < 1e-5) {
            return Vec3(a.x * altitudeScale, a.y * altitudeScale, a.z * altitudeScale)
        }
        val sinOmega = sin(omega)
        val wA = sin((1.0 - t) * omega) / sinOmega
        val wB = sin(t * omega) / sinOmega
        return Vec3(
            x = (wA * a.x + wB * b.x) * altitudeScale,
            y = (wA * a.y + wB * b.y) * altitudeScale,
            z = (wA * a.z + wB * b.z) * altitudeScale
        )
    }

    /** Smooth shortest-angle interpolation for longitudes crossing ±180°. */
    fun lerpLng(fromDeg: Double, toDeg: Double, t: Double): Double {
        var delta = (toDeg - fromDeg) % 360.0
        if (delta > 180.0) delta -= 360.0
        if (delta < -180.0) delta += 360.0
        return fromDeg + delta * t
    }

    fun smoothStep(t: Double): Double {
        val c = t.coerceIn(0.0, 1.0)
        return c * c * (3.0 - 2.0 * c)
    }

    /**
     * Orthographic projection of a unit-sphere (or elevated) 3D vector
     * onto a globe centered at ([cx], [cy]) with radius [radius], rotated
     * so ([camLatDeg], [camLngDeg]) faces the viewer.
     */
    fun project(
        v: Vec3,
        camLatDeg: Double,
        camLngDeg: Double,
        cx: Float,
        cy: Float,
        radius: Float
    ): ProjectedPoint {
        val camLng = camLngDeg * DEG_TO_RAD
        val camLat = camLatDeg * DEG_TO_RAD

        // Rotate around Y axis by -camLng
        val cosLng = cos(-camLng)
        val sinLng = sin(-camLng)
        val x1 = v.x * cosLng + v.z * sinLng
        val y1 = v.y
        val z1 = -v.x * sinLng + v.z * cosLng

        // Rotate around X axis by camLat
        val cosLat = cos(camLat)
        val sinLat = sin(camLat)
        val x2 = x1
        val y2 = y1 * cosLat - z1 * sinLat
        val z2 = y1 * sinLat + z1 * cosLat

        return ProjectedPoint(
            x = cx + (x2 * radius).toFloat(),
            y = cy - (y2 * radius).toFloat(),
            z = z2.toFloat(),
            visible = z2 >= 0.0
        )
    }

    fun projectLatLng(
        latDeg: Double,
        lngDeg: Double,
        camLatDeg: Double,
        camLngDeg: Double,
        cx: Float,
        cy: Float,
        radius: Float
    ): ProjectedPoint = project(
        latLngToVec3(latDeg, lngDeg),
        camLatDeg,
        camLngDeg,
        cx,
        cy,
        radius
    )
}
