package com.erfangholami.solidshare.presentation.main

import androidx.annotation.StringRes
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.domain.model.AppLanguage

@StringRes
internal fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_system
    AppLanguage.ENGLISH -> R.string.language_name_en
    AppLanguage.GERMAN -> R.string.language_name_de
    AppLanguage.SPANISH -> R.string.language_name_es
    AppLanguage.FRENCH -> R.string.language_name_fr
    AppLanguage.ITALIAN -> R.string.language_name_it
}
