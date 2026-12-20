package com.example

import android.app.Activity
import android.view.ActionMode
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.TextToolbarStatus
import com.example.ui.components.SafeTextToolbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenu
import org.robolectric.fakes.RoboMenuItem

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SafeTextToolbarRobolectricTest {

    private class FakeFloatingActionMode(
        private val callback: ActionMode.Callback2,
        private val onFinishAttempt: () -> Unit
    ) : ActionMode() {
        var invalidateCount = 0
        var invalidateRectCount = 0
        private val roboMenu = RoboMenu()

        override fun setTitle(title: CharSequence?) = Unit
        override fun setTitle(resId: Int) = Unit
        override fun setSubtitle(subtitle: CharSequence?) = Unit
        override fun setSubtitle(resId: Int) = Unit
        override fun setCustomView(view: View?) = Unit

        override fun invalidate() {
            invalidateCount++
            callback.onPrepareActionMode(this, roboMenu)
        }

        override fun invalidateContentRect() {
            invalidateRectCount++
        }

        override fun finish() {
            onFinishAttempt()
            callback.onDestroyActionMode(this)
        }

        override fun getMenu(): Menu = roboMenu
        override fun getTitle(): CharSequence = ""
        override fun getSubtitle(): CharSequence = ""
        override fun getCustomView(): View? = null
        override fun getMenuInflater(): MenuInflater = throw UnsupportedOperationException()
    }

    private fun attachTestView(): Pair<Activity, View> {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val container = FrameLayout(activity)
        val view = View(activity)
        container.addView(view)
        activity.setContentView(container)
        assertTrue(view.isAttachedToWindow)
        return activity to view
    }

    @Test
    fun copyActionCallingHideDoesNotInvokeActionModeFinishTwice() {
        val (_, view) = attachTestView()
        var finishCount = 0
        var capturedCallback: ActionMode.Callback2? = null
        var createdMode: FakeFloatingActionMode? = null

        lateinit var toolbar: SafeTextToolbar
        toolbar = SafeTextToolbar(view) { _, callback ->
            capturedCallback = callback
            FakeFloatingActionMode(callback) {
                finishCount++
            }.also { mode ->
                createdMode = mode
                callback.onCreateActionMode(mode, mode.menu)
            }
        }

        toolbar.showMenu(
            rect = Rect(0f, 0f, 100f, 50f),
            onCopyRequested = { toolbar.hide() },
            onPasteRequested = {},
            onCutRequested = {},
            onSelectAllRequested = {}
        )

        assertEquals(TextToolbarStatus.Shown, toolbar.status)
        val mode = createdMode!!
        val callback = capturedCallback!!
        val copyItem: MenuItem = mode.menu.findItem(0)

        val handled = callback.onActionItemClicked(mode, copyItem)
        assertTrue(handled)
        assertEquals(1, finishCount)
        assertEquals(TextToolbarStatus.Hidden, toolbar.status)

        // Subsequent hide() calls must be no-ops
        toolbar.hide()
        assertEquals(1, finishCount)
        toolbar.dispose()
    }

    @Test
    fun selectAllActionWithoutHideFinishesModeOnce() {
        val (_, view) = attachTestView()
        var finishCount = 0
        var selectAllInvoked = false
        var capturedCallback: ActionMode.Callback2? = null
        var createdMode: FakeFloatingActionMode? = null

        val toolbar = SafeTextToolbar(view) { _, callback ->
            capturedCallback = callback
            FakeFloatingActionMode(callback) {
                finishCount++
            }.also { mode ->
                createdMode = mode
                callback.onCreateActionMode(mode, mode.menu)
            }
        }

        toolbar.showMenu(
            rect = Rect(0f, 0f, 100f, 50f),
            onSelectAllRequested = { selectAllInvoked = true }
        )

        val mode = createdMode!!
        val selectAllItem = mode.menu.findItem(3)
        assertTrue(capturedCallback!!.onActionItemClicked(mode, selectAllItem))
        assertTrue(selectAllInvoked)
        assertEquals(1, finishCount)
        assertEquals(TextToolbarStatus.Hidden, toolbar.status)

        toolbar.hide()
        assertEquals(1, finishCount)
        toolbar.dispose()
    }

    @Test
    fun repeatedHideAndSystemDestroyNeverDoubleFinishesActionMode() {
        val (_, view) = attachTestView()
        var finishCount = 0
        var capturedCallback: ActionMode.Callback2? = null
        var createdMode: FakeFloatingActionMode? = null

        val toolbar = SafeTextToolbar(view) { _, callback ->
            capturedCallback = callback
            FakeFloatingActionMode(callback) {
                finishCount++
            }.also { mode ->
                createdMode = mode
                callback.onCreateActionMode(mode, mode.menu)
            }
        }

        toolbar.showMenu(
            rect = Rect(10f, 20f, 200f, 80f),
            onCopyRequested = {}
        )
        assertEquals(TextToolbarStatus.Shown, toolbar.status)

        toolbar.hide()
        toolbar.hide()
        capturedCallback!!.onDestroyActionMode(createdMode)
        toolbar.hide()

        assertEquals(1, finishCount)
        assertEquals(TextToolbarStatus.Hidden, toolbar.status)
        toolbar.dispose()
    }

    @Test
    fun detachingViewClearsActiveToolbarWithoutCallingFinishOnDetachedWindow() {
        val (_, view) = attachTestView()
        var finishCount = 0

        val toolbar = SafeTextToolbar(view) { _, callback ->
            FakeFloatingActionMode(callback) {
                finishCount++
            }.also { mode ->
                callback.onCreateActionMode(mode, mode.menu)
            }
        }

        toolbar.showMenu(
            rect = Rect(0f, 0f, 100f, 40f),
            onPasteRequested = {}
        )
        assertEquals(TextToolbarStatus.Shown, toolbar.status)

        // Detach the view (simulating Dialog / ModalBottomSheet / Activity teardown)
        (view.parent as ViewGroup).removeView(view)
        assertFalse(view.isAttachedToWindow)
        assertEquals(TextToolbarStatus.Hidden, toolbar.status)

        toolbar.dispose()
        assertEquals(0, finishCount)
    }

    @Test
    fun showMenuInvalidatesActiveModeAndSkipsDetachedOrEmptyMenus() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val detachedView = View(activity)
        var startCount = 0

        val detachedToolbar = SafeTextToolbar(detachedView) { _, _ ->
            startCount++
            null
        }
        detachedToolbar.showMenu(rect = Rect(0f, 0f, 10f, 10f), onCopyRequested = {})
        assertEquals(0, startCount)
        assertEquals(TextToolbarStatus.Hidden, detachedToolbar.status)
        detachedToolbar.dispose()

        val (_, attachedView) = attachTestView()
        var createCount = 0
        var activeMode: FakeFloatingActionMode? = null
        var capturedCallback: ActionMode.Callback2? = null
        val attachedToolbar = SafeTextToolbar(attachedView) { _, callback ->
            createCount++
            capturedCallback = callback
            FakeFloatingActionMode(callback) {}.also { mode ->
                activeMode = mode
                callback.onCreateActionMode(mode, mode.menu)
            }
        }

        // Empty actions should not start an ActionMode
        attachedToolbar.showMenu(rect = Rect(0f, 0f, 50f, 50f))
        assertEquals(0, createCount)

        // First real menu creates 1 ActionMode; second call updates & invalidates it
        attachedToolbar.showMenu(rect = Rect(0f, 0f, 50f, 50f), onCopyRequested = {})
        attachedToolbar.showMenu(rect = Rect(12f, 16f, 80f, 64f), onCopyRequested = {}, onPasteRequested = {})

        assertEquals(1, createCount)
        assertEquals(1, activeMode!!.invalidateCount)
        assertEquals(1, activeMode.invalidateRectCount)
        assertEquals(TextToolbarStatus.Shown, attachedToolbar.status)

        // Unknown menu item ID is ignored safely
        assertFalse(capturedCallback!!.onActionItemClicked(activeMode, RoboMenuItem(999)))
        attachedToolbar.dispose()
    }
}
