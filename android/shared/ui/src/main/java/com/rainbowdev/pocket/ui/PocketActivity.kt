package com.rainbowdev.pocket.ui

import android.content.Intent
import com.rainbowdev.pocket.controls.ControllerInput
import com.rainbowdev.pocket.design.components.LocalControllerKeys
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.controls.PadButton
import com.rainbowdev.pocket.controls.PadKey
import com.rainbowdev.pocket.core.PauseReason
import com.rainbowdev.pocket.design.LocalAppConfig
import com.rainbowdev.pocket.design.LocalMachineTerms
import com.rainbowdev.pocket.design.hints.HintHost
import com.rainbowdev.pocket.design.theme.PocketColors
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.library.LocalOnlineLibraries

/**
 * Each app's one Activity: its life (pause, background saves), physical
 * keyboards and game controllers, profile files opened from other apps, and
 * the [EmulatorScreen], drawn in the app's look. Each app declares its own
 * under the name its launcher icon was made with, as it does its
 * [PocketApplication], and gives it its [colors] and [font].
 */
abstract class PocketActivity : ComponentActivity() {
    /** The app's look: the colours and the one font its screens are drawn in. */
    protected abstract val colors: PocketColors
    protected abstract val font: FontFamily

    private val app get() = application as PocketApplication
    private val customProfilesViewModel: CustomProfilesViewModel by viewModels {
        val models = app.machines.models
        CustomProfilesViewModel.factory(applicationContext, app.settings.controls, models.keyboards, models.default.keyboard)
    }
    private val emulatorVm: EmulatorViewModel by viewModels()
    var incomingProfileUri by mutableStateOf<Uri?>(null)
        private set

    fun consumeIncomingProfileUri() { incomingProfileUri = null }

    // Set just before the app opens a system picker (disk folder, ROM folder,
    // profile import). That picker hides the app, which is not the user
    // leaving, so the next stop skips the session save.
    private var pickerOpening = false

    fun markPickerOpening() { pickerOpening = true }

    override fun onStart() {
        super.onStart()
        pickerOpening = false
    }

    override fun onResume() {
        super.onResume()
        emulatorVm.setPaused(PauseReason.BACKGROUND, false)
    }

    override fun onPause() {
        // Let go of every held key, button and joystick so nothing stays
        // pressed while the app is away.
        if (emulatorVm.nativeAlive) emulatorVm.keyInput.cancelAll()
        emulatorVm.setPaused(PauseReason.BACKGROUND, true)
        // Going to the background: save what games wrote to their disks.
        emulatorVm.saveDisksForBackground()
        super.onPause()
    }

    override fun onStop() {
        // Left the screen: keep the game as the last session, in case Android
        // closes the app before the user comes back. Not when our own picker
        // covered the screen.
        if (!pickerOpening) emulatorVm.saveStates.saveSessionForBackground()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && emulatorVm.nativeAlive) emulatorVm.keyInput.cancelAll()
        emulatorVm.capturedMouse.windowFocusChanged(hasFocus)
    }

    /** Android captured the mouse for the picture, or let it go (also when the app loses focus). */
    override fun onPointerCaptureChanged(hasCapture: Boolean) {
        super.onPointerCaptureChanged(hasCapture)
        emulatorVm.capturedMouse.captureChanged(hasCapture)
    }

    /** A finger on the screen frees a captured mouse; the touch still does what it does. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) {
            emulatorVm.capturedMouse.free()
        }
        return super.dispatchTouchEvent(event)
    }

    /**
     * A physical keyboard types into the game while no menu or dialog is
     * open; the app's own screens are used with touch or a mouse. Only
     * typing keyboards count. Game controllers are checked first: their
     * D-pad also sends arrow key codes, and some handhelds may report their
     * built-in controls as a keyboard too.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Any key or controller button closes a hint; it still does what it does.
        if (event.action == KeyEvent.ACTION_DOWN) emulatorVm.hints.dismiss(SystemClock.uptimeMillis())
        // F12 frees a captured mouse, on every machine.
        if (event.action == KeyEvent.ACTION_DOWN && emulatorVm.capturedMouse.key(event.keyCode)) return true
        if (dispatchControllerKey(event)) return true
        val keys = emulatorVm.keyInput
        when (event.action) {
            KeyEvent.ACTION_UP ->
                // Let go of anything this key pressed, even if a menu opened since.
                if (keys.physicalKeyUp(event.keyCode)) return true
            KeyEvent.ACTION_DOWN -> if (
                event.device?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC &&
                !event.isMetaPressed &&
                emulatorVm.acceptsGameKeys()
            ) {
                val typed = event.getUnicodeChar(
                    event.metaState and
                        (KeyEvent.META_CTRL_MASK or KeyEvent.META_ALT_MASK).inv()
                )
                if (keys.physicalKeyDown(
                        keyCode = event.keyCode,
                        typedChar = typed,
                        ctrl = event.isCtrlPressed,
                        isRepeat = event.repeatCount > 0
                    )
                ) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * A controller button or D-pad key. On the game screen it's taken even
     * while the controller is off (FULL, SPLIT, a pulled-down keyboard), so
     * an unused B never turns into Back and leaves the app. Elsewhere (menus,
     * dialogs, other screens) it goes to Android as usual, but for B: that's
     * the open screen's Back, never leaving the app ([backFromController]).
     */
    private fun dispatchControllerKey(event: KeyEvent): Boolean {
        if (!ControllerEvents.isControllerCached(event.device)) return false
        val pad = emulatorVm.controllerInput
        val key = ControllerEvents.padKey(event.keyCode)
        if (key == null) {
            // An extra button the editor's CONTROLLER view can't set; Home /
            // Guide always stays with Android.
            if (!KeyEvent.isGamepadButton(event.keyCode) || event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE) return false
            return when (event.action) {
                KeyEvent.ACTION_DOWN -> pad.picker != null &&
                    pad.unknownButton(event.deviceId, event.keyCode, down = true)
                KeyEvent.ACTION_UP -> pad.unknownButton(event.deviceId, event.keyCode, down = false)
                else -> false
            }
        }
        val taken = when (event.action) {
            KeyEvent.ACTION_DOWN -> pad.keyDown(
                deviceId = event.deviceId,
                keyCode = event.keyCode,
                key = key,
                gameScreen = emulatorVm.acceptsGameKeys(),
                isRepeat = event.repeatCount > 0
            )
            KeyEvent.ACTION_UP -> pad.keyUp(event.deviceId, event.keyCode)
            else -> false
        }
        if (taken || key != PadKey.Button(PadButton.B)) return taken
        // B outside the game, as Android's Back would be: on its release.
        if (event.action == KeyEvent.ACTION_UP) backFromController()
        return true
    }

    /**
     * A controller's key in a window of its own (a menu, a popup), whose keys
     * this activity never sees: START and SELECT go to the chord as from the
     * game screen's (taken, so Android never turns a lone START into a press
     * on what's framed); every other key is the window's (B is its Back).
     */
    private fun popupControllerKey(event: KeyEvent): Boolean {
        if (!ControllerEvents.isControllerCached(event.device)) return false
        val key = ControllerEvents.padKey(event.keyCode) ?: return false
        return ControllerInput.isChordKey(key) && dispatchControllerKey(event)
    }

    /**
     * A controller's B outside the game: the open screen's own Back (a
     * game's page, the library, ROM SETUP, the editors), and nothing when
     * no screen wants it, so a brushed B never leaves the app. The phone's
     * own Back still does. Popups and dialogs are windows of their own and
     * get B there, as Back.
     */
    private fun backFromController() {
        val leave = leaveOnBack
        leave?.isEnabled = false
        try {
            if (onBackPressedDispatcher.hasEnabledCallbacks()) onBackPressedDispatcher.onBackPressed()
        } finally {
            leave?.isEnabled = true
        }
    }

    /** Controller sticks, triggers and hat (a D-pad sent as axes). */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (ControllerEvents.isControllerMotion(event) &&
            emulatorVm.controllerInput.motion(
                event.deviceId,
                ControllerEvents.axes(event),
                gameScreen = emulatorVm.acceptsGameKeys()
            )
        ) return true
        return super.dispatchGenericMotionEvent(event)
    }

    private val controllerListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            ControllerEvents.forget(deviceId)
            val device = InputDevice.getDevice(deviceId)
            if (ControllerEvents.isControllerCached(device)) {
                emulatorVm.controllerInput.deviceAdded(deviceId, device?.name, device?.descriptor)
            }
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            ControllerEvents.forget(deviceId)
            // A pad that drops mid-press never sends its key-up: let go now.
            emulatorVm.controllerInput.deviceRemoved(deviceId)
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            ControllerEvents.forget(deviceId)
            if (!ControllerEvents.isControllerCached(InputDevice.getDevice(deviceId))) {
                emulatorVm.controllerInput.deviceRemoved(deviceId)
            }
        }
    }

    override fun onDestroy() {
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(controllerListener)
        super.onDestroy()
    }

    /** Before Android 12, Back with no screen open sends the app to the background (see onCreate); null from 12 on, where Android does that itself. */
    private var leaveOnBack: OnBackPressedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 12+ sends the app to the background on Back at the game
        // screen; older versions close it, which would lose the last session
        // being saved. Do the same as 12+ there. Registered first, so the
        // screen's own Back handlers (editors, ROM setup) still come first.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            leaveOnBack = object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    moveTaskToBack(true)
                }
            }.also { onBackPressedDispatcher.addCallback(this, it) }
        }
        incomingProfileUri = intent.data.takeIf { intent.action == Intent.ACTION_VIEW }
        // Controllers: the first one found drives the Apple joystick.
        getSystemService(InputManager::class.java).registerInputDeviceListener(controllerListener, null)
        ControllerEvents.connectedIds().forEach { id ->
            val device = InputDevice.getDevice(id)
            emulatorVm.controllerInput.deviceAdded(id, device?.name, device?.descriptor)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val config = app.config
        val onlineLibraries = app.onlineLibraries
        setContent {
            val terms by emulatorVm.machineTerms.collectAsState()
            CompositionLocalProvider(
                LocalAppConfig provides config,
                LocalMachineTerms provides terms,
                LocalOnlineLibraries provides onlineLibraries,
                // A menu or popup is a window of its own: START and SELECT reach the chord from there too.
                LocalControllerKeys provides ::popupControllerKey
            ) {
                PocketTheme(colors, font) {
                    // Hints are drawn over the whole screen, from one place.
                    HintHost(emulatorVm.hints) {
                        EmulatorScreen(customProfilesViewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingProfileUri = intent.data.takeIf { intent.action == Intent.ACTION_VIEW }
    }
}
