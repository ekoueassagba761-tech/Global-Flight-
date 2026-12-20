package com.example.ui.components

import android.graphics.Rect as AndroidRect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import kotlin.math.roundToInt

/**
 * Provides a lifecycle-safe [TextToolbar] that prevents duplicate [ActionMode.finish]
 * invocations on Android's `DecorView` `FloatingActionMode` when Compose text actions
 * (`Copy`/`Paste`/`Cut`/`SelectAll`) or window/dialog transitions hide the toolbar
 * synchronously during `onActionItemClicked` or view detachment.
 */
@Composable
fun ProvideSafeTextToolbar(content: @Composable () -> Unit) {
    val view = LocalView.current
    val textToolbar = remember(view) { SafeTextToolbar(view) }
    DisposableEffect(textToolbar) {
        onDispose {
            textToolbar.dispose()
        }
    }
    CompositionLocalProvider(LocalTextToolbar provides textToolbar, content = content)
}

internal class SafeTextToolbar(
    private val view: View,
    private val actionModeStarter: (View, ActionMode.Callback2) -> ActionMode? = { targetView, callback ->
        targetView.startActionMode(callback, ActionMode.TYPE_FLOATING)
    }
) : TextToolbar {

    private var actionMode: ActionMode? = null
    private var activeSession: SafeActionModeCallback? = null

    override var status: TextToolbarStatus = TextToolbarStatus.Hidden
        private set

    private val attachStateListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit

        override fun onViewDetachedFromWindow(v: View) {
            markDetachedOrTerminated()
        }
    }

    init {
        view.addOnAttachStateChangeListener(attachStateListener)
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        val hasAnyAction = onCopyRequested != null ||
            onPasteRequested != null ||
            onCutRequested != null ||
            onSelectAllRequested != null

        if (!hasAnyAction || !view.isAttachedToWindow) {
            hide()
            return
        }

        val currentMode = actionMode
        val currentSession = activeSession
        if (currentMode != null && currentSession != null && !currentSession.isTerminated) {
            currentSession.update(
                rect = rect,
                onCopyRequested = onCopyRequested,
                onPasteRequested = onPasteRequested,
                onCutRequested = onCutRequested,
                onSelectAllRequested = onSelectAllRequested
            )
            status = TextToolbarStatus.Shown
            runCatching {
                currentMode.invalidateContentRect()
                currentMode.invalidate()
            }
            return
        }

        // Ensure no stale references remain before starting a fresh floating ActionMode.
        markDetachedOrTerminated()

        val session = SafeActionModeCallback(
            initialRect = rect,
            onCopyRequested = onCopyRequested,
            onPasteRequested = onPasteRequested,
            onCutRequested = onCutRequested,
            onSelectAllRequested = onSelectAllRequested
        )
        activeSession = session
        status = TextToolbarStatus.Shown

        val startedMode = runCatching { actionModeStarter(view, session) }.getOrNull()
        if (startedMode == null || session.isTerminated) {
            session.isTerminated = true
            if (activeSession === session) {
                activeSession = null
                actionMode = null
                status = TextToolbarStatus.Hidden
            }
        } else {
            actionMode = startedMode
        }
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        val modeToFinish = actionMode
        val sessionToFinish = activeSession
        actionMode = null
        activeSession = null

        if (modeToFinish != null &&
            sessionToFinish != null &&
            !sessionToFinish.isTerminated &&
            view.isAttachedToWindow
        ) {
            sessionToFinish.isTerminated = true
            runCatching { modeToFinish.finish() }
        } else {
            sessionToFinish?.isTerminated = true
        }
    }

    fun dispose() {
        hide()
        view.removeOnAttachStateChangeListener(attachStateListener)
    }

    private fun markDetachedOrTerminated() {
        activeSession?.isTerminated = true
        activeSession = null
        actionMode = null
        status = TextToolbarStatus.Hidden
    }

    internal inner class SafeActionModeCallback(
        initialRect: Rect,
        private var onCopyRequested: (() -> Unit)?,
        private var onPasteRequested: (() -> Unit)?,
        private var onCutRequested: (() -> Unit)?,
        private var onSelectAllRequested: (() -> Unit)?
    ) : ActionMode.Callback2() {

        var rect: Rect = initialRect
            private set

        var isTerminated: Boolean = false

        fun update(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?
        ) {
            this.rect = rect
            this.onCopyRequested = onCopyRequested
            this.onPasteRequested = onPasteRequested
            this.onCutRequested = onCutRequested
            this.onSelectAllRequested = onSelectAllRequested
        }

        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            if (mode == null || menu == null || isTerminated) return false
            populateMenu(menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            if (mode == null || menu == null || isTerminated) return false
            menu.clear()
            populateMenu(menu)
            return true
        }

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            val action: (() -> Unit)? = when (item?.itemId) {
                MENU_ITEM_COPY -> onCopyRequested
                MENU_ITEM_PASTE -> onPasteRequested
                MENU_ITEM_CUT -> onCutRequested
                MENU_ITEM_SELECT_ALL -> onSelectAllRequested
                else -> return false
            }

            action?.invoke()

            // Invoking copy/paste/cut often synchronously hides the toolbar via TextToolbar.hide().
            // Only call mode.finish() if this session has not already been terminated.
            if (!isTerminated && activeSession === this && actionMode === mode) {
                isTerminated = true
                actionMode = null
                activeSession = null
                status = TextToolbarStatus.Hidden
                if (view.isAttachedToWindow) {
                    runCatching { mode?.finish() }
                }
            }
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            isTerminated = true
            if (activeSession === this) {
                activeSession = null
                actionMode = null
                status = TextToolbarStatus.Hidden
            }
        }

        override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: AndroidRect?) {
            outRect?.set(
                rect.left.roundToInt(),
                rect.top.roundToInt(),
                rect.right.roundToInt(),
                rect.bottom.roundToInt()
            )
        }

        private fun populateMenu(menu: Menu) {
            if (onCopyRequested != null) {
                addMenuItem(menu, MENU_ITEM_COPY, ORDER_COPY, android.R.string.copy)
            }
            if (onPasteRequested != null) {
                addMenuItem(menu, MENU_ITEM_PASTE, ORDER_PASTE, android.R.string.paste)
            }
            if (onCutRequested != null) {
                addMenuItem(menu, MENU_ITEM_CUT, ORDER_CUT, android.R.string.cut)
            }
            if (onSelectAllRequested != null) {
                addMenuItem(menu, MENU_ITEM_SELECT_ALL, ORDER_SELECT_ALL, android.R.string.selectAll)
            }
        }

        private fun addMenuItem(menu: Menu, id: Int, order: Int, titleRes: Int) {
            menu.add(Menu.NONE, id, order, titleRes)
                ?.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        }
    }

    private companion object {
        const val MENU_ITEM_COPY = 0
        const val MENU_ITEM_PASTE = 1
        const val MENU_ITEM_CUT = 2
        const val MENU_ITEM_SELECT_ALL = 3

        const val ORDER_COPY = 0
        const val ORDER_PASTE = 1
        const val ORDER_CUT = 2
        const val ORDER_SELECT_ALL = 3
    }
}
