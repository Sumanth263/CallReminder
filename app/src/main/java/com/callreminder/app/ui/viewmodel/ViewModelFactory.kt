package com.callreminder.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.callreminder.app.data.repository.LogRepository
import com.callreminder.app.data.repository.ScheduleRepository
import com.callreminder.app.data.repository.SettingsRepository

class ViewModelFactory(private val context: Context) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            val scheduleRepo = ScheduleRepository(context.applicationContext)
            val logRepo = LogRepository(context.applicationContext)
            val settingsRepo = SettingsRepository(context.applicationContext)
            return MainViewModel(context.applicationContext, scheduleRepo, logRepo, settingsRepo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class ${modelClass.name}")
    }
}
