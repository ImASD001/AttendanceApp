import { useState } from 'react';
import { Download, Share, PlusSquare, X } from 'lucide-react';
import { usePWAInstall } from '../hooks/usePWAInstall';
import { triggerHaptic } from '../utils/nativeBridge';

export default function PWAInstallButton({ onInstalled }) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  if (isInstalled) {
    return null;
  }

  const handleInstallClick = async () => {
    triggerHaptic('light');
    if (isInstallable) {
      const accepted = await install();
      if (accepted) {
        triggerHaptic('success');
        onInstalled?.();
      }
      return;
    }
    if (isIOS) {
      setShowIOSGuide(true);
    }
  };

  if (!isInstallable && !isIOS) {
    return null;
  }

  return (
    <>
      <button
        type="button"
        className="pwa-header-install-btn"
        onClick={handleInstallClick}
        aria-label={isIOS ? 'Install on iOS' : 'Install App'}
      >
        <Download size={14} />
        <span>{isIOS ? 'Install' : 'Install App'}</span>
      </button>

      {showIOSGuide && (
        <div className="modal-backdrop" onClick={() => setShowIOSGuide(false)}>
          <div className="bottom-sheet mobile-guide-sheet" onClick={(e) => e.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <div>
                <h3>Install on iPhone &amp; iPad</h3>
                <span className="sheet-day">Add Attendance &amp; Work Log to your Home Screen</span>
              </div>
              <button
                type="button"
                className="icon-btn"
                onClick={() => setShowIOSGuide(false)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <ol className="ios-install-steps">
              <li>
                <span className="ios-step-icon"><Share size={16} /></span>
                <div>
                  <strong>Tap Share in Safari</strong>
                  <span>Find the share icon in the bottom toolbar of Safari.</span>
                </div>
              </li>
              <li>
                <span className="ios-step-icon"><PlusSquare size={16} /></span>
                <div>
                  <strong>Tap Add to Home Screen</strong>
                  <span>Scroll the action sheet and confirm with Add.</span>
                </div>
              </li>
            </ol>

            <button
              type="button"
              className="done-btn"
              style={{ width: '100%' }}
              onClick={() => setShowIOSGuide(false)}
            >
              Got it
            </button>
          </div>
        </div>
      )}
    </>
  );
}
