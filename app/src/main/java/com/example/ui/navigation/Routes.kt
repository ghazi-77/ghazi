package com.example.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val RECORD = "record"
    const val LECTURES = "lectures"
    const val SETTINGS = "settings"
    const val STORAGE = "storage"
    const val PROVIDERS = "providers"
    const val CLOUD_ARCHIVE = "cloud_archive"

    const val LECTURE_DETAIL = "lecture/{lectureId}"
    const val AUDIO_PLAYER = "player/{lectureId}"
    const val TRANSCRIPTION = "transcription/{lectureId}"
    const val SPEAKERS = "speakers/{lectureId}"
    const val REVIEW = "review/{lectureId}"
    const val ORGANIZATION = "organization/{lectureId}"
    const val EXPORT = "export/{lectureId}"

    fun detail(lectureId: String) = "lecture/$lectureId"
    fun player(lectureId: String) = "player/$lectureId"
    fun transcription(lectureId: String) = "transcription/$lectureId"
    fun speakers(lectureId: String) = "speakers/$lectureId"
    fun review(lectureId: String) = "review/$lectureId"
    fun organization(lectureId: String) = "organization/$lectureId"
    fun export(lectureId: String) = "export/$lectureId"
}
