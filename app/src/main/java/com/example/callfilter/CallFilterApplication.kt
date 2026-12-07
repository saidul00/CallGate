package com.example.callfilter

import android.app.Application
import com.example.callfilter.data.contacts.AndroidContactsLookup
import com.example.callfilter.data.preferences.CallFilterPreferencesRepository
import com.example.callfilter.data.system.PermissionStatusProvider
import com.example.callfilter.data.system.SystemPermissionChecker
import com.example.callfilter.domain.usecase.EvaluateIncomingCallUseCase

class AppContainer(application: Application) {
    val preferencesRepository = CallFilterPreferencesRepository(application)
    val contactsLookup = AndroidContactsLookup(application)
    val permissionStatusProvider: PermissionStatusProvider = SystemPermissionChecker(application)
    val evaluateIncomingCallUseCase = EvaluateIncomingCallUseCase(
        configReader = preferencesRepository,
        contactsLookup = contactsLookup,
    )
}

class CallFilterApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
