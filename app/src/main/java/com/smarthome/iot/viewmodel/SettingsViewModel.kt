package com.smarthome.iot.viewmodel

import androidx.lifecycle.ViewModel
import com.smarthome.iot.data.repository.ConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    val configRepository: ConfigRepository
) : ViewModel()
