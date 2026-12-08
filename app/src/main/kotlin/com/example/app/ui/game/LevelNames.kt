package com.example.app.ui.game

import androidx.annotation.StringRes
import com.example.app.R

/** Nom affiché de chaque niveau (`strings.xml`, préfixe `level_`) ; niveau inconnu = démonstration. */
@StringRes
fun levelNameRes(levelId: String): Int =
    when (levelId) {
        "level1" -> R.string.level_name_1
        "level2" -> R.string.level_name_2
        "level3" -> R.string.level_name_3
        "level4" -> R.string.level_name_4
        "level5" -> R.string.level_name_5
        else -> R.string.level_name_demo
    }
