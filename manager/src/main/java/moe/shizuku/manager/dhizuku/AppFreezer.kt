package moe.shizuku.manager.dhizuku

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ServiceManager
import com.rosan.dhizuku.api.Dhizuku

internal enum class FreezeAccess {
    UNAVAILABLE, REQUEST_PERMISSION, DHIZUKU, DEVICE_OWNER, PROFILE_OWNER
}

internal data class FreezableApp(
    val packageName: String,
    val label: String,
    val frozen: Boolean,
    val isSystemApp: Boolean
)

internal data class FreezeState(
    val access: FreezeAccess,
    val apps: List<FreezableApp> = emptyList()
)

internal class AppFreezer(private val context: Context) {
    private val localPolicy = context.getSystemService(DevicePolicyManager::class.java)!!
    private val localAdmin = ComponentName(context, FreezeDeviceAdminReceiver::class.java)

    fun setupCommand(asProfileOwner: Boolean): String {
        val command = if (asProfileOwner) "set-profile-owner" else "set-device-owner"
        return "adb shell dpm $command ${localAdmin.flattenToShortString()}"
    }

    fun load(): FreezeState {
        val access = access()
        val owner = ownerSession(access) ?: return FreezeState(access)
        val packageManager = context.packageManager
        val protectedPackages = protectedPackages(owner.admin)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        // Include hidden packages so freezing an app preserves its launcher classification.
        val launcherPackages = packageManager
            .queryIntentActivities(launcherIntent, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .mapTo(HashSet()) { it.activityInfo.packageName }
        val apps = packageManager.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .asSequence()
            .filter { isEligible(it, protectedPackages) }
            .map { app ->
                val hidden = owner.policy.isApplicationHidden(owner.admin, app.packageName)
                FreezableApp(
                    packageName = app.packageName,
                    label = app.loadLabel(packageManager).toString(),
                    frozen = hidden,
                    isSystemApp = app.flags and ApplicationInfo.FLAG_SYSTEM != 0
                )
            }
            .sortedWith(compareByDescending<FreezableApp> { it.frozen }
                .thenByDescending { it.packageName in launcherPackages }
                .thenBy { it.packageName })
            .toList()
        return FreezeState(access, apps)
    }

    fun setFrozen(packageName: String, frozen: Boolean): Boolean {
        val owner = ownerSession(access()) ?: return false
        val app = context.packageManager.getApplicationInfo(
            packageName,
            PackageManager.MATCH_UNINSTALLED_PACKAGES
        )
        if (!isEligible(app, protectedPackages(owner.admin))) return false
        val hidden = owner.policy.isApplicationHidden(owner.admin, packageName)
        if (hidden == frozen) return true
        return owner.policy.setApplicationHidden(owner.admin, packageName, frozen)
    }

    private fun access(): FreezeAccess = when {
        localPolicy.isAdminActive(localAdmin) && localPolicy.isDeviceOwnerApp(context.packageName) ->
            FreezeAccess.DEVICE_OWNER
        localPolicy.isAdminActive(localAdmin) && localPolicy.isProfileOwnerApp(context.packageName) ->
            FreezeAccess.PROFILE_OWNER
        !Dhizuku.init(context) -> FreezeAccess.UNAVAILABLE
        Dhizuku.isPermissionGranted() -> FreezeAccess.DHIZUKU
        else -> FreezeAccess.REQUEST_PERMISSION
    }

    private fun protectedPackages(owner: ComponentName): Set<String> = buildSet {
        add(context.packageName)
        add(owner.packageName)
        localPolicy.activeAdmins.orEmpty().forEach { add(it.packageName) }
    }

    private fun isEligible(app: ApplicationInfo, protectedPackages: Set<String>): Boolean =
        app.flags and ApplicationInfo.FLAG_INSTALLED != 0 &&
            app.packageName !in protectedPackages

    private fun ownerSession(access: FreezeAccess): OwnerSession? = when (access) {
        FreezeAccess.DEVICE_OWNER, FreezeAccess.PROFILE_OWNER -> OwnerSession(localPolicy, localAdmin)
        FreezeAccess.DHIZUKU -> {
            val owner = Dhizuku.getOwnerComponent()
            OwnerSession(remotePolicy(owner), owner)
        }
        else -> null
    }

    private fun remotePolicy(owner: ComponentName): DevicePolicyManager {
        // DevicePolicyManager passes the context package as the caller alongside the admin.
        val ownerContext = context.createPackageContext(owner.packageName, 0)
        val service = requireNotNull(ServiceManager.getService(Context.DEVICE_POLICY_SERVICE))
        val policyClass = Class.forName("android.app.admin.IDevicePolicyManager")
        val stub = Class.forName("android.app.admin.IDevicePolicyManager\$Stub")
        val policy = stub.getMethod("asInterface", IBinder::class.java)
            .invoke(null, Dhizuku.binderWrapper(service))
        return DevicePolicyManager::class.java.getConstructor(Context::class.java, policyClass)
            .newInstance(ownerContext, policy)
    }

    private data class OwnerSession(val policy: DevicePolicyManager, val admin: ComponentName)
}
