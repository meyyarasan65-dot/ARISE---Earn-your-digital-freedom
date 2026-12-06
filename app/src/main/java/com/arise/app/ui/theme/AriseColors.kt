package com.arise.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Single source of truth for ARISE semantic brand and motion colours.
 * Animation files and screens should reference these tokens instead of hard-coding hex literals.
 */
object AriseColors {
    // Primary effort / workout / progress colour
    val AriseLime = Color(0xFFA3E635)
    val AriseOnLime = Color(0xFF0E1802)

    // Progression / XP / levels / achievements colour
    val AriseViolet = Color(0xFFA855F7)
    val AriseOnViolet = Color(0xFF140529)

    // Alerts / warnings / exhausted credits colour
    val AriseRed = Color(0xFFFF5252)

    // Focus mode / productivity colour
    val AriseBlue = Color(0xFF39B8FF)
    val AriseOnBlue = Color(0xFF021A29)

    // Secondary info / inactive tracks & states
    val AriseGrey = Color(0xFF808080)

    // Deep dark canvas backing for RPG-inspired launch and celebration sequences
    val AriseVoidBlack = Color(0xFF0A0B0D)
    val AriseCardDark = Color(0xFF121419)
    val AriseCardElevatedDark = Color(0xFF1B1F27)
    val AriseTextPrimaryDark = Color(0xFFF3F5F8)
    val AriseOutlineDark = Color(0xFF282D38)

    // Compatible light theme counterparts keeping the same hue roles
    val AriseLimeLight = Color(0xFF4D8800)
    val AriseVioletLight = Color(0xFF7C3AED)
    val AriseRedLight = Color(0xFFD92D2D)
    val AriseBlueLight = Color(0xFF0284C7)
    val AriseGreyLight = Color(0xFF6B7280)
    val AriseBackgroundLight = Color(0xFFF5F7FA)
    val AriseCardLight = Color(0xFFFFFFFF)
    val AriseCardElevatedLight = Color(0xFFE9EDF2)
    val AriseTextPrimaryLight = Color(0xFF11141B)
    val AriseOutlineLight = Color(0xFFD7DCE4)
}
