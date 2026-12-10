package com.israadev.nuxlauncher.core.device

import android.app.Activity
import android.content.Context
import android.hardware.input.InputManager
import android.util.Log
import android.view.InputDevice

private const val TAG = "PhysicalMouseChecker"

object PhysicalMouseChecker {
    /** Tracks whether a physical mouse is currently connected. */
    var physicalMouseConnected: Boolean = false
        private set

    private var isInitialized = false

    fun initChecker(activity: Activity) {
        if (isInitialized) {
            physicalMouseConnected = isPhysicalMouseConnected()
            return
        }
        isInitialized = true

        physicalMouseConnected = isPhysicalMouseConnected()
        Log.i(TAG, "Initialization complete, physical mouse connection status: $physicalMouseConnected")

        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                if (deviceId.isMouseId()) {
                    Log.i(TAG, "Physical mouse connected, deviceId: $deviceId")
                    physicalMouseConnected = true
                }
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                if (deviceId.isMouseId()) {
                    Log.i(TAG, "Physical mouse disconnected, deviceId: $deviceId")
                    physicalMouseConnected = false
                }
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                physicalMouseConnected = isPhysicalMouseConnected()
            }
        }

        val inputManager = activity.getSystemService(Context.INPUT_SERVICE) as InputManager
        inputManager.registerInputDeviceListener(listener, null)
    }

    private fun isPhysicalMouseConnected(): Boolean {
        return InputDevice.getDeviceIds().any { it.isMouseId() }
    }

    private fun Int.isMouseId(): Boolean {
        val device = InputDevice.getDevice(this) ?: return false
        return device.sources and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE
    }
}
