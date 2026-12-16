package com.code7.kidsstories

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** Entry point for the iOS app: the scene delegate makes this the window's root controller. */
fun MainViewController(): UIViewController = ComposeUIViewController { App() }
