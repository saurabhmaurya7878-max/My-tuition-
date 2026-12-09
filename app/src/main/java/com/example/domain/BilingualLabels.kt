package com.example.domain

import com.example.model.AppLanguage

fun lbl(en: String, hi: String, lang: AppLanguage): String = when (lang) {
    AppLanguage.ENGLISH -> en
    AppLanguage.HINDI -> hi
    AppLanguage.BILINGUAL -> "$en • $hi"
}

fun lblShort(en: String, hi: String, lang: AppLanguage): String = when (lang) {
    AppLanguage.ENGLISH -> en
    AppLanguage.HINDI -> hi
    AppLanguage.BILINGUAL -> "$en ($hi)"
}
