package org.greengemcut.viewer

import org.greengemcut.geometry.Vec3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CameraTest {
    @Test
    fun `pitch stops at the crown and pavilion views`() {
        assertEquals(90.0, Camera.of(StandardView.CROWN).rotatedBy(0.0, 30.0).pitchDegrees)
        assertEquals(-90.0, Camera.of(StandardView.PAVILION).rotatedBy(0.0, -30.0).pitchDegrees)
    }

    @Test
    fun `yaw wraps around`() {
        assertEquals(-170.0, Camera(yawDegrees = 170.0).rotatedBy(20.0, 0.0).yawDegrees, 1e-9)
        assertEquals(180.0, Camera.normalizeDegrees(-180.0), 1e-9)
        assertEquals(0.0, Camera.normalizeDegrees(720.0), 1e-9)
    }

    @Test
    fun `zoom is limited`() {
        assertEquals(Camera.MAX_ZOOM, Camera().zoomedBy(1000.0).zoom)
        assertEquals(Camera.MIN_ZOOM, Camera().zoomedBy(0.0001).zoom)
    }

    @Test
    fun `standard view is recognised until the camera is turned`() {
        for (view in StandardView.entries) assertEquals(view, Camera.of(view, zoom = 2.0).standardView)
        assertNull(Camera.of(StandardView.SIDE).rotatedBy(5.0, 0.0).standardView)
    }

    @Test
    fun `view rotation matches the standard views`() {
        fun towardsViewer(
            view: StandardView,
            direction: Vec3,
        ) = ViewRotation(Camera.of(view)).apply(direction).z

        // Crown view looks down the stone axis, pavilion view up, side view across index 0 (along +y).
        assertEquals(1.0, towardsViewer(StandardView.CROWN, Vec3.UNIT_Z), 1e-12)
        assertEquals(1.0, towardsViewer(StandardView.PAVILION, -Vec3.UNIT_Z), 1e-12)
        assertEquals(1.0, towardsViewer(StandardView.SIDE, -Vec3.UNIT_Y), 1e-12)
        // Index 0 points to the right in the crown and side views.
        assertEquals(1.0, ViewRotation(Camera.of(StandardView.CROWN)).apply(Vec3.UNIT_X).x, 1e-12)
        assertEquals(1.0, ViewRotation(Camera.of(StandardView.SIDE)).apply(Vec3.UNIT_X).x, 1e-12)
        // In the side view the crown is up.
        assertEquals(1.0, ViewRotation(Camera.of(StandardView.SIDE)).apply(Vec3.UNIT_Z).y, 1e-12)
    }
}
