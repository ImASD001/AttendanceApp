package com.attendance.worklog.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.attendance.worklog.data.LocationPin
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.round

data class BiometricDeviceInfo(
    val available: Boolean,
    val label: String,
    val statusDetail: String,
)

data class BiometricResult(
    val verified: Boolean,
    val method: String? = null,
    val cancelled: Boolean = false,
    val error: String? = null,
)

object NativeDeviceHelper {

    private const val BIOMETRIC_AUTH_FLAGS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun getBiometricInfo(context: Context): BiometricDeviceInfo {
        val manager = BiometricManager.from(context)
        val hasFace = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE)
        val hasFingerprint = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val label = when {
            hasFingerprint && hasFace -> "Biometrics"
            hasFace -> "Face Unlock"
            hasFingerprint -> "Fingerprint"
            else -> "Device Lock"
        }
        return when (manager.canAuthenticate(BIOMETRIC_AUTH_FLAGS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricDeviceInfo(
                available = true,
                label = label,
                statusDetail = "$label (Native)",
            )
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricDeviceInfo(
                available = false,
                label = label,
                statusDetail = "Not enrolled in device settings",
            )
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricDeviceInfo(
                available = false,
                label = label,
                statusDetail = "Biometric hardware unavailable",
            )
            else -> BiometricDeviceInfo(
                available = false,
                label = label,
                statusDetail = "Unavailable on this device",
            )
        }
    }

    fun authenticateBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String,
        onResult: (BiometricResult) -> Unit,
    ) {
        val info = getBiometricInfo(activity)
        if (!info.available) {
            onResult(BiometricResult(verified = false, error = info.statusDetail))
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(BiometricResult(verified = true, method = info.label))
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val isCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onResult(
                        BiometricResult(
                            verified = false,
                            cancelled = isCancel,
                            error = if (isCancel) "Biometric verification cancelled" else errString.toString(),
                        )
                    )
                }

                override fun onAuthenticationFailed() {
                    // System keeps prompt open for retries
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setAllowedAuthenticators(BIOMETRIC_AUTH_FLAGS)
            .build()
        prompt.authenticate(promptInfo)
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): LocationPin? {
        if (!hasLocationPermission(context)) return null

        val fusedPin = withTimeoutOrNull(7_000L) {
            suspendCancellableCoroutine<LocationPin?> { cont ->
                val fused = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            cont.resume(LocationPin(roundCoord(loc.latitude), roundCoord(loc.longitude)))
                        } else {
                            fused.lastLocation
                                .addOnSuccessListener { last ->
                                    if (last != null) {
                                        cont.resume(LocationPin(roundCoord(last.latitude), roundCoord(last.longitude)))
                                    } else {
                                        cont.resume(null)
                                    }
                                }
                                .addOnFailureListener { cont.resume(null) }
                        }
                    }
                    .addOnFailureListener { cont.resume(null) }
            }
        }
        if (fusedPin != null) return fusedPin

        // Fallback to LocationManager last known location
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@runCatching null
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            loc?.let { LocationPin(roundCoord(it.latitude), roundCoord(it.longitude)) }
        }.getOrNull()
    }

    private fun roundCoord(v: Double): Double = round(v * 1_000_000.0) / 1_000_000.0

    fun shareTextFile(
        context: Context,
        filename: String,
        content: String,
        mimeType: String,
        chooserTitle: String,
    ): Boolean {
        return runCatching {
            val outFile = File(context.cacheDir, filename)
            outFile.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun observeOnlineStatus(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        fun checkConnected(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkConnected())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(checkConnected())
            }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(req, callback) }
        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }
}
