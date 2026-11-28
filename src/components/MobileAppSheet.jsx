import { useState } from 'react';
import {
  Smartphone,
  Download,
  Share,
  PlusSquare,
  Check,
  MapPin,
  Vibrate,
  WifiOff,
  Share2,
  X,
} from 'lucide-react';
import { usePWAInstall } from '../hooks/usePWAInstall';
import { getPlatform, isNativePlatform, isStandalonePWA, triggerHaptic } from '../utils/nativeBridge';

export default function MobileAppSheet({ isOpen, onClose, onInstalled }) {
  const { isInstallable, isInstalled, isIOS, isAndroid, install } = usePWAInstall();
  const [activeGuide, setActiveGuide] = useState(() => (isIOS ? 'ios' : 'android'));

  if (!isOpen) return null;

  const platform = getPlatform();
  const native = isNativePlatform();
  const standalone = isStandalonePWA();

  const runtimeLabel = native
    ? platform === 'ios'
      ? 'Native iOS App'
      : 'Native Android App'
    : standalone
    ? 'Installed App Mode'
    : isIOS
    ? 'iOS Safari Browser'
    : isAndroid
    ? 'Android Browser'
    : 'Web Browser';

  const handleInstallNow = async () => {
    triggerHaptic('light');
    const accepted = await install();
    if (accepted) {
      triggerHaptic('success');
      onInstalled?.();
      onClose();
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="bottom-sheet mobile-app-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="sheet-header">
          <div>
            <h3>Android &amp; iOS App</h3>
            <span className="sheet-day">Current mode: {runtimeLabel}</span>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close">
            <X size={18} />
          </button>
        </div>

        <div className="mobile-app-body">
          {/* Native capabilities summary */}
          <div className="mobile-capabilities-grid">
            <div className="mobile-cap-item">
              <MapPin size={16} />
              <div>
                <strong>GPS Check-in</strong>
                <span>Native location pin</span>
              </div>
            </div>
            <div className="mobile-cap-item">
              <Vibrate size={16} />
              <div>
                <strong>Haptics</strong>
                <span>Taptic &amp; vibration</span>
              </div>
            </div>
            <div className="mobile-cap-item">
              <WifiOff size={16} />
              <div>
                <strong>Offline Ready</strong>
                <span>Local sync &amp; cache</span>
              </div>
            </div>
            <div className="mobile-cap-item">
              <Share2 size={16} />
              <div>
                <strong>Native Export</strong>
                <span>Share CSV &amp; backups</span>
              </div>
            </div>
          </div>

          {!isInstalled && isInstallable && (
            <button
              type="button"
              className="mobile-install-primary-btn"
              onClick={handleInstallNow}
            >
              <Download size={17} />
              <span>Install App on This Device</span>
            </button>
          )}

          {isInstalled && (
            <div className="mobile-installed-banner">
              <Check size={16} />
              <span>
                {native
                  ? `Running as a native ${platform === 'ios' ? 'iOS' : 'Android'} app`
                  : 'Installed on your home screen'}
              </span>
            </div>
          )}

          {/* Platform instructions tabs */}
          <div className="mobile-guide-tabs" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={activeGuide === 'android'}
              className={`mobile-guide-tab ${activeGuide === 'android' ? 'active' : ''}`}
              onClick={() => setActiveGuide('android')}
            >
              Android
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeGuide === 'ios'}
              className={`mobile-guide-tab ${activeGuide === 'ios' ? 'active' : ''}`}
              onClick={() => setActiveGuide('ios')}
            >
              iOS (iPhone / iPad)
            </button>
          </div>

          {activeGuide === 'android' ? (
            <div className="mobile-guide-card">
              <div className="mobile-guide-section">
                <div className="mobile-guide-label">Instant Install (Chrome)</div>
                <p>
                  Open this app in Chrome on Android and tap <strong>Install App</strong> or choose{' '}
                  <strong>Add to Home screen</strong> from the browser menu.
                </p>
              </div>
              <div className="mobile-guide-section">
                <div className="mobile-guide-label">Native APK / Play Store Build (Capacitor)</div>
                <p>
                  The native Android Studio project is generated in <code>android/</code>. Run:
                </p>
                <div className="mobile-cmd-box">npm run cap:android</div>
              </div>
            </div>
          ) : (
            <div className="mobile-guide-card">
              <div className="mobile-guide-section">
                <div className="mobile-guide-label">Instant Install (Safari)</div>
                <ol className="ios-install-steps compact">
                  <li>
                    <span className="ios-step-icon"><Share size={14} /></span>
                    <span>Tap the <strong>Share</strong> button in Safari.</span>
                  </li>
                  <li>
                    <span className="ios-step-icon"><PlusSquare size={14} /></span>
                    <span>Select <strong>Add to Home Screen</strong> and tap <strong>Add</strong>.</span>
                  </li>
                </ol>
              </div>
              <div className="mobile-guide-section">
                <div className="mobile-guide-label">Native IPA / App Store Build (Capacitor)</div>
                <p>
                  The native Xcode project is generated in <code>ios/</code>. On macOS, run:
                </p>
                <div className="mobile-cmd-box">npm run cap:ios</div>
              </div>
            </div>
          )}

          <div className="mobile-app-meta">
            <Smartphone size={14} />
            <span>Bundle ID: com.attendance.worklog</span>
          </div>
        </div>
      </div>
    </div>
  );
}
