import { Capacitor } from '@capacitor/core';
import { App as CapApp } from '@capacitor/app';
import { Geolocation } from '@capacitor/geolocation';
import { Haptics, ImpactStyle, NotificationType } from '@capacitor/haptics';
import { StatusBar, Style } from '@capacitor/status-bar';
import { SplashScreen } from '@capacitor/splash-screen';
import { Keyboard } from '@capacitor/keyboard';
import { Filesystem, Directory, Encoding } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';
import { Network } from '@capacitor/network';
import {
  NativeBiometric,
  BiometryType,
  BiometricAuthError,
} from '@capgo/capacitor-native-biometric';

const WEBAUTHN_CRED_KEY = 'attendance_webauthn_cred_id';

export function isNativePlatform() {
  return Capacitor.isNativePlatform();
}

export function getPlatform() {
  return Capacitor.getPlatform(); // 'android' | 'ios' | 'web'
}

export function isStandalonePWA() {
  if (typeof window === 'undefined') return false;
  return (
    window.matchMedia?.('(display-mode: standalone)')?.matches ||
    window.navigator?.standalone === true
  );
}

function getBiometryLabel(biometryType, platform) {
  switch (biometryType) {
    case BiometryType.FACE_ID:
      return 'Face ID';
    case BiometryType.TOUCH_ID:
      return 'Touch ID';
    case BiometryType.FINGERPRINT:
      return 'Fingerprint';
    case BiometryType.FACE_AUTHENTICATION:
      return 'Face Unlock';
    case BiometryType.IRIS_AUTHENTICATION:
      return 'Iris Unlock';
    case BiometryType.MULTIPLE:
      return platform === 'ios' ? 'Face ID / Touch ID' : 'Biometrics';
    case BiometryType.DEVICE_CREDENTIAL:
      return 'Device Passcode';
    default:
      return platform === 'ios' ? 'Face ID / Touch ID' : 'Biometrics';
  }
}

function mapBiometricErrorMessage(err) {
  const code = Number(err?.code);
  switch (code) {
    case BiometricAuthError.USER_CANCEL:
    case BiometricAuthError.APP_CANCEL:
    case BiometricAuthError.SYSTEM_CANCEL:
      return { cancelled: true, error: 'Biometric verification cancelled' };
    case BiometricAuthError.USER_LOCKOUT:
      return { cancelled: false, error: 'Biometrics locked out. Unlock your device and try again.' };
    case BiometricAuthError.USER_TEMPORARY_LOCKOUT:
      return { cancelled: false, error: 'Too many attempts. Wait 30 seconds and try again.' };
    case BiometricAuthError.BIOMETRICS_NOT_ENROLLED:
      return { cancelled: false, unavailable: true, error: 'No biometrics enrolled on this device.' };
    case BiometricAuthError.PASSCODE_NOT_SET:
      return { cancelled: false, unavailable: true, error: 'Set up a device passcode or biometric lock first.' };
    case BiometricAuthError.BIOMETRICS_UNAVAILABLE:
      return { cancelled: false, unavailable: true, error: 'Biometric hardware is unavailable.' };
    case BiometricAuthError.AUTHENTICATION_FAILED:
      return { cancelled: false, error: 'Biometric verification failed. Please try again.' };
    default:
      return {
        cancelled: false,
        error: err?.message || 'Biometric verification could not be completed.',
      };
  }
}

function bufferToBase64Url(buf) {
  const bytes = new Uint8Array(buf);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function base64UrlToBuffer(str) {
  const padded = str.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((str.length + 3) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

async function isWebAuthnPlatformAvailable() {
  try {
    if (
      typeof window === 'undefined' ||
      !window.isSecureContext ||
      !window.PublicKeyCredential ||
      typeof window.PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable !== 'function'
    ) {
      return false;
    }
    return await window.PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable();
  } catch {
    return false;
  }
}

/**
 * Checks whether Face ID, Touch ID, Fingerprint, or WebAuthn platform
 * biometrics are available on the current device.
 */
export async function getBiometricStatus() {
  const platform = getPlatform();

  if (isNativePlatform()) {
    try {
      const res = await NativeBiometric.isAvailable({ useFallback: true });
      const label = getBiometryLabel(res.biometryType, platform);
      return {
        available: Boolean(res.isAvailable),
        native: true,
        webAuthn: false,
        biometryType: res.biometryType,
        label,
        strong: Boolean(res.strongBiometryIsAvailable),
        deviceIsSecure: Boolean(res.deviceIsSecure),
        errorCode: res.errorCode,
      };
    } catch {
      return {
        available: false,
        native: true,
        webAuthn: false,
        biometryType: BiometryType.NONE,
        label: platform === 'ios' ? 'Face ID / Touch ID' : 'Fingerprint',
        strong: false,
        deviceIsSecure: false,
      };
    }
  }

  const webAvailable = await isWebAuthnPlatformAvailable();
  return {
    available: webAvailable,
    native: false,
    webAuthn: webAvailable,
    biometryType: webAvailable ? BiometryType.MULTIPLE : BiometryType.NONE,
    label: webAvailable ? 'Device Biometrics' : 'Face ID / Fingerprint',
    strong: webAvailable,
    deviceIsSecure: webAvailable,
  };
}

/**
 * Subscribes to native biometry availability changes when the app resumes.
 */
export function subscribeBiometryChange(callback) {
  if (!isNativePlatform()) return () => {};
  let active = true;
  let handle = null;
  const platform = getPlatform();

  NativeBiometric.addListener('biometryChange', (res) => {
    if (!active) return;
    callback({
      available: Boolean(res.isAvailable),
      native: true,
      webAuthn: false,
      biometryType: res.biometryType,
      label: getBiometryLabel(res.biometryType, platform),
      strong: Boolean(res.strongBiometryIsAvailable),
      deviceIsSecure: Boolean(res.deviceIsSecure),
      errorCode: res.errorCode,
    });
  })
    .then((h) => {
      handle = h;
    })
    .catch(() => {});

  return () => {
    active = false;
    if (handle) {
      try {
        handle.remove();
      } catch {
        // ignore
      }
    }
  };
}

/**
 * Verifies user identity via Capacitor NativeBiometric on iOS/Android
 * or WebAuthn platform authenticator in compatible browsers.
 */
export async function authenticateBiometric({
  title = 'Verify Identity',
  subtitle = 'Attendance & Work Log',
  description = 'Authenticate with biometrics to confirm your attendance action.',
  reason = 'Verify your identity to access attendance check-in.',
  userId = 'attendance-user',
  userName = 'Attendance User',
} = {}) {
  const platform = getPlatform();

  if (isNativePlatform()) {
    try {
      const avail = await NativeBiometric.isAvailable({ useFallback: true });
      if (!avail.isAvailable) {
        return {
          verified: false,
          unavailable: true,
          error: mapBiometricErrorMessage({ code: avail.errorCode }).error,
        };
      }
      await NativeBiometric.verifyIdentity({
        reason,
        title,
        subtitle,
        description,
        negativeButtonText: 'Cancel',
        useFallback: true,
        maxAttempts: 3,
      });
      return {
        verified: true,
        method: getBiometryLabel(avail.biometryType, platform),
      };
    } catch (err) {
      const mapped = mapBiometricErrorMessage(err);
      return {
        verified: false,
        cancelled: mapped.cancelled,
        unavailable: Boolean(mapped.unavailable),
        error: mapped.error,
      };
    }
  }

  // Web / PWA fallback using WebAuthn platform authenticator (Touch ID, Face ID, Windows Hello, Android Fingerprint)
  const webAvailable = await isWebAuthnPlatformAvailable();
  if (!webAvailable || !navigator.credentials) {
    return {
      verified: false,
      unavailable: true,
      error: 'Biometrics are unavailable in this browser. Install on iOS or Android for Face ID / Fingerprint.',
    };
  }

  try {
    const challenge = new Uint8Array(32);
    window.crypto.getRandomValues(challenge);
    const savedCredId = localStorage.getItem(WEBAUTHN_CRED_KEY);

    if (savedCredId) {
      try {
        const assertion = await navigator.credentials.get({
          publicKey: {
            challenge,
            allowCredentials: [
              {
                id: base64UrlToBuffer(savedCredId),
                type: 'public-key',
                transports: ['internal'],
              },
            ],
            userVerification: 'required',
            timeout: 45000,
          },
        });
        if (assertion) {
          return { verified: true, method: 'Device Biometrics' };
        }
      } catch (getErr) {
        if (getErr?.name === 'NotAllowedError') {
          return { verified: false, cancelled: true, error: 'Biometric verification cancelled' };
        }
        // Credential may have been cleared on device — re-enroll below
        localStorage.removeItem(WEBAUTHN_CRED_KEY);
      }
    }

    const userBytes = new TextEncoder().encode(String(userId || 'attendance-user').slice(0, 64));
    const credential = await navigator.credentials.create({
      publicKey: {
        challenge,
        rp: {
          name: 'Attendance & Work Log',
          id: window.location.hostname,
        },
        user: {
          id: userBytes,
          name: String(userName || 'user'),
          displayName: String(userName || 'Attendance User'),
        },
        pubKeyCredParams: [
          { type: 'public-key', alg: -7 },
          { type: 'public-key', alg: -257 },
        ],
        authenticatorSelection: {
          authenticatorAttachment: 'platform',
          userVerification: 'required',
        },
        timeout: 45000,
      },
    });

    if (credential?.rawId) {
      localStorage.setItem(WEBAUTHN_CRED_KEY, bufferToBase64Url(credential.rawId));
      return { verified: true, method: 'Device Biometrics' };
    }
    return { verified: false, error: 'Biometric verification failed.' };
  } catch (err) {
    if (err?.name === 'NotAllowedError') {
      return { verified: false, cancelled: true, error: 'Biometric verification cancelled' };
    }
    if (err?.name === 'SecurityError' || err?.name === 'NotSupportedError') {
      return {
        verified: false,
        unavailable: true,
        error: 'Biometric prompt is restricted in embedded previews. Works directly on mobile or standalone app.',
      };
    }
    return {
      verified: false,
      error: err?.message || 'Biometric verification failed.',
    };
  }
}

/**
 * Triggers native Taptic / haptic feedback on iOS & Android via Capacitor,
 * falling back to Web Vibration API in browsers.
 */
export async function triggerHaptic(type = 'light') {
  if (isNativePlatform()) {
    try {
      if (type === 'success') {
        await Haptics.notification({ type: NotificationType.Success });
        return;
      }
      if (type === 'warning') {
        await Haptics.notification({ type: NotificationType.Warning });
        return;
      }
      if (type === 'error') {
        await Haptics.notification({ type: NotificationType.Error });
        return;
      }
      if (type === 'heavy') {
        await Haptics.impact({ style: ImpactStyle.Heavy });
        return;
      }
      if (type === 'medium' || (Array.isArray(type) && type.length > 1)) {
        await Haptics.impact({ style: ImpactStyle.Medium });
        return;
      }
      await Haptics.impact({ style: ImpactStyle.Light });
      return;
    } catch {
      // Ignore haptic errors on unsupported devices
    }
  }

  if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
    const pattern = typeof type === 'number' || Array.isArray(type) ? type : type === 'success' ? [12, 24, 12] : 10;
    try {
      navigator.vibrate(pattern);
    } catch {
      // Ignore vibration permission errors
    }
  }
}

/**
 * Acquires GPS coordinates using native iOS/Android permissions when running
 * in Capacitor, or browser geolocation when running on the web.
 */
export async function getNativeLocation() {
  if (isNativePlatform()) {
    try {
      const perms = await Geolocation.checkPermissions();
      if (perms.location !== 'granted' && perms.coarseLocation !== 'granted') {
        const requested = await Geolocation.requestPermissions();
        if (requested.location !== 'granted' && requested.coarseLocation !== 'granted') {
          return null;
        }
      }
      const pos = await Geolocation.getCurrentPosition({
        enableHighAccuracy: true,
        timeout: 10000,
      });
      return {
        lat: Number(pos.coords.latitude.toFixed(6)),
        lng: Number(pos.coords.longitude.toFixed(6)),
      };
    } catch {
      return null;
    }
  }

  return new Promise((resolve) => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      resolve(null);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) =>
        resolve({
          lat: Number(pos.coords.latitude.toFixed(6)),
          lng: Number(pos.coords.longitude.toFixed(6)),
        }),
      () => resolve(null),
      { enableHighAccuracy: true, timeout: 8000 }
    );
  });
}

/**
 * Exports a text/CSV/JSON file using the native iOS/Android share sheet via
 * Capacitor Filesystem + Share, or triggers a browser download on web.
 */
export async function exportTextFile({ filename, content, mimeType = 'text/plain;charset=utf-8;', title }) {
  if (isNativePlatform()) {
    try {
      await Filesystem.writeFile({
        path: filename,
        data: content,
        directory: Directory.Cache,
        encoding: Encoding.UTF8,
      });
      const { uri } = await Filesystem.getUri({
        path: filename,
        directory: Directory.Cache,
      });
      await Share.share({
        title: title || filename,
        url: uri,
        dialogTitle: title || `Share ${filename}`,
      });
      return { shared: true };
    } catch {
      // Fall through to web download fallback if share sheet is dismissed or unavailable
    }
  }

  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
  return { shared: false };
}

/**
 * Configures native StatusBar, SplashScreen, Keyboard classes, and Android
 * hardware Back button handling.
 */
export function initNativeApp({ onBackButton, onAppResume } = {}) {
  const platform = getPlatform();
  const native = isNativePlatform();

  if (typeof document !== 'undefined') {
    document.documentElement.setAttribute('data-platform', platform);
    document.documentElement.setAttribute('data-native', native ? 'true' : 'false');
  }

  if (!native) {
    return () => {};
  }

  const listeners = [];

  (async () => {
    try {
      await StatusBar.setStyle({ style: Style.Light });
      if (platform === 'android') {
        await StatusBar.setBackgroundColor({ color: '#f6f7f4' });
        await StatusBar.setOverlaysWebView({ overlay: false });
      }
    } catch {
      // StatusBar unavailable
    }

    try {
      await SplashScreen.hide();
    } catch {
      // SplashScreen unavailable
    }

    try {
      const kbShow = await Keyboard.addListener('keyboardWillShow', () => {
        document.documentElement.classList.add('keyboard-open');
      });
      const kbHide = await Keyboard.addListener('keyboardWillHide', () => {
        document.documentElement.classList.remove('keyboard-open');
      });
      listeners.push(kbShow, kbHide);
    } catch {
      // Keyboard plugin unavailable
    }

    if (onBackButton) {
      try {
        const backHandle = await CapApp.addListener('backButton', ({ canGoBack }) => {
          const handled = onBackButton();
          if (!handled && !canGoBack) {
            CapApp.minimizeApp();
          }
        });
        listeners.push(backHandle);
      } catch {
        // App backButton unavailable
      }
    }

    if (onAppResume) {
      try {
        const stateHandle = await CapApp.addListener('appStateChange', ({ isActive }) => {
          if (isActive) onAppResume();
        });
        listeners.push(stateHandle);
      } catch {
        // App state listener unavailable
      }
    }
  })();

  return () => {
    listeners.forEach((l) => {
      try {
        l.remove();
      } catch {
        // ignore
      }
    });
  };
}

/**
 * Subscribes to online/offline connectivity changes across native and web.
 */
export function subscribeNetworkStatus(callback) {
  let active = true;
  let nativeHandle = null;

  const notify = (connected) => {
    if (active) callback(Boolean(connected));
  };

  if (isNativePlatform()) {
    Network.getStatus()
      .then((status) => notify(status.connected))
      .catch(() => notify(true));

    Network.addListener('networkStatusChange', (status) => {
      notify(status.connected);
    })
      .then((handle) => {
        nativeHandle = handle;
      })
      .catch(() => {});
  }

  const handleOnline = () => notify(true);
  const handleOffline = () => notify(false);

  window.addEventListener('online', handleOnline);
  window.addEventListener('offline', handleOffline);

  return () => {
    active = false;
    window.removeEventListener('online', handleOnline);
    window.removeEventListener('offline', handleOffline);
    if (nativeHandle) {
      try {
        nativeHandle.remove();
      } catch {
        // ignore
      }
    }
  };
}
