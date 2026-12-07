package com.example.callfilter.data.system

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

data class PermissionsSnapshot(
    val hasContactsPermission: Boolean,
    val hasCallScreeningRole: Boolean,
    val isCallScreeningRoleAvailable: Boolean,
) {
    val allGranted: Boolean
        get() = hasContactsPermission && hasCallScreeningRole
}

interface PermissionStatusProvider {
    fun getSnapshot(): PermissionsSnapshot
    fun createRequestCallScreeningRoleIntent(): Intent?
}

class SystemPermissionChecker(
    private val context: Context,
) : PermissionStatusProvider {

    override fun getSnapshot(): PermissionsSnapshot {
        val hasContacts = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED

        val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager

        val roleAvailable = roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
        val holdsRole = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        val isDefaultDialer = telecomManager?.defaultDialerPackage == context.packageName

        return PermissionsSnapshot(
            hasContactsPermission = hasContacts,
            hasCallScreeningRole = holdsRole || isDefaultDialer,
            isCallScreeningRoleAvailable = roleAvailable,
        )
    }

    override fun createRequestCallScreeningRoleIntent(): Intent? {
        val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager ?: return null
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
        if (roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) return null
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }
}
