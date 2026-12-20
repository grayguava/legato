package com.grayguava.legato.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.grayguava.legato.uicore.R

/**
 * Legato's one font: bundled Inter, the same default treatment as Mochy's
 * stock look. There is no font setting and no second family; role-specific
 * styling lives in the text styles that use this family, not in a Display cut.
 */
public val Inter: FontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
