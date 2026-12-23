/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.lock

import android.app.Activity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.furkansariboga.ayik.security.SecurityManager

/**
 * Shows [content] only while the app is unlocked. It locks again when the app goes to the
 * background (2.3), but not on rotation. Text the user already typed is kept while locked.
 */
@Composable
fun AppLockGate(securityManager: SecurityManager, content: @Composable () -> Unit) {
    val activity = LocalContext.current as? Activity
    val stateHolder = rememberSaveableStateHolder()
    var isUnlocked by remember {
        mutableStateOf(!securityManager.isLockEnabled || securityManager.isSessionUnlocked)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // A lock that was turned on while the app was leaving the screen applies from now on.
            if (event == Lifecycle.Event.ON_START && securityManager.isLockEnabled && !securityManager.isSessionUnlocked) {
                isUnlocked = false
            }
            if (event == Lifecycle.Event.ON_STOP && activity?.isChangingConfigurations != true) {
                securityManager.isSessionUnlocked = false
                if (securityManager.isLockEnabled) isUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (isUnlocked) {
        stateHolder.SaveableStateProvider("content") { content() }
    } else {
        LockScreen(securityManager = securityManager, onUnlocked = {
            securityManager.isSessionUnlocked = true
            isUnlocked = true
        })
    }
}
