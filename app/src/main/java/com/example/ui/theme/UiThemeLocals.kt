package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import com.example.data.model.AppUiTheme

/**
 * Neutral CompositionLocal indicating which top-level UI design system is active.
 * Kept separate from both Miuix and Google Material 3 theme implementations so
 * neither theme depends on the other.
 */
val LocalAppUiTheme = compositionLocalOf { AppUiTheme.MIUIX_GLASS }
