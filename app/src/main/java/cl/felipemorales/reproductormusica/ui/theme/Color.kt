package cl.felipemorales.reproductormusica.ui.theme

import androidx.compose.ui.graphics.Color

// Colores base adaptados al tema elegido; los fondos y superficies mantienen contraste.
val PlayerBackground = Color(0xFF030611)
val PlayerBackgroundBlue = Color(0xFF091A3B)
val PlayerBackgroundViolet get() = VibraThemeState.selectedTheme.deep
val PlayerSurface = Color(0xFF101A32)
val PlayerSurfaceElevated = Color(0xFF1B2850)
val PlayerPrimary get() = VibraThemeState.selectedTheme.primary
val PlayerSecondary get() = VibraThemeState.selectedTheme.accent
val PlayerAccentViolet get() = VibraThemeState.selectedTheme.accent
val PlayerTextPrimary = Color(0xFFF7F8FF)
val PlayerTextSecondary = Color(0xFFAAB6D2)
val PlayerOutline = Color(0xFF34446E)
