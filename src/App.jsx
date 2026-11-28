import { useState, useEffect, useMemo, useRef } from 'react';
import {
  ChevronLeft,
  ChevronRight,
  Download,
  Upload,
  Settings,
  X,
  Check,
  Calendar,
  FileText,
  Smartphone,
  Trash2,
  LogIn,
  LogOut,
  Cloud,
  Menu,
  MapPin,
  Clock,
  AlignLeft,
  MoreHorizontal,
  Sun,
  Moon,
  Briefcase,
  Eye,
  EyeOff,
  Fingerprint,
  ShieldCheck,
  RefreshCw,
  CheckCircle2,
} from 'lucide-react';
import HorizontalDatePicker from './components/HorizontalDatePicker';
import CalendarView from './components/CalendarView';
import DayEditor from './components/DayEditor';
import LeaveEntryModal from './components/LeaveEntryModal';
import PWAInstallButton from './components/PWAInstallButton';
import MobileAppSheet from './components/MobileAppSheet';
import OfflineIndicator from './components/OfflineIndicator';
import {
  initNativeApp,
  triggerHaptic,
  getNativeLocation,
  exportTextFile,
  isNativePlatform,
  getPlatform,
  getBiometricStatus,
  subscribeBiometryChange,
  authenticateBiometric,
  subscribeNetworkStatus,
} from './utils/nativeBridge';
import {
  isSupabaseConfigured,
  signInWithUsername,
  signUpWithEmail,
  signOutUser,
  subscribeToAuth,
  loadUserAttendance,
  saveUserAttendance,
  subscribeToUserAttendance,
} from './supabase';
import {
  STATUS_OPTIONS,
  STATUS_MAP,
  MONTH_NAMES_FULL,
  DEFAULT_STATE,
  loadState,
  saveState,
  getMonthDays,
  calculateTillDateTotals,
  exportMonthCSV,
  toDateKey,
  formatDisplayDate,
  getAutoCompOffPatch,
} from './attendanceData';
import './App.css';

function parseTimeToDate(timeStr, dateKey) {
  if (!timeStr) return null;
  const base = new Date(`${dateKey}T00:00:00`);
  const match = timeStr.trim().match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(AM|PM)?$/i);
  if (!match) return null;
  let hours = parseInt(match[1], 10);
  const minutes = parseInt(match[2], 10);
  const seconds = match[3] ? parseInt(match[3], 10) : 0;
  const meridiem = match[4]?.toUpperCase();
  if (meridiem === 'PM' && hours < 12) hours += 12;
  if (meridiem === 'AM' && hours === 12) hours = 0;
  base.setHours(hours, minutes, seconds, 0);
  return base;
}

function formatElapsed(ms) {
  const totalSec = Math.max(0, Math.floor(ms / 1000));
  const hrs = String(Math.floor(totalSec / 3600)).padStart(2, '0');
  const mins = String(Math.floor((totalSec % 3600) / 60)).padStart(2, '0');
  const secs = String(totalSec % 60).padStart(2, '0');
  return `${hrs}:${mins}:${secs}`;
}

function formatNum(value) {
  const num = Number(value || 0);
  const rounded = Math.round(num * 10) / 10;
  return Number.isInteger(rounded) ? String(rounded) : rounded.toFixed(1);
}

export default function App() {
  const [nowMs, setNowMs] = useState(() => Date.now());

  useEffect(() => {
    const id = setInterval(() => setNowMs(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);
  const today = useMemo(() => new Date(), []);
  const todayKey = toDateKey(today.getFullYear(), today.getMonth(), today.getDate());

  const [state, setState] = useState(() => loadState());
  const year = today.getFullYear();
  const month = today.getMonth();
  const [activeTab, setActiveTab] = useState(() => localStorage.getItem('attendance_active_tab') || 'logs');
  useEffect(() => {
    localStorage.setItem('attendance_active_tab', activeTab);
  }, [activeTab]);
  const [theme, setTheme] = useState('light');
  const [selectedDate, setSelectedDate] = useState(todayKey);
  const [isCalendarOpen, setIsCalendarOpen] = useState(false);
  const [isDayEditorOpen, setIsDayEditorOpen] = useState(false);
  const [returnToCalendar, setReturnToCalendar] = useState(false);
  const [isLeaveEntryOpen, setIsLeaveEntryOpen] = useState(false);
  const [accentColor, setAccentColor] = useState(() => localStorage.getItem('attendance_accent_color') || 'default');

  useEffect(() => {
    localStorage.setItem('attendance_accent_color', accentColor);
    const root = document.documentElement;
    if (!accentColor || accentColor === 'default') {
      root.removeAttribute('data-custom-accent');
      root.style.removeProperty('--accent-primary');
      root.style.removeProperty('--accent-soft');
      root.style.removeProperty('--accent-border');
    } else {
      root.setAttribute('data-custom-accent', 'true');
      root.style.setProperty('--accent-primary', accentColor);
      root.style.setProperty('--accent-soft', `${accentColor}26`);
      root.style.setProperty('--accent-border', `${accentColor}59`);
    }
  }, [accentColor]);
  useEffect(() => {
    localStorage.setItem('attendance_theme', theme);
    document.documentElement.setAttribute('data-theme', theme);
  }, [theme]);
  const [selectedLeave, setSelectedLeave] = useState(null);
  const [editingDay, setEditingDay] = useState(null);
  const [showSettings, setShowSettings] = useState(false);
  const [showMobileAppSheet, setShowMobileAppSheet] = useState(false);
  const [activeMoreModal, setActiveMoreModal] = useState(null);
  const [showMenu, setShowMenu] = useState(false);
  const [holidayDate, setHolidayDate] = useState('');
  const [holidayName, setHolidayName] = useState('');
  const [locating, setLocating] = useState(false);
  const [installPrompt, setInstallPrompt] = useState(null);
  const [user, setUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(isSupabaseConfigured);
  const [syncing, setSyncing] = useState(false);
  const [syncStatus, setSyncStatus] = useState(() => (isSupabaseConfigured ? 'loading' : 'local'));
  const [lastSyncedAt, setLastSyncedAt] = useState(null);
  const [biometricInfo, setBiometricInfo] = useState({
    available: false,
    native: isNativePlatform(),
    webAuthn: false,
    label: getPlatform() === 'ios' ? 'Face ID' : 'Fingerprint',
    strong: false,
  });
  const [biometricLockEnabled, setBiometricLockEnabled] = useState(() => {
    const saved = localStorage.getItem('attendance_biometric_lock');
    if (saved === 'off') return false;
    if (saved === 'on') return true;
    return true; // Default ON whenever device supports biometrics
  });
  const [verifyingBiometric, setVerifyingBiometric] = useState(false);
  const [toast, setToast] = useState('');
  const fileInputRef = useRef(null);
  const backStateRef = useRef({});
  const remoteHydratedUserRef = useRef(null);
  const skipNextSyncRef = useRef(false);
  const lastSyncedPayloadRef = useRef('');
  const pendingSyncRef = useRef(false);
  const latestStateRef = useRef(state);
  const latestUserRef = useRef(user);
  const biometricAuthStampRef = useRef({ verifiedAt: 0, method: '' });

  useEffect(() => {
    latestStateRef.current = state;
  }, [state]);

  useEffect(() => {
    latestUserRef.current = user;
  }, [user]);

  useEffect(() => {
    let active = true;
    getBiometricStatus().then((info) => {
      if (active) setBiometricInfo(info);
    });
    const unsub = subscribeBiometryChange((info) => {
      if (active) setBiometricInfo(info);
    });
    return () => {
      active = false;
      unsub();
    };
  }, []);

  const pushStateToSupabase = async (targetUser, targetState) => {
    if (!isSupabaseConfigured || !targetUser?.id) return false;
    const serialized = JSON.stringify({
      entries: targetState.entries || {},
      openingBalances: targetState.openingBalances || { sick: 0, comp: 0, paid: 0 },
    });
    if (serialized === lastSyncedPayloadRef.current && !pendingSyncRef.current) {
      return true;
    }
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      pendingSyncRef.current = true;
      setSyncStatus('offline');
      return false;
    }
    setSyncing(true);
    setSyncStatus('syncing');
    try {
      const res = await saveUserAttendance(
        targetUser.id,
        targetState,
        targetUser.user_metadata?.full_name || targetUser.user_metadata?.name || targetUser.email || ''
      );
      lastSyncedPayloadRef.current = serialized;
      pendingSyncRef.current = false;
      setLastSyncedAt(res?.updatedAt || new Date().toISOString());
      setSyncStatus('synced');
      return true;
    } catch {
      pendingSyncRef.current = true;
      setSyncStatus(typeof navigator !== 'undefined' && navigator.onLine === false ? 'offline' : 'error');
      return false;
    } finally {
      setSyncing(false);
    }
  };

  useEffect(() => {
    saveState(state);
    if (!isSupabaseConfigured) {
      setSyncStatus('local');
      return;
    }
    if (!user?.id) return;
    // Wait until initial remote fetch for this user finishes to avoid overwriting cloud data
    if (remoteHydratedUserRef.current !== user.id) return;
    if (skipNextSyncRef.current) {
      skipNextSyncRef.current = false;
      return;
    }

    const serialized = JSON.stringify({
      entries: state.entries || {},
      openingBalances: state.openingBalances || { sick: 0, comp: 0, paid: 0 },
    });
    if (serialized === lastSyncedPayloadRef.current) return;

    pendingSyncRef.current = true;
    const timer = setTimeout(() => {
      pushStateToSupabase(user, state);
    }, 350);
    return () => clearTimeout(timer);
  }, [state, user]);

  useEffect(() => {
    if (!isSupabaseConfigured) return;
    return subscribeNetworkStatus((connected) => {
      if (!connected) {
        if (latestUserRef.current?.id) setSyncStatus('offline');
        return;
      }
      if (
        latestUserRef.current?.id &&
        remoteHydratedUserRef.current === latestUserRef.current.id &&
        pendingSyncRef.current
      ) {
        pushStateToSupabase(latestUserRef.current, latestStateRef.current);
      }
    });
  }, []);

  useEffect(() => {
    const unsub = subscribeToAuth(async (supaUser) => {
      setUser(supaUser);
      setAuthLoading(false);
      if (supaUser?.id) {
        setSyncStatus('loading');
        remoteHydratedUserRef.current = null;
        try {
          const remote = await loadUserAttendance(supaUser.id);
          if (remote && typeof remote.entries === 'object') {
            const normalized = {
              entries: remote.entries || {},
              openingBalances: {
                sick: Number(remote.openingBalances?.sick) || 0,
                comp: Number(remote.openingBalances?.comp) || 0,
                paid: Number(remote.openingBalances?.paid) || 0,
              },
            };
            lastSyncedPayloadRef.current = JSON.stringify(normalized);
            skipNextSyncRef.current = true;
            remoteHydratedUserRef.current = supaUser.id;
            setState(normalized);
            setLastSyncedAt(remote.updatedAt || new Date().toISOString());
            setSyncStatus('synced');
          } else {
            // Brand-new account with no cloud row yet: mark hydrated and seed cloud if local has data
            remoteHydratedUserRef.current = supaUser.id;
            const currentLocal = latestStateRef.current;
            const hasLocalEntries = Object.keys(currentLocal?.entries || {}).length > 0;
            if (hasLocalEntries) {
              await pushStateToSupabase(supaUser, currentLocal);
            } else {
              lastSyncedPayloadRef.current = JSON.stringify({
                entries: currentLocal.entries || {},
                openingBalances: currentLocal.openingBalances || { sick: 0, comp: 0, paid: 0 },
              });
              setSyncStatus('synced');
            }
          }
        } catch {
          remoteHydratedUserRef.current = supaUser.id;
          setSyncStatus(typeof navigator !== 'undefined' && navigator.onLine === false ? 'offline' : 'error');
          showToast('Using offline data');
        }
      } else if (isSupabaseConfigured) {
        remoteHydratedUserRef.current = null;
        lastSyncedPayloadRef.current = '';
        pendingSyncRef.current = false;
        setLastSyncedAt(null);
        setSyncStatus('local');
        setState(DEFAULT_STATE);
      }
    });
    return () => unsub();
  }, []);

  useEffect(() => {
    const handler = (e) => {
      e.preventDefault();
      setInstallPrompt(e);
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 2500);
  };

  const haptic = (pattern = 'light') => {
    triggerHaptic(pattern);
  };

  useEffect(() => {
    const onTap = (e) => {
      if (e.target.closest('button, a, select, [role="button"]')) {
        triggerHaptic('light');
      }
    };
    document.addEventListener('pointerdown', onTap, { passive: true });
    return () => document.removeEventListener('pointerdown', onTap);
  }, []);

  useEffect(() => {
    return initNativeApp({
      onBackButton: () => {
        const s = backStateRef.current;
        if (s.showCheckInSheet) { setShowCheckInSheet(false); return true; }
        if (s.showMobileAppSheet) { setShowMobileAppSheet(false); return true; }
        if (s.activeMoreModal) { setActiveMoreModal(null); return true; }
        if (s.showSettings) { setShowSettings(false); return true; }
        if (s.isLeaveEntryOpen) { setIsLeaveEntryOpen(false); return true; }
        if (s.editingDay) { setEditingDay(null); return true; }
        if (s.isDayEditorOpen) { setIsDayEditorOpen(false); return true; }
        if (s.isCalendarOpen) { setIsCalendarOpen(false); return true; }
        if (s.selectedLeave) { setSelectedLeave(null); return true; }
        if (s.activeTab && s.activeTab !== 'logs') { setActiveTab('logs'); return true; }
        return false;
      },
      onAppResume: () => {
        setNowMs(Date.now());
        getBiometricStatus().then((info) => setBiometricInfo(info));
        if (
          latestUserRef.current?.id &&
          remoteHydratedUserRef.current === latestUserRef.current.id &&
          pendingSyncRef.current
        ) {
          pushStateToSupabase(latestUserRef.current, latestStateRef.current);
        }
      },
    });
  }, []);

  const days = useMemo(() => getMonthDays(year, month), [year, month]);
  const tillDateTotals = useMemo(
    () => calculateTillDateTotals(state.entries, state.openingBalances, year, month),
    [state.entries, state.openingBalances, year, month]
  );
  useEffect(() => {
    if (!user?.id) return;
    return subscribeToUserAttendance(user.id, (remote) => {
      const normalized = {
        entries: remote.entries || {},
        openingBalances: {
          sick: Number(remote.openingBalances?.sick) || 0,
          comp: Number(remote.openingBalances?.comp) || 0,
          paid: Number(remote.openingBalances?.paid) || 0,
        },
      };
      const serialized = JSON.stringify(normalized);
      if (serialized === lastSyncedPayloadRef.current) {
        if (remote.updatedAt) setLastSyncedAt(remote.updatedAt);
        setSyncStatus('synced');
        return;
      }
      lastSyncedPayloadRef.current = serialized;
      skipNextSyncRef.current = true;
      setState(normalized);
      if (remote.updatedAt) setLastSyncedAt(remote.updatedAt);
      setSyncStatus('synced');
    });
  }, [user?.id]);

  const weeklyWork = useMemo(() => {
    const start = new Date(today);
    start.setHours(0, 0, 0, 0);
    start.setDate(start.getDate() - ((start.getDay() + 6) % 7));

    const totalForWeek = (weekStart) => {
      let minutes = 0;
      for (let offset = 0; offset < 7; offset++) {
        const date = new Date(weekStart);
        date.setDate(weekStart.getDate() + offset);
        const dateKey = toDateKey(date.getFullYear(), date.getMonth(), date.getDate());
        const entry = state.entries[dateKey];
        if (!entry) continue;
        if (entry.checkInTime && entry.checkOutTime) {
          const inDate = parseTimeToDate(entry.checkInTime, dateKey);
          const outDate = parseTimeToDate(entry.checkOutTime, dateKey);
          if (inDate && outDate) {
            const difference = Math.round((outDate.getTime() - inDate.getTime()) / 60000);
            if (Number.isFinite(difference) && difference > 0) minutes += difference;
          }
        } else if (entry.checkInTime && !entry.checkOutTime && dateKey === todayKey) {
          const inDate = parseTimeToDate(entry.checkInTime, dateKey);
          if (inDate) {
            const difference = Math.round((nowMs - inDate.getTime()) / 60000);
            if (Number.isFinite(difference) && difference > 0) minutes += difference;
          }
        } else if (entry.status === 'WOH' || entry.status === 'OD') {
          minutes += 9 * 60;
        }
      }
      return minutes / 60;
    };

    const hours = totalForWeek(start);
    const previousStart = new Date(start);
    previousStart.setDate(previousStart.getDate() - 7);
    const previousHours = totalForWeek(previousStart);
    const trend = previousHours > 0 ? ((hours - previousHours) / previousHours) * 100 : 0;

    return {
      hours,
      remaining: Math.max(0, 40 - hours),
      progress: Math.min(100, (hours / 40) * 100),
      trend,
    };
  }, [state.entries, today]);

  const leaveStats = useMemo(() => {
    const entriesList = Object.entries(state.entries).sort(([a], [b]) => b.localeCompare(a));
    const calc = (field, statusFilter) => {
      let consumed = 0;
      let accrued = 0;
      const txs = [];
      for (const [dateKey, e] of entriesList) {
        if (!e) continue;
        const val = Number(e[field]) || 0;
        if (val < 0) consumed += Math.abs(val);
        if (val > 0) accrued += val;
        if (val !== 0 || (statusFilter && e.status === statusFilter)) {
          txs.push({
            dateKey,
            delta: val !== 0 ? val : (statusFilter === 'A' ? -1.0 : 0),
            notes: e.notes || STATUS_MAP[e.status]?.label || '',
            status: e.status,
          });
        }
      }
      return { consumed, accrued, txs };
    };

    const comp = calc('comp');
    const paid = calc('paid');
    const sick = calc('sick');
    const unpaid = calc('unpaid', 'A');
    const quarterlyAccrued = (Math.floor(today.getMonth() / 3) + 1) * 3;

    return {
      comp: {
        title: 'Comp Offs',
        available: tillDateTotals.comp,
        consumed: comp.consumed,
        accrued: comp.accrued,
        quota: 0,
        txs: comp.txs,
      },
      paid: {
        title: 'Paid Leave',
        available: Math.max(0, quarterlyAccrued + (Number(state.openingBalances?.paid) || 0) - paid.consumed),
        consumed: paid.consumed,
        accrued: quarterlyAccrued,
        quota: 12,
        txs: paid.txs,
      },
      sick: {
        title: 'Sick Leave',
        available: Math.max(0, quarterlyAccrued + (Number(state.openingBalances?.sick) || 0) - sick.consumed),
        consumed: sick.consumed,
        accrued: quarterlyAccrued,
        quota: 12,
        txs: sick.txs,
      },
      unpaid: {
        title: 'Unpaid Leave',
        available: '∞',
        consumed: unpaid.consumed,
        accrued: 0,
        quota: '∞',
        txs: unpaid.txs,
      },
    };
  }, [state.entries, tillDateTotals, month]);

  const leaveHistory = useMemo(() => {
    return Object.entries(state.entries)
      .filter(([, e]) => e && ['CO', 'SL', 'PL', 'A'].includes(e.status))
      .sort(([a], [b]) => b.localeCompare(a));
  }, [state.entries]);

  // Recent unique notes for quick-tap chips
  const recentNotes = useMemo(() => {
    const seen = new Set();
    const list = [];
    const keys = Object.keys(state.entries).sort().reverse();
    for (const k of keys) {
      const n = (state.entries[k]?.notes || '').trim();
      if (n && !seen.has(n)) {
        seen.add(n);
        list.push(n);
        if (list.length >= 6) break;
      }
    }
    return list;
  }, [state.entries]);

  const updateEntry = (dateKey, patch) => {
    setState((prev) => {
      const current = prev.entries[dateKey] || { status: '', sick: '', comp: '', paid: '', notes: '' };
      const next = { ...current, ...patch };
      const isEmpty =
        !next.status &&
        next.sick === '' &&
        next.comp === '' &&
        next.paid === '' &&
        !(next.notes || '').trim();
      const nextEntries = { ...prev.entries };
      if (isEmpty) {
        delete nextEntries[dateKey];
      } else {
        nextEntries[dateKey] = next;
      }
      return { ...prev, entries: nextEntries };
    });
  };

  const applyStatus = (dateKey, code) => {
    const current = state.entries[dateKey] || {};
    if (current.status === code) {
      updateEntry(dateKey, { status: '', sick: '', comp: '', paid: '' });
      return;
    }

    if (code === 'P') {
      if (dateKey > todayKey) {
        showToast('Cannot mark Present for future dates');
        return;
      }
      if (dateKey === todayKey) {
        showToast('Use Check in button for today');
        return;
      }
    }

    if (code === 'SL') {
      const addDays = (iso, delta) => {
        const d = new Date(`${iso}T00:00:00`);
        d.setDate(d.getDate() + delta);
        return toDateKey(d.getFullYear(), d.getMonth(), d.getDate());
      };
      let streak = 1;
      let step = -1;
      while (state.entries[addDays(dateKey, step)]?.status === 'SL') {
        streak += 1;
        step -= 1;
      }
      step = 1;
      while (state.entries[addDays(dateKey, step)]?.status === 'SL') {
        streak += 1;
        step += 1;
      }
      if (streak > 3) {
        showToast('Sick Leave can be added for max 3 consecutive days');
        return;
      }
    }

    const opt = STATUS_MAP[code];
    if (!opt) return;
    const autoComp = getAutoCompOffPatch(dateKey, code, current);
    updateEntry(dateKey, {
      status: code,
      sick: opt.defaults.sick,
      comp: autoComp ? autoComp.comp : opt.defaults.comp,
      paid: opt.defaults.paid,
      ...(autoComp ? { notes: autoComp.notes } : {}),
    });
    if (autoComp) {
      showToast('+1.0 Comp-Off added automatically');
    }
  };

  const handleAddHoliday = (e) => {
    e.preventDefault();
    if (!holidayDate) return;
    updateEntry(holidayDate, {
      status: 'PH',
      sick: '',
      comp: '',
      paid: '',
      notes: holidayName.trim() || 'Public Holiday',
    });
    setHolidayDate('');
    setHolidayName('');
    showToast('Public holiday added');
  };

  const publicHolidays = useMemo(() => {
    return Object.entries(state.entries)
      .filter(([, v]) => v?.status === 'PH')
      .sort(([a], [b]) => a.localeCompare(b));
  }, [state.entries]);

  const [authMode, setAuthMode] = useState('signin');
  const [authUsername, setAuthUsername] = useState('');
  const [authEmail, setAuthEmail] = useState('');
  const [authPassword, setAuthPassword] = useState('');
  const [authConfirmPassword, setAuthConfirmPassword] = useState('');
  const [showMpin, setShowMpin] = useState(false);
  const [authSubmitting, setAuthSubmitting] = useState(false);

  const handleEmailAuthSubmit = async (e) => {
    e.preventDefault();
    if (!authUsername.trim()) {
      showToast('Enter your username');
      return;
    }
    if (authMode === 'signup' && !authEmail.trim()) {
      showToast('Enter your email address');
      return;
    }
    if (!/^\d{4}$/.test(authPassword)) {
      showToast('MPIN must be 4 digits');
      return;
    }
    if (authMode === 'signup' && authPassword !== authConfirmPassword) {
      showToast('MPINs do not match');
      return;
    }
    setAuthSubmitting(true);
    try {
      if (authMode === 'signup') {
        const data = await signUpWithEmail(authEmail, authPassword, authUsername);
        if (data?.user && !data?.session) {
          showToast('Check your email to confirm, then sign in with your username');
          setAuthMode('signin');
          setAuthPassword('');
          setAuthConfirmPassword('');
        } else {
          showToast('Account created');
        }
      } else {
        await signInWithUsername(authUsername, authPassword);
      }
    } catch (err) {
      showToast(err.message || 'Authentication failed');
    } finally {
      setAuthSubmitting(false);
    }
  };

  const handleGoogleSignOut = async () => {
    await signOutUser();
    showToast('Signed out');
  };

  const getLocationPin = () => getNativeLocation();

  const shouldRequireBiometric = biometricLockEnabled && biometricInfo.available;

  const verifyBiometricForAction = async (actionTitle, description) => {
    if (!shouldRequireBiometric) {
      return { ok: true, method: null };
    }
    setVerifyingBiometric(true);
    try {
      const result = await authenticateBiometric({
        title: actionTitle,
        subtitle: 'Attendance & Work Log',
        description,
        reason: description,
        userId: user?.id || 'local-user',
        userName: user?.user_metadata?.full_name || user?.email || 'Attendance User',
      });
      if (result.verified) {
        triggerHaptic('success');
        biometricAuthStampRef.current = {
          verifiedAt: Date.now(),
          method: result.method || biometricInfo.label,
        };
        return { ok: true, method: result.method || biometricInfo.label };
      }
      if (result.unavailable && !isNativePlatform()) {
        // Embedded web preview without WebAuthn permission: inform user honestly without deadlocking preview
        showToast(result.error || 'Biometrics available on mobile app');
        return { ok: true, method: null };
      }
      triggerHaptic('error');
      showToast(result.error || 'Biometric verification required');
      return { ok: false, method: null };
    } finally {
      setVerifyingBiometric(false);
    }
  };

  const handleRequestCheckIn = async () => {
    if (locating || verifyingBiometric) return;
    const verification = await verifyBiometricForAction(
      'Verify to Check In',
      `Authenticate with ${biometricInfo.label} to access attendance check-in.`
    );
    if (!verification.ok) return;
    setShowCheckInSheet(true);
  };

  const handleToggleBiometricLock = async () => {
    if (!biometricInfo.available) {
      showToast(
        isNativePlatform()
          ? 'Enroll Face ID or Fingerprint in device settings first'
          : 'Works with Face ID / Fingerprint on iOS & Android app or supported devices'
      );
      return;
    }

    if (biometricLockEnabled) {
      // Require biometric verification before disabling check-in protection
      const res = await verifyBiometricForAction(
        'Disable Biometric Lock',
        `Verify with ${biometricInfo.label} to turn off check-in protection.`
      );
      if (!res.ok) return;
      setBiometricLockEnabled(false);
      localStorage.setItem('attendance_biometric_lock', 'off');
      showToast('Biometric check-in lock turned off');
    } else {
      setVerifyingBiometric(true);
      try {
        const res = await authenticateBiometric({
          title: 'Enable Biometric Lock',
          subtitle: 'Attendance & Work Log',
          description: `Confirm with ${biometricInfo.label} to protect attendance check-in.`,
          reason: `Confirm with ${biometricInfo.label} to enable check-in protection.`,
          userId: user?.id || 'local-user',
          userName: user?.user_metadata?.full_name || user?.email || 'Attendance User',
        });
        if (!res.verified) {
          triggerHaptic('error');
          showToast(res.error || 'Could not enable biometric lock');
          return;
        }
        setBiometricLockEnabled(true);
        localStorage.setItem('attendance_biometric_lock', 'on');
        triggerHaptic('success');
        showToast(`${res.method || biometricInfo.label} check-in lock enabled`);
      } finally {
        setVerifyingBiometric(false);
      }
    }
  };

  const handleTestBiometric = async () => {
    if (verifyingBiometric) return;
    setVerifyingBiometric(true);
    try {
      const res = await authenticateBiometric({
        title: 'Test Biometric Verification',
        subtitle: 'Attendance & Work Log',
        description: `Verify your identity with ${biometricInfo.label}.`,
        reason: `Test ${biometricInfo.label} verification for attendance check-in.`,
        userId: user?.id || 'local-user',
        userName: user?.user_metadata?.full_name || user?.email || 'Attendance User',
      });
      if (res.verified) {
        triggerHaptic('success');
        showToast(`${res.method || biometricInfo.label} verified`);
      } else {
        triggerHaptic('error');
        showToast(res.error || 'Verification failed');
      }
    } finally {
      setVerifyingBiometric(false);
    }
  };

  const handleManualSync = async () => {
    if (!isSupabaseConfigured) {
      showToast('Configure VITE_SUPABASE_URL & VITE_SUPABASE_ANON_KEY to sync');
      return;
    }
    if (!user?.id) {
      showToast('Sign in to sync with Supabase');
      return;
    }
    pendingSyncRef.current = true;
    const ok = await pushStateToSupabase(user, state);
    if (ok) {
      triggerHaptic('success');
      showToast('Synced with Supabase');
    } else {
      triggerHaptic('error');
      showToast('Sync failed — check connection');
    }
  };

  const handleCheckIn = async (statusCode) => {
    const current = state.entries[todayKey] || {};
    if (current.checkInTime) return;

    // Enforce fresh biometric verification (within last 45s) if biometric lock is enabled
    let verifiedMethod = null;
    if (shouldRequireBiometric) {
      const elapsedSinceVerify = Date.now() - biometricAuthStampRef.current.verifiedAt;
      if (elapsedSinceVerify <= 45000 && biometricAuthStampRef.current.method) {
        verifiedMethod = biometricAuthStampRef.current.method;
      } else {
        const verification = await verifyBiometricForAction(
          'Confirm Check-In',
          `Authenticate with ${biometricInfo.label} to complete your ${statusCode === 'OD' ? 'On Duty' : 'Present'} check-in.`
        );
        if (!verification.ok) return;
        verifiedMethod = verification.method;
      }
      // Consume verification stamp so each check-in requires its own verification
      biometricAuthStampRef.current = { verifiedAt: 0, method: '' };
    }

    setLocating(true);
    const nowTime = new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
    const pin = await getLocationPin();
    const autoComp = getAutoCompOffPatch(todayKey, statusCode, current);
    updateEntry(todayKey, {
      status: statusCode,
      sick: '',
      comp: autoComp ? autoComp.comp : '',
      paid: '',
      ...(autoComp ? { notes: autoComp.notes } : {}),
      checkInTime: nowTime,
      checkInLocation: pin,
      ...(verifiedMethod ? { biometricVerified: true, biometricMethod: verifiedMethod } : {}),
    });
    setLocating(false);
    triggerHaptic('success');
    if (autoComp) {
      showToast(`Checked in (${statusCode}) — +1.0 Comp-Off added`);
    } else if (verifiedMethod && pin) {
      showToast(`Checked in (${statusCode}) · ${verifiedMethod} & GPS`);
    } else {
      showToast(pin ? `Checked in (${statusCode}) with GPS pin` : `Checked in (${statusCode})`);
    }
  };

  const handleCheckOut = async () => {
    if (state.entries[todayKey]?.checkOutTime || locating || verifyingBiometric) return;
    if (shouldRequireBiometric) {
      const verification = await verifyBiometricForAction(
        'Confirm Check-Out',
        `Authenticate with ${biometricInfo.label} to end your workday.`
      );
      if (!verification.ok) return;
    }
    setLocating(true);
    const nowTime = new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
    const pin = await getLocationPin();
    updateEntry(todayKey, {
      checkOutTime: nowTime,
      checkOutLocation: pin,
    });
    setLocating(false);
    triggerHaptic('success');
    showToast(pin ? 'Checked out with GPS pin' : 'Checked out');
  };

  const handleInstall = async () => {
    if (!installPrompt) return;
    installPrompt.prompt();
    const { outcome } = await installPrompt.userChoice;
    if (outcome === 'accepted') {
      setInstallPrompt(null);
      triggerHaptic('success');
      showToast('App installed!');
    }
  };

  const handleExportCSV = async () => {
    const csv = exportMonthCSV(state.entries, year, month);
    const filename = `attendance-${year}-${String(month + 1).padStart(2, '0')}.csv`;
    const res = await exportTextFile({
      filename,
      content: csv,
      mimeType: 'text/csv;charset=utf-8;',
      title: `Attendance ${MONTH_NAMES_FULL[month]} ${year}`,
    });
    showToast(res.shared ? 'CSV ready to share' : 'CSV exported');
  };

  const handleBackupJSON = async () => {
    const filename = `attendance-backup-${todayKey}.json`;
    const res = await exportTextFile({
      filename,
      content: JSON.stringify(state, null, 2),
      mimeType: 'application/json',
      title: 'Attendance JSON Backup',
    });
    showToast(res.shared ? 'Backup ready to share' : 'Backup downloaded');
  };

  const handleRestoreJSON = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = (ev) => {
      try {
        const parsed = JSON.parse(ev.target.result);
        if (parsed && typeof parsed.entries === 'object') {
          setState({
            entries: parsed.entries || {},
            openingBalances: {
              sick: Number(parsed.openingBalances?.sick) || 0,
              comp: Number(parsed.openingBalances?.comp) || 0,
              paid: Number(parsed.openingBalances?.paid) || 0,
            },
          });
          showToast('Backup restored!');
          setShowSettings(false);
        } else {
          showToast('Invalid backup file');
        }
      } catch {
        showToast('Failed to parse backup');
      }
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const todayEntry = state.entries[todayKey] || {};
  const activeEditEntry = editingDay ? state.entries[editingDay.dateKey] || {} : {};
  const [showCheckInSheet, setShowCheckInSheet] = useState(false);
  const [historyFilter, setHistoryFilter] = useState('ALL');
  const [showProfileName, setShowProfileName] = useState(false);
  const [rangeStart, setRangeStart] = useState('');
  const [rangeEnd, setRangeEnd] = useState('');
  const [draftStatus, setDraftStatus] = useState('');
  const [draftNotes, setDraftNotes] = useState('');

  useEffect(() => {
    backStateRef.current = {
      showCheckInSheet,
      showMobileAppSheet,
      activeMoreModal,
      showSettings,
      isLeaveEntryOpen,
      editingDay,
      isDayEditorOpen,
      isCalendarOpen,
      selectedLeave,
      activeTab,
    };
  }, [
    showCheckInSheet,
    showMobileAppSheet,
    activeMoreModal,
    showSettings,
    isLeaveEntryOpen,
    editingDay,
    isDayEditorOpen,
    isCalendarOpen,
    selectedLeave,
    activeTab,
  ]);

  useEffect(() => {
    if (editingDay?.dateKey) {
      const existing = state.entries[editingDay.dateKey] || {};
      setRangeStart(editingDay.dateKey);
      setRangeEnd(editingDay.dateKey);
      setDraftStatus(existing.status || '');
      setDraftNotes(existing.notes || '');
    }
  }, [editingDay?.dateKey]);

  useEffect(() => {
    if (!showProfileName) return;
    const close = () => setShowProfileName(false);
    document.addEventListener('click', close);
    return () => document.removeEventListener('click', close);
  }, [showProfileName]);

  const greeting = 'Hello';
  const rawName = user?.user_metadata?.full_name || user?.email?.split('@')[0] || 'there';
  const firstName = rawName.split(' ')[0];
  const initials = rawName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('') || 'U';

  return (
    <div className="app-shell">
      {/* Top Header (only when signed in or Supabase not configured) */}
      {(!isSupabaseConfigured || user) && (
      <header className="app-header">
        <div className="header-top">
          <div className="header-greeting">
            <span className="header-kicker">
              {activeTab === 'balances'
                ? 'Available days'
                : activeTab === 'history'
                ? 'Your requests'
                : activeTab === 'more'
                ? 'Account'
                : today.toLocaleDateString('en-GB', { weekday: 'long', day: '2-digit', month: 'short' }).toUpperCase()}
            </span>
            <h1 className="header-title">
              {activeTab === 'balances'
                ? 'Leave balance'
                : activeTab === 'history'
                ? 'Leave history'
                : activeTab === 'more'
                ? 'Profile'
                : <>{greeting}, <span className="accent-name">{firstName}</span></>}
            </h1>
          </div>
          <div className="header-actions">
            <button
              className="theme-toggle-btn"
              onClick={() => setTheme((t) => (t === 'dark' ? 'light' : 'dark'))}
              aria-label="Toggle theme"
              title={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
            >
              {theme === 'dark' ? <Sun size={16} /> : <Moon size={16} />}
            </button>
            <PWAInstallButton onInstalled={() => showToast('App installed!')} />
            {isSupabaseConfigured && !user ? (
              <button
                className="icon-btn google-btn"
                onClick={() => document.getElementById('auth-email-input')?.focus()}
                title="Sign in with email"
              >
                <LogIn size={16} />
                <span>Sign in</span>
              </button>
            ) : activeTab === 'logs' ? (
              <div className="profile-anchor" onClick={(e) => e.stopPropagation()}>
                <button
                  className="avatar-badge"
                  onClick={() => setShowProfileName((v) => !v)}
                  title={rawName}
                  aria-label={rawName}
                >
                  {syncing ? (
                    <Cloud size={15} />
                  ) : user?.user_metadata?.avatar_url || user?.user_metadata?.picture ? (
                    <img
                      src={user.user_metadata.avatar_url || user.user_metadata.picture}
                      alt={rawName}
                      referrerPolicy="no-referrer"
                      style={{ width: '100%', height: '100%', borderRadius: 'inherit', objectFit: 'cover' }}
                    />
                  ) : (
                    initials
                  )}
                </button>
                {showProfileName && (
                  <div className="profile-popover" onClick={() => setShowProfileName(false)}>
                    {rawName}
                  </div>
                )}
              </div>
            ) : null}
          </div>
        </div>

        {showMenu && (
          <div className="nav-drawer">
            {(!isSupabaseConfigured || user) && (
              <>
                <button
                  className="drawer-item"
                  onClick={() => { handleExportCSV(); setShowMenu(false); }}
                >
                  <Download size={16} /> Export Month CSV
                </button>
                <button
                  className="drawer-item"
                  onClick={() => { setShowSettings(true); setShowMenu(false); }}
                >
                  <Settings size={16} /> Settings &amp; Public Holidays
                </button>
              </>
            )}
            {installPrompt && (
              <button
                className="drawer-item"
                onClick={() => { handleInstall(); setShowMenu(false); }}
              >
                <Smartphone size={16} /> Install App
              </button>
            )}
            <button className="more-item-card" onClick={() => setActiveMoreModal('theme')}>
              <div className="more-icon-box">
                <Settings size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Theme color</div>
                <div className="more-item-sub">Pick your accent hue</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            {isSupabaseConfigured && user && (
              <button
                className="drawer-item logout-btn"
                onClick={() => { handleGoogleSignOut(); setShowMenu(false); }}
              >
                <LogOut size={16} /> Logout
              </button>
            )}
          </div>
        )}
      </header>
      )}

      {isSupabaseConfigured && !user ? (
        <main className="main-content auth-screen">
          <div className="auth-gate-card">
            <div className="auth-hero">
              <div className="auth-logo-ring">
                <img src="/pwa-icon.png" alt="Attendance & Work Log" width="56" height="56" className="auth-pwa-logo" />
              </div>
              <h1>
                Attendance &amp;
                <br />
                Work Log
              </h1>
              <p className="auth-subtitle">
                {authLoading
                  ? 'Checking your session...'
                  : 'Your check-ins, leave and work notes, all in one place.'}
              </p>

              {!authLoading && (
                <ul className="auth-features">
                  <li>
                    <span className="auth-step-badge">1</span>
                    <span>One-tap daily check-in</span>
                  </li>
                  <li>
                    <span className="auth-step-badge">2</span>
                    <span>Live leave balances</span>
                  </li>
                  <li>
                    <span className="auth-step-badge">3</span>
                    <span>Work notes synced to cloud</span>
                  </li>
                </ul>
              )}
            </div>

            {!authLoading && (
              <div className="auth-footer">
                <form className="email-auth-form" onSubmit={handleEmailAuthSubmit}>
                  <input
                    id="auth-email-input"
                    type="text"
                    className="auth-input"
                    placeholder="Username"
                    value={authUsername}
                    onChange={(e) => setAuthUsername(e.target.value)}
                    autoComplete="username"
                    required
                  />
                  {authMode === 'signup' && (
                    <input
                      type="email"
                      className="auth-input"
                      placeholder="Email address"
                      value={authEmail}
                      onChange={(e) => setAuthEmail(e.target.value)}
                      autoComplete="email"
                      required
                    />
                  )}
                  <div className="auth-input-wrap">
                    <input
                      type={showMpin ? 'text' : 'password'}
                      inputMode="numeric"
                      maxLength={4}
                      pattern="\d{4}"
                      className="auth-input"
                      placeholder="4-digit MPIN"
                      value={authPassword}
                      onChange={(e) => setAuthPassword(e.target.value.replace(/\D/g, '').slice(0, 4))}
                      autoComplete={authMode === 'signup' ? 'new-password' : 'current-password'}
                      required
                    />
                    <button
                      type="button"
                      className="auth-eye-btn"
                      onClick={() => setShowMpin((v) => !v)}
                      aria-label={showMpin ? 'Hide MPIN' : 'Show MPIN'}
                      title={showMpin ? 'Hide MPIN' : 'Show MPIN'}
                    >
                      {showMpin ? <EyeOff size={18} /> : <Eye size={18} />}
                    </button>
                  </div>
                  {authMode === 'signup' && (
                    <div className="auth-input-wrap">
                      <input
                        type={showMpin ? 'text' : 'password'}
                        inputMode="numeric"
                        maxLength={4}
                        pattern="\d{4}"
                        className="auth-input"
                        placeholder="Confirm 4-digit MPIN"
                        value={authConfirmPassword}
                        onChange={(e) => setAuthConfirmPassword(e.target.value.replace(/\D/g, '').slice(0, 4))}
                        autoComplete="new-password"
                        required
                      />
                      <button
                        type="button"
                        className="auth-eye-btn"
                        onClick={() => setShowMpin((v) => !v)}
                        aria-label={showMpin ? 'Hide MPIN' : 'Show MPIN'}
                        title={showMpin ? 'Hide MPIN' : 'Show MPIN'}
                      >
                        {showMpin ? <EyeOff size={18} /> : <Eye size={18} />}
                      </button>
                    </div>
                  )}
                  <button
                    type="submit"
                    className="google-signin-btn"
                    disabled={authSubmitting}
                  >
                    <span>
                      {authSubmitting
                        ? 'Please wait...'
                        : authMode === 'signup'
                          ? 'Create account'
                          : 'Sign in'}
                    </span>
                  </button>
                </form>
                <button
                  type="button"
                  className="auth-toggle-btn"
                  onClick={() => {
                    setAuthMode((m) => (m === 'signin' ? 'signup' : 'signin'));
                    setAuthPassword('');
                    setAuthConfirmPassword('');
                  }}
                >
                  {authMode === 'signin'
                    ? "Don't have an account? Create one"
                    : 'Already have an account? Sign in'}
                </button>
              </div>
            )}
          </div>
        </main>
      ) : (
      <>
      {activeTab === 'logs' && (
      <main className="main-content logs-grid">
        {/* Workday Hero Card */}
        {(() => {
          const isCheckedIn = Boolean(todayEntry.checkInTime);
          const isCheckedOut = Boolean(todayEntry.checkOutTime);
          const startDate = isCheckedIn ? parseTimeToDate(todayEntry.checkInTime, todayKey) : null;
          const endDate = isCheckedOut
            ? parseTimeToDate(todayEntry.checkOutTime, todayKey)
            : new Date(nowMs);
          const elapsedMs = startDate && endDate ? Math.max(0, endDate.getTime() - startDate.getTime()) : 0;
          const shiftProgressPct = isCheckedIn ? Math.min(100, (elapsedMs / (8 * 3600 * 1000)) * 100) : 0;
          const liveClockStr = new Date(nowMs).toLocaleTimeString('en-US', {
            hour: '2-digit',
            minute: '2-digit',
          });
          const statusLabel = isCheckedOut
            ? `Checked out · ${todayEntry.status || 'P'}`
            : isCheckedIn
            ? `Checked in · ${todayEntry.status || 'P'}`
            : 'Not started';

          return (
            <section className="workday-hero-card">
              <div className="workday-hero-top">
                <div className="workday-label">
                  <span className="workday-icon-pill"><Briefcase size={15} /></span>
                  <span>Workday</span>
                </div>
                <span className={`workday-status-text ${isCheckedIn && !isCheckedOut ? 'active' : ''}`}>
                  {statusLabel}
                </span>
              </div>

              <div className="workday-primary-block">
                <div className="workday-time-display">
                  {isCheckedIn ? formatElapsed(elapsedMs) : liveClockStr}
                </div>
                <div className="workday-sub">
                  {isCheckedOut
                    ? `Shift completed · ${todayEntry.checkInTime} – ${todayEntry.checkOutTime}`
                    : isCheckedIn
                    ? (
                      <>
                        <span>Active shift</span>
                        {todayEntry.biometricMethod && <><span> · </span><span>{todayEntry.biometricMethod} verified</span></>}
                        {todayEntry.checkInLocation && <><span> · </span><span>GPS</span></>}
                      </>
                    )
                    : (
                      <>
                        <span>Ready when you are</span>
                        {shouldRequireBiometric && <><span> · </span><span>{biometricInfo.label} protected</span></>}
                      </>
                    )}
                </div>
                {isCheckedIn && (
                  <div className="workday-progress-track" aria-hidden="true">
                    <span style={{ width: `${shiftProgressPct}%` }} />
                  </div>
                )}
              </div>

              {isCheckedIn && (
                <div className="workday-shift-strip">
                  <div className="workday-shift-cell">
                    <span className="workday-shift-label">Check in</span>
                    <strong className="workday-shift-value">{todayEntry.checkInTime}</strong>
                  </div>
                  <div className="workday-shift-divider" aria-hidden="true" />
                  <div className="workday-shift-cell">
                    <span className="workday-shift-label">Check out</span>
                    <strong className="workday-shift-value">{todayEntry.checkOutTime || '--:--'}</strong>
                  </div>
                </div>
              )}

              {!isCheckedIn ? (
                <button
                  type="button"
                  className="workday-cta-btn"
                  onClick={handleRequestCheckIn}
                  disabled={locating || verifyingBiometric}
                >
                  <span className="workday-cta-icon">
                    {shouldRequireBiometric ? <Fingerprint size={19} /> : <LogIn size={18} />}
                  </span>
                  <span className="workday-cta-text">
                    <strong>
                      {verifyingBiometric
                        ? `Verifying ${biometricInfo.label}...`
                        : locating
                        ? 'Recording check-in...'
                        : 'Check in'}
                    </strong>
                    <small>
                      {shouldRequireBiometric
                        ? `${biometricInfo.label} verification required`
                        : 'Start your shift'}
                    </small>
                  </span>
                  <ChevronRight size={18} className="workday-cta-arrow" />
                </button>
              ) : !isCheckedOut ? (
                <button
                  type="button"
                  className="workday-cta-btn checkout"
                  onClick={handleCheckOut}
                  disabled={locating || verifyingBiometric}
                >
                  <span className="workday-cta-icon">
                    {shouldRequireBiometric ? <Fingerprint size={19} /> : <LogOut size={18} />}
                  </span>
                  <span className="workday-cta-text">
                    <strong>
                      {verifyingBiometric
                        ? `Verifying ${biometricInfo.label}...`
                        : locating
                        ? 'Recording check-out...'
                        : 'Check out'}
                    </strong>
                    <small>
                      {shouldRequireBiometric
                        ? `Verify with ${biometricInfo.label} to end shift`
                        : 'End your shift'}
                    </small>
                  </span>
                  <ChevronRight size={18} className="workday-cta-arrow" />
                </button>
              ) : (
                <div className="workday-complete-banner">
                  <CheckCircle2 size={16} />
                  <span>Today&apos;s attendance is logged</span>
                </div>
              )}
            </section>
          );
        })()}

        {/* Horizontal Date Strip */}
        <HorizontalDatePicker
          selectedDateKey={selectedDate}
          todayKey={todayKey}
          entries={state.entries}
          onSelectDate={(key) => {
            setSelectedDate(key);
            setReturnToCalendar(false);
            setIsDayEditorOpen(true);
          }}
          onOpenCalendar={() => setIsCalendarOpen(true)}
        />

        {/* Snapshot Cards */}
        <section className="snapshot-section">
          <div className="snapshot-header">
            <div>
              <div className="hdp-kicker">YOUR SNAPSHOT</div>
              <div className="hdp-title">Looking good</div>
            </div>
            <span className={`snapshot-trend ${weeklyWork.trend < 0 ? 'negative' : ''}`}>
              {weeklyWork.trend >= 0 ? '+' : ''}{formatNum(weeklyWork.trend)}%
            </span>
          </div>
          <div className="snapshot-grid">
            <div className="snapshot-card">
              <div className="snapshot-icon"><Clock size={16} /></div>
              <div className="snapshot-label">Hours this week</div>
              <div className="snapshot-value">{formatNum(weeklyWork.hours)}<small>h</small></div>
              <div className="snapshot-progress" aria-label={`${weeklyWork.progress.toFixed(0)}% of weekly goal`}>
                <span style={{ width: `${weeklyWork.progress}%` }} />
              </div>
              <div className="snapshot-footnote">{formatNum(weeklyWork.remaining)}h left to goal</div>
            </div>
            <div className="snapshot-card">
              <div className="snapshot-icon"><Calendar size={16} /></div>
              <div className="snapshot-label">Days available</div>
              <div className="snapshot-value">
                {formatNum(Number(tillDateTotals.paid || 0) + Number(tillDateTotals.sick || 0) + Number(tillDateTotals.comp || 0))} <small>days</small>
              </div>
              <button
                type="button"
                className="snapshot-link"
                onClick={() => setActiveTab('balances')}
              >
                View balance <ChevronRight size={14} />
              </button>
            </div>
          </div>
        </section>

        <CalendarView
          isOpen={isCalendarOpen}
          onClose={() => setIsCalendarOpen(false)}
          selectedDateKey={selectedDate}
          todayKey={todayKey}
          entries={state.entries}
          onSelectDate={(key) => {
            setSelectedDate(key);
            setReturnToCalendar(true);
            setIsCalendarOpen(false);
            setIsDayEditorOpen(true);
          }}
        />

        <DayEditor
          isOpen={isDayEditorOpen}
          dateKey={selectedDate}
          savedEntry={state.entries[selectedDate]}
          publicHolidays={publicHolidays}
          onSave={(key, patch) => {
            const rawDefaults = patch.status ? (STATUS_MAP[patch.status]?.defaults || {}) : { sick: '', comp: '', paid: '' };
            const defaults = patch.duration === 'half-day'
              ? {
                  ...rawDefaults,
                  ...(typeof rawDefaults.sick === 'number' ? { sick: rawDefaults.sick * 0.5 } : {}),
                  ...(typeof rawDefaults.paid === 'number' ? { paid: rawDefaults.paid * 0.5 } : {}),
                  ...(typeof rawDefaults.comp === 'number' ? { comp: rawDefaults.comp * 0.5 } : {}),
                }
              : rawDefaults;
            const autoComp = patch.status ? getAutoCompOffPatch(key, patch.status, state.entries[key]) : null;
            updateEntry(key, {
              ...defaults,
              ...patch,
              ...(autoComp ? { comp: autoComp.comp, notes: patch.notes || autoComp.notes } : {}),
            });
            setIsDayEditorOpen(false);
            if (returnToCalendar) {
              setIsCalendarOpen(true);
              setReturnToCalendar(false);
            }
          }}
          onClear={(key) => {
            updateEntry(key, {
              status: '',
              sick: '',
              comp: '',
              paid: '',
              notes: '',
              duration: undefined,
              half: undefined,
              leaveReason: undefined,
              attachmentName: undefined,
              checkInTime: undefined,
              checkOutTime: undefined,
              checkInLocation: undefined,
              checkOutLocation: undefined,
            });
            setIsDayEditorOpen(false);
            if (returnToCalendar) {
              setIsCalendarOpen(true);
              setReturnToCalendar(false);
            }
          }}
          onClose={() => {
            setIsDayEditorOpen(false);
            if (returnToCalendar) {
              setIsCalendarOpen(true);
              setReturnToCalendar(false);
            }
          }}
        />

        {/* Project / Work Logs (only dates with notes) */}
        {(() => {
          const noteDays = days.filter((d) => (state.entries[d.dateKey]?.notes || '').trim());
          if (noteDays.length === 0) return null;
          return (
            <section className="project-logs-card">
              <div className="summary-label">PROJECT / WORK LOGS ({MONTH_NAMES_FULL[month].slice(0, 3).toUpperCase()})</div>
              <div className="tx-list">
                {noteDays.map((d) => {
                  const entry = state.entries[d.dateKey];
                  const statusObj = entry.status ? STATUS_MAP[entry.status] : null;
                  return (
                    <button
                      key={d.dateKey}
                      className="tx-item project-log-item"
                      onClick={() => setEditingDay(d)}
                    >
                      <div>
                        <div className="tx-date">{d.formattedDate}</div>
                        <div className="tx-note">{entry.notes}</div>
                      </div>
                      {statusObj && (
                        <span
                          className="status-badge"
                          style={{ backgroundColor: statusObj.color, color: statusObj.textColor }}
                        >
                          {statusObj.code}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </section>
          );
        })()}
      </main>
      )}

      {activeTab === 'balances' && (
        <main className="main-content">
          {!selectedLeave ? (
            <div className="balance-view">
              {Object.entries(leaveStats).map(([key, item]) =>
                typeof item.available === 'number' && item.available < 0 ? (
                  <div key={`warn-${key}`} className="balance-warning">
                    <span className="balance-warning-icon">!</span>
                    <span>
                      {item.title} are at {formatNum(item.available)}. Booked without an earned balance.
                    </span>
                  </div>
                ) : null
              )}
              {/* Breakdown header removed */}
              <div className="balance-rows">
                {Object.entries(leaveStats).map(([key, item]) => {
                  const isNumeric = typeof item.available === 'number';
                  const isUnlimited = !isNumeric;
                  const displayVal = isNumeric
                    ? Number.isInteger(item.available)
                      ? item.available
                      : formatNum(item.available)
                    : '∞';
                  const codeMap = {
                    comp: 'CO',
                    paid: 'PL',
                    sick: 'SL',
                    unpaid: 'A',
                  };
                  const subText = isUnlimited
                    ? 'No limit'
                    : item.available <= 0
                    ? 'No days available'
                    : `${displayVal} days remaining`;

                  return (
                    <button
                      key={key}
                      type="button"
                      className="balance-row-card"
                      onClick={() => setSelectedLeave(key)}
                    >
                      <span className="balance-code-badge">{codeMap[key] || key.slice(0, 2).toUpperCase()}</span>
                      <div className="balance-row-info">
                        <div className="balance-row-title">{item.title}</div>
                        <div className="balance-row-sub">{subText}</div>
                      </div>
                      <div className="balance-row-right">
                        <div className="balance-row-metric">
                          <strong>{displayVal}</strong>
                          {!isUnlimited && <span>days</span>}
                        </div>
                        <ChevronRight size={16} className="balance-row-chevron" />
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>
          ) : (() => {
            const detail = leaveStats[selectedLeave];
            const isNumeric = typeof detail.available === 'number';
            const isNegative = isNumeric && detail.available < 0;
            const availNum = isNumeric ? Math.max(0, detail.available) : 12;
            const totalRef = typeof detail.quota === 'number' && detail.quota > 0
              ? detail.quota
              : Math.max(availNum + detail.consumed, 1);
            const pct = Math.min(100, Math.round((availNum / totalRef) * 100));
            const r = 62;
            const circ = 2 * Math.PI * r;
            const dash = (pct / 100) * circ;
            const ringColor = isNegative ? '#f87171' : isNumeric ? '#4ade80' : '#b4a7f5';
            const displayAvail = isNumeric
              ? Number.isInteger(detail.available)
                ? detail.available
                : formatNum(detail.available)
              : '∞';

            return (
              <div className="leave-detail-view">
                <div className="leave-detail-topbar">
                  <button
                    className="leave-back-circle"
                    onClick={() => setSelectedLeave(null)}
                    aria-label="Back to leave balance"
                  >
                    <ChevronLeft size={18} />
                  </button>
                  <h2 className="leave-detail-heading">{detail.title}</h2>
                  <button
                    type="button"
                    className="entry-leave-btn"
                    onClick={() => setIsLeaveEntryOpen(true)}
                  >
                    + Entry Leave
                  </button>
                </div>

                <LeaveEntryModal
                  isOpen={isLeaveEntryOpen}
                  leaveTitle={detail.title}
                  todayKey={todayKey}
                  onClose={() => setIsLeaveEntryOpen(false)}
                  onApply={(dates, reason) => {
                    const codeMap = { sick: 'SL', paid: 'PL', comp: 'CO', lop: 'A', woh: 'WOH', od: 'OD' };
                    const statusCode = codeMap[selectedLeave] || 'SL';
                    const defaults = STATUS_MAP[statusCode]?.defaults || {};
                    dates.forEach((dateKey) => {
                      updateEntry(dateKey, {
                        ...defaults,
                        status: statusCode,
                        duration: 'full-day',
                        leaveReason: reason,
                      });
                    });
                  }}
                />

                <div className="leave-detail-card">
                  <div className="donut-wrap">
                    <svg width="160" height="160" viewBox="0 0 160 160">
                      <circle cx="80" cy="80" r={r} fill="none" stroke="#25273d" strokeWidth="12" />
                      <circle
                        cx="80"
                        cy="80"
                        r={r}
                        fill="none"
                        stroke={ringColor}
                        strokeWidth="12"
                        strokeDasharray={`${dash} ${circ}`}
                        strokeLinecap="round"
                        transform="rotate(-90 80 80)"
                      />
                      <text x="80" y="78" textAnchor="middle" fill={ringColor} fontSize="32" fontWeight="800">
                        {displayAvail}
                      </text>
                      <text x="80" y="100" textAnchor="middle" fill="#9499ad" fontSize="13">
                        days available
                      </text>
                    </svg>
                  </div>

                  <div className="leave-stat-boxes">
                    <div className="leave-stat-box">
                      <strong>{detail.consumed}</strong>
                      <span>Used</span>
                    </div>
                    <div className="leave-stat-box">
                      <strong style={{ color: ringColor }}>{displayAvail}</strong>
                      <span>Remaining</span>
                    </div>
                    <div className="leave-stat-box">
                      <strong>{detail.quota}</strong>
                      <span>Yearly quota</span>
                    </div>
                  </div>
                </div>

                <div className="leave-activity-section">
                  <h3 className="leave-activity-title">Activity</h3>
                  {detail.txs.length === 0 ? (
                    <div className="leave-activity-empty">
                      <div className="leave-activity-empty-title">
                        No {detail.title.toLowerCase()} taken
                      </div>
                      <div className="leave-activity-empty-sub">
                        Days you take will show up here.
                      </div>
                    </div>
                  ) : (
                    <div className="history-list">
                      {detail.txs.map((tx, idx) => {
                        const d = new Date(`${tx.dateKey}T00:00:00`);
                        const dayNum = d.getDate();
                        const weekday = d.toLocaleDateString('en-US', { weekday: 'short' }).toUpperCase();
                        const monthYear = d.toLocaleDateString('en-GB', { month: 'short', year: 'numeric' });
                        return (
                          <div key={`${tx.dateKey}-${idx}`} className="history-card">
                            <div className="history-date-box">
                              <span className="history-day">{dayNum}</span>
                              <span className="history-weekday">{weekday}</span>
                            </div>
                            <div className="history-info">
                              <div className="history-title">{tx.notes || detail.title}</div>
                              <div className="history-sub">{monthYear}</div>
                            </div>
                            <span className={`history-delta ${tx.delta >= 0 ? 'positive' : 'negative'}`}>
                              {tx.delta >= 0 ? `+${formatNum(tx.delta)}` : formatNum(tx.delta)}
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              </div>
            );
          })()}
        </main>
      )}

      {activeTab === 'history' && (() => {
        const filteredHistory = leaveHistory.filter(([, entry]) => {
          if (historyFilter === 'ALL') return true;
          if (historyFilter === 'CO') return entry.status === 'CO' || entry.status === 'WOH';
          return entry.status === historyFilter;
        });

        return (
          <main className="main-content">
            <div className="history-filters">
              {[
                { id: 'ALL', label: 'All' },
                { id: 'CO', label: 'Comp Off' },
                { id: 'PL', label: 'Paid' },
                { id: 'SL', label: 'Sick' },
                { id: 'A', label: 'UnPaid' },
              ].map((f) => (
                <button
                  key={f.id}
                  className={`history-pill ${historyFilter === f.id ? 'active' : ''}`}
                  onClick={() => setHistoryFilter(f.id)}
                >
                  {f.label}
                </button>
              ))}
            </div>

            <div className="history-list">
              {filteredHistory.length === 0 ? (
                <div className="leave-detail-card">
                  <div className="notes-placeholder">No leave or comp-off history yet.</div>
                </div>
              ) : (
                filteredHistory.map(([dateKey, entry]) => {
                  const d = new Date(`${dateKey}T00:00:00`);
                  const dayNum = d.getDate();
                  const weekday = d.toLocaleDateString('en-US', { weekday: 'short' }).toUpperCase();
                  const monthYear = d.toLocaleDateString('en-GB', { month: 'short', year: 'numeric' });
                  const isEarned = entry.status === 'WOH';
                  const deltaText = isEarned ? '+1.0' : '-1.0';

                  return (
                    <div key={dateKey} className="history-card">
                      <div className="history-date-box">
                        <span className="history-day">{dayNum}</span>
                        <span className="history-weekday">{weekday}</span>
                      </div>
                      <div className="history-info">
                        <div className="history-title">
                          {STATUS_MAP[entry.status]?.label || entry.status}
                        </div>
                        <div className="history-sub">{monthYear}</div>
                      </div>
                      <span className={`history-delta ${isEarned ? 'positive' : 'negative'}`}>
                        {deltaText}
                      </span>
                    </div>
                  );
                })
              )}
            </div>
          </main>
        );
      })()}

      {activeTab === 'more' && (
        <main className="main-content">
          <div className="more-list">
            <div className="more-profile-card">
              <div className="more-avatar">
                {user?.user_metadata?.avatar_url || user?.user_metadata?.picture ? (
                  <img
                    src={user.user_metadata.avatar_url || user.user_metadata.picture}
                    alt={rawName}
                    referrerPolicy="no-referrer"
                    style={{ width: '100%', height: '100%', borderRadius: 'inherit', objectFit: 'cover' }}
                  />
                ) : (
                  initials
                )}
              </div>
              <div className="more-item-text">
                <div className="more-name">{rawName}</div>
                <div className="more-sub">
                  {user ? 'Signed in with email' : 'Local session'}
                </div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </div>

            <div className="more-section-header">
              <span className="hdp-kicker">WORKSPACE</span>
            </div>

            <button className="more-item-card" onClick={() => setActiveMoreModal('logger')}>
              <div className="more-icon-box">
                <Calendar size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Logger</div>
                <div className="more-item-sub">All attendance, leaves &amp; reasons</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setActiveMoreModal('balances')}>
              <div className="more-icon-box">
                <Settings size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Opening balances</div>
                <div className="more-item-sub">Sick, Comp &amp; Paid till-date</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setActiveMoreModal('rules')}>
              <div className="more-icon-box">
                <Settings size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Leave rules</div>
                <div className="more-item-sub">Quotas, accrual &amp; comp-off</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setActiveMoreModal('holidays')}>
              <div className="more-icon-box">
                <Calendar size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Public holidays</div>
                <div className="more-item-sub">Add or remove holidays</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setActiveMoreModal('backup')}>
              <div className="more-icon-box">
                <Download size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Data backup &amp; export</div>
                <div className="more-item-sub">CSV export, JSON backup &amp; restore</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setActiveMoreModal('biometric')}>
              <div className="more-icon-box">
                <Fingerprint size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Biometric Check-in Lock</div>
                <div className="more-item-sub">
                  {shouldRequireBiometric
                    ? `${biometricInfo.label} active for check-in`
                    : biometricInfo.available
                    ? 'Turned off · Tap to enable'
                    : 'Face ID / Fingerprint on mobile app'}
                </div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={handleManualSync}>
              <div className="more-icon-box">
                {syncing ? <RefreshCw size={18} className="spin-icon" /> : <Cloud size={18} />}
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Supabase Cloud Sync</div>
                <div className="more-item-sub">
                  {!isSupabaseConfigured
                    ? 'Local storage only · Set Supabase env keys'
                    : !user
                    ? 'Sign in to enable cloud sync'
                    : syncStatus === 'syncing' || syncStatus === 'loading'
                    ? 'Syncing with Supabase...'
                    : syncStatus === 'offline'
                    ? 'Offline · Will sync when reconnected'
                    : syncStatus === 'error'
                    ? 'Sync paused · Tap to retry'
                    : lastSyncedAt
                    ? `Synced · ${new Date(lastSyncedAt).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })}`
                    : 'Connected to Supabase'}
                </div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setShowMobileAppSheet(true)}>
              <div className="more-icon-box">
                <Smartphone size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Android &amp; iOS App</div>
                <div className="more-item-sub">
                  {isNativePlatform()
                    ? `Running natively on ${getPlatform() === 'ios' ? 'iOS' : 'Android'}`
                    : 'Install on phone or build native app'}
                </div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            <button className="more-item-card" onClick={() => setActiveMoreModal('theme')}>
              <div className="more-icon-box">
                <Settings size={18} />
              </div>
              <div className="more-item-text">
                <div className="more-item-title">Theme color</div>
                <div className="more-item-sub">Pick your accent hue</div>
              </div>
              <ChevronRight size={18} className="more-chevron" />
            </button>

            {isSupabaseConfigured && user && (
              <button className="more-item-card logout" onClick={handleGoogleSignOut}>
                <div className="more-icon-box danger">
                  <LogOut size={18} />
                </div>
                <div className="more-item-text">
                  <div className="more-item-title danger">Log out</div>
                  <div className="more-item-sub">Sign out of this device</div>
                </div>
                <ChevronRight size={18} className="more-chevron" />
              </button>
            )}
          </div>
        </main>
      )}
      </>
      )}

      {/* Day Editor Modal / Bottom Sheet */}
      {editingDay && (
        <div className="modal-backdrop" onClick={() => setEditingDay(null)}>
          <div className="bottom-sheet day-editor-sheet" onClick={(e) => e.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <div>
                <h3>{editingDay.formattedDate}</h3>
                <span className="sheet-day">Edit this day</span>
              </div>
              <button className="leave-back-circle" onClick={() => setEditingDay(null)} aria-label="Close">
                <X size={18} />
              </button>
            </div>

            <div className="sheet-section">
              <label>Status</label>
              <div className="status-grid">
                {['P', 'SL', 'OD', 'PL', 'WOH', 'CO', 'A', 'W-OFF']
                  .map((code) => STATUS_MAP[code])
                  .filter(Boolean)
                  .map((opt) => {
                  const active = draftStatus === opt.code;
                  return (
                    <button
                      key={opt.code}
                      className={`status-option ${active ? 'active' : ''}`}
                      onClick={() => {
                        haptic(10);
                        setDraftStatus((prev) => (prev === opt.code ? '' : opt.code));
                      }}
                    >
                      <span className="status-dot" style={{ backgroundColor: opt.color }} />
                      <strong>{opt.code}</strong>
                      <span className="status-opt-label">{opt.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>

            {['CO', 'PL', 'OD', 'A'].includes(draftStatus) && (
              <div className="sheet-section">
                <label>Date range</label>
                <div className="range-inputs">
                  <div className="range-field">
                    <span>Start date</span>
                    <input
                      type="date"
                      value={rangeStart}
                      onChange={(e) => setRangeStart(e.target.value)}
                    />
                  </div>
                  <div className="range-field">
                    <span>End date</span>
                    <input
                      type="date"
                      value={rangeEnd}
                      min={rangeStart}
                      onChange={(e) => setRangeEnd(e.target.value)}
                    />
                  </div>
                </div>
              </div>
            )}

            <div className="sheet-section">
              <label>Work note</label>
              <textarea
                className="work-note-textarea"
                rows={4}
                placeholder="Why you came in, or work done"
                value={draftNotes}
                onChange={(e) => setDraftNotes(e.target.value)}
              />
            </div>

            <div className="sheet-footer-actions">
              <button
                className="clear-day-btn"
                onClick={() => {
                  haptic(15);
                  updateEntry(editingDay.dateKey, { status: '', sick: '', comp: '', paid: '', notes: '' });
                  setEditingDay(null);
                }}
              >
                Clear day
              </button>
              <button
                className="save-day-btn"
                onClick={() => {
                  const st = draftStatus;
                  const note = draftNotes.trim();
                  if (!st) {
                    updateEntry(editingDay.dateKey, { status: '', sick: '', comp: '', paid: '', notes: note });
                    setEditingDay(null);
                    return;
                  }
                  haptic([15, 30, 15]);
                  if (['CO', 'PL', 'OD', 'A'].includes(st) && rangeStart && rangeEnd && rangeEnd >= rangeStart) {
                    const cur = new Date(`${rangeStart}T00:00:00`);
                    const end = new Date(`${rangeEnd}T00:00:00`);
                    while (cur <= end) {
                      const dk = toDateKey(cur.getFullYear(), cur.getMonth(), cur.getDate());
                      if (state.entries[dk]?.status !== st) {
                        applyStatus(dk, st);
                      }
                      updateEntry(dk, { notes: note });
                      cur.setDate(cur.getDate() + 1);
                    }
                  } else {
                    if (state.entries[editingDay.dateKey]?.status !== st) {
                      applyStatus(editingDay.dateKey, st);
                    }
                    updateEntry(editingDay.dateKey, { notes: note });
                  }
                  setEditingDay(null);
                }}
              >
                Save
              </button>
            </div>
          </div>
        </div>
      )}


      {/* Individual More Section Modal */}
      {activeMoreModal && (
        <div className="modal-backdrop" onClick={() => setActiveMoreModal(null)}>
          <div className={`bottom-sheet ${activeMoreModal === 'logger' ? 'logger-sheet' : ''}`} onClick={(e) => e.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <div>
                <h3>
                  {activeMoreModal === 'balances' && 'Opening Balances'}
                  {activeMoreModal === 'rules' && 'Leave Rules'}
                  {activeMoreModal === 'holidays' && 'Public Holidays'}
                  {activeMoreModal === 'backup' && 'Data Backup & Export'}
                  {activeMoreModal === 'theme' && 'Theme Color'}
                  {activeMoreModal === 'logger' && 'Logger'}
                  {activeMoreModal === 'biometric' && 'Biometric Security'}
                </h3>
                {activeMoreModal === 'theme' && (
                  <span className="sheet-day">Pick your accent hue</span>
                )}
                {activeMoreModal === 'biometric' && (
                  <span className="sheet-day">Face ID &amp; Fingerprint protection</span>
                )}
              </div>
              <button type="button" className="icon-btn" onClick={() => setActiveMoreModal(null)} aria-label="Close">
                <X size={18} />
              </button>
            </div>

            {activeMoreModal === 'biometric' && (
              <div className="sheet-section biometric-settings-body">
                <div className="biometric-toggle-row">
                  <div className="biometric-toggle-copy">
                    <div className="biometric-toggle-title">
                      <ShieldCheck size={16} />
                      <span>Protect Check-In &amp; Check-Out</span>
                    </div>
                    <p className="biometric-toggle-sub">
                      {biometricInfo.available
                        ? `Requires ${biometricInfo.label} before opening check-in or ending your shift.`
                        : 'Hardware biometric sensor not detected in this browser. Enabled automatically on iOS & Android apps.'}
                    </p>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={shouldRequireBiometric}
                    aria-label="Toggle biometric check-in lock"
                    className={`biometric-switch ${shouldRequireBiometric ? 'on' : ''}`}
                    onClick={handleToggleBiometricLock}
                    disabled={verifyingBiometric}
                  >
                    <span className="biometric-switch-thumb" />
                  </button>
                </div>

                <div className="biometric-meta-row">
                  <span>Detected sensor</span>
                  <strong>
                    {biometricInfo.available
                      ? `${biometricInfo.label}${biometricInfo.native ? ' (Native)' : ' (WebAuthn)'}`
                      : 'Unavailable in current browser'}
                  </strong>
                </div>

                <button
                  type="button"
                  className="action-btn biometric-test-btn"
                  onClick={handleTestBiometric}
                  disabled={verifyingBiometric || !biometricInfo.available}
                >
                  <Fingerprint size={17} />
                  <span>
                    {verifyingBiometric
                      ? 'Verifying...'
                      : biometricInfo.available
                      ? `Test ${biometricInfo.label}`
                      : 'Biometrics unavailable on this browser'}
                  </span>
                </button>
              </div>
            )}

            {activeMoreModal === 'theme' && (
              <div className="accent-swatches" style={{ padding: '4px 4px 16px', flexDirection: 'column', alignItems: 'stretch', gap: 12 }}>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                  <button
                    type="button"
                    className={`history-pill ${accentColor === 'default' ? 'active' : ''}`}
                    onClick={() => setAccentColor('default')}
                  >
                    Default
                  </button>
                  <span style={{ fontSize: 12, fontWeight: 600, color: 'var(--home-muted)' }}>
                    {accentColor === 'default' ? 'Original Green' : accentColor}
                  </span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="360"
                  aria-label="Choose accent hue"
                  onChange={(e) => setAccentColor(`hsl(${e.target.value}, 75%, 48%)`)}
                  style={{
                    width: '100%',
                    height: 14,
                    borderRadius: 999,
                    appearance: 'none',
                    WebkitAppearance: 'none',
                    background: 'linear-gradient(to right, #ef4444, #f59e0b, #84cc16, #10b981, #06b6d4, #3b82f6, #8b5cf6, #ec4899, #ef4444)',
                    cursor: 'pointer',
                  }}
                />
              </div>
            )}

            {activeMoreModal === 'logger' && (() => {
              const allLogs = Object.entries(state.entries || {})
                .filter(([, e]) => e && e.status)
                .sort(([a], [b]) => b.localeCompare(a));
              return (
                <div className="logger-list">
                  {allLogs.length === 0 ? (
                    <div className="leave-activity-empty">
                      <div className="leave-activity-empty-title">No logs yet</div>
                      <div className="leave-activity-empty-sub">Your attendance and leave entries will appear here.</div>
                    </div>
                  ) : (
                    allLogs.map(([dateKey, entry]) => {
                      const d = new Date(`${dateKey}T00:00:00`);
                      const dateLabel = d.toLocaleDateString('en-US', { day: '2-digit', month: 'short', year: 'numeric', weekday: 'short' });
                      const statusInfo = STATUS_MAP[entry.status];
                      const reasonText = (entry.leaveReason || entry.notes || '').trim();
                      return (
                        <div key={dateKey} className="logger-item">
                          <div className="logger-item-top">
                            <span className="logger-date">{dateLabel}</span>
                            <span className="logger-badge" style={{ color: statusInfo?.textColor }}>
                              {statusInfo?.label || entry.status}
                              {entry.duration === 'half-day' ? ' · Half day' : ''}
                            </span>
                          </div>
                          {(entry.checkInTime || entry.checkOutTime) && (
                            <div className="logger-times">
                              In: {entry.checkInTime || '--:--'} · Out: {entry.checkOutTime || '--:--'}
                            </div>
                          )}
                          {reasonText && <div className="logger-reason">{reasonText}</div>}
                        </div>
                      );
                    })
                  )}
                </div>
              );
            })()}

            {activeMoreModal === 'balances' && (
              <div className="sheet-section">
                <label>Opening Balances (for Till Date totals)</label>
                <div className="num-inputs">
                  <div className="num-field">
                    <span>Sick</span>
                    <input
                      type="number"
                      step="0.5"
                      value={state.openingBalances.sick}
                      onChange={(e) =>
                        setState((prev) => ({
                          ...prev,
                          openingBalances: { ...prev.openingBalances, sick: Number(e.target.value) || 0 },
                        }))
                      }
                    />
                  </div>
                  <div className="num-field">
                    <span>Comp</span>
                    <input
                      type="number"
                      step="0.5"
                      value={state.openingBalances.comp}
                      onChange={(e) =>
                        setState((prev) => ({
                          ...prev,
                          openingBalances: { ...prev.openingBalances, comp: Number(e.target.value) || 0 },
                        }))
                      }
                    />
                  </div>
                  <div className="num-field">
                    <span>Paid</span>
                    <input
                      type="number"
                      step="0.5"
                      value={state.openingBalances.paid}
                      onChange={(e) =>
                        setState((prev) => ({
                          ...prev,
                          openingBalances: { ...prev.openingBalances, paid: Number(e.target.value) || 0 },
                        }))
                      }
                    />
                  </div>
                </div>
              </div>
            )}

            {activeMoreModal === 'rules' && (
              <div className="sheet-section">
                <div className="holiday-list" style={{ maxHeight: 'none', overflow: 'visible' }}>
                  <div className="holiday-item">
                    <span><strong>Paid Leave (PL)</strong> — 12/year, accrued quarterly (+3/quarter), -1 per day</span>
                  </div>
                  <div className="holiday-item">
                    <span><strong>Sick Leave (SL)</strong> — 12/year, accrued quarterly (+3/quarter), -1 per day</span>
                  </div>
                  <div className="holiday-item">
                    <span><strong>Comp Off (CO)</strong> — +1 only when marked <strong>WOH</strong> (Worked on Holiday), -1 when marked <strong>CO</strong></span>
                  </div>
                  <div className="holiday-item">
                    <span><strong>Unpaid Leave (A)</strong> — Unlimited, tracked without balance deduction</span>
                  </div>
                </div>
              </div>
            )}

            {activeMoreModal === 'holidays' && (
              <div className="sheet-section">
                {publicHolidays.length > 0 && (
                  <div className="holiday-list" style={{ marginBottom: 14 }}>
                    {publicHolidays.map(([dateKey, entry]) => (
                      <div key={dateKey} className="holiday-item">
                        <span><strong>{dateKey}</strong> — {entry.notes || 'Public Holiday'}</span>
                        <button
                          type="button"
                          className="icon-btn"
                          onClick={() => updateEntry(dateKey, { status: '', notes: '' })}
                          title="Remove holiday"
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
                <label>Add Public Holiday</label>
                <form className="holiday-form" onSubmit={handleAddHoliday}>
                  <input
                    type="date"
                    value={holidayDate}
                    onChange={(e) => setHolidayDate(e.target.value)}
                    required
                  />
                  <input
                    type="text"
                    placeholder="Holiday name (e.g. Diwali)"
                    value={holidayName}
                    onChange={(e) => setHolidayName(e.target.value)}
                  />
                  <button type="submit" className="done-btn">Add</button>
                </form>
              </div>
            )}

            {activeMoreModal === 'backup' && (
              <div className="sheet-section">
                <div className="backup-actions">
                  <button type="button" className="action-btn" onClick={handleExportCSV}>
                    <Download size={16} /> Export {MONTH_NAMES_FULL[month]} CSV
                  </button>
                  <button type="button" className="action-btn" onClick={handleBackupJSON}>
                    <Download size={16} /> Download Full JSON Backup
                  </button>
                  <label className="action-btn file-btn">
                    <Upload size={16} /> Restore from JSON Backup
                    <input type="file" accept="application/json" hidden onChange={handleRestoreJSON} />
                  </label>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Settings & Backup Modal */}
      {showSettings && (
        <div className="modal-backdrop" onClick={() => setShowSettings(false)}>
          <div className="bottom-sheet" onClick={(e) => e.stopPropagation()}>
            <div className="sheet-header">
              <h3>Settings &amp; Backup</h3>
              <button className="icon-btn" onClick={() => setShowSettings(false)}>
                <X size={20} />
              </button>
            </div>

            <div className="sheet-section">
              <label>Opening Balances (for Till Date totals)</label>
              <div className="num-inputs">
                <div className="num-field">
                  <span>Sick</span>
                  <input
                    type="number"
                    step="0.5"
                    value={state.openingBalances.sick}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        openingBalances: { ...prev.openingBalances, sick: Number(e.target.value) || 0 },
                      }))
                    }
                  />
                </div>
                <div className="num-field">
                  <span>Comp</span>
                  <input
                    type="number"
                    step="0.5"
                    value={state.openingBalances.comp}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        openingBalances: { ...prev.openingBalances, comp: Number(e.target.value) || 0 },
                      }))
                    }
                  />
                </div>
                <div className="num-field">
                  <span>Paid</span>
                  <input
                    type="number"
                    step="0.5"
                    value={state.openingBalances.paid}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        openingBalances: { ...prev.openingBalances, paid: Number(e.target.value) || 0 },
                      }))
                    }
                  />
                </div>
              </div>
            </div>

            <div className="sheet-section">
              <label>Leave Rules</label>
              <div className="holiday-list">
                <div className="holiday-item">
                  <span><strong>Paid Leave (PL)</strong> — 12/year, accrued quarterly (+3/quarter), -1 per day</span>
                </div>
                <div className="holiday-item">
                  <span><strong>Sick Leave (SL)</strong> — 12/year, accrued quarterly (+3/quarter), -1 per day</span>
                </div>
                <div className="holiday-item">
                  <span><strong>Comp Off (CO)</strong> — +1 only when marked <strong>WOH</strong> (Worked on Holiday), -1 when marked <strong>CO</strong></span>
                </div>
                <div className="holiday-item">
                  <span><strong>Unpaid Leave (A)</strong> — Unlimited, tracked without balance deduction</span>
                </div>
              </div>
            </div>

            <div className="sheet-section">
              <label>Add Public Holiday</label>
              <form className="holiday-form" onSubmit={handleAddHoliday}>
                <input
                  type="date"
                  value={holidayDate}
                  onChange={(e) => setHolidayDate(e.target.value)}
                  required
                />
                <input
                  type="text"
                  placeholder="Holiday name (e.g. Diwali)"
                  value={holidayName}
                  onChange={(e) => setHolidayName(e.target.value)}
                />
                <button type="submit" className="done-btn">Add</button>
              </form>
              {publicHolidays.length > 0 && (
                <div className="holiday-list">
                  {publicHolidays.map(([dateKey, entry]) => (
                    <div key={dateKey} className="holiday-item">
                      <span><strong>{dateKey}</strong> — {entry.notes || 'Public Holiday'}</span>
                      <button
                        type="button"
                        className="icon-btn"
                        onClick={() => updateEntry(dateKey, { status: '', notes: '' })}
                        title="Remove holiday"
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="sheet-section">
              <label>Data Backup &amp; Export</label>
              <div className="backup-actions">
                <button className="action-btn" onClick={handleExportCSV}>
                  <Download size={16} />
                  Export {MONTH_NAMES_FULL[month]} CSV
                </button>
                <button className="action-btn" onClick={handleBackupJSON}>
                  <Download size={16} />
                  Download Full JSON Backup
                </button>
                <button className="action-btn" onClick={() => fileInputRef.current?.click()}>
                  <Upload size={16} />
                  Restore from JSON Backup
                </button>
                <input
                  ref={fileInputRef}
                  type="file"
                  accept=".json"
                  style={{ display: 'none' }}
                  onChange={handleRestoreJSON}
                />
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Floating Bottom Navigation */}
      {(!isSupabaseConfigured || user) && (
        <nav className="bottom-nav" aria-label="Primary navigation">
          <button
            className={`bottom-nav-item ${activeTab === 'logs' ? 'active' : ''}`}
            onClick={() => { haptic(10); setActiveTab('logs'); setSelectedLeave(null); setShowMenu(false); }}
          >
            <Calendar size={18} />
            <span>Today</span>
          </button>
          <button
            className={`bottom-nav-item ${activeTab === 'balances' ? 'active' : ''}`}
            onClick={() => { haptic(10); setActiveTab('balances'); setSelectedLeave(null); setShowMenu(false); }}
          >
            <Clock size={18} />
            <span>Balance</span>
          </button>
          <button
            className={`bottom-nav-item ${activeTab === 'history' ? 'active' : ''}`}
            onClick={() => { haptic(10); setActiveTab('history'); setSelectedLeave(null); setShowMenu(false); }}
          >
            <AlignLeft size={18} />
            <span>History</span>
          </button>
          <button
            className={`bottom-nav-item ${activeTab === 'more' ? 'active' : ''}`}
            onClick={() => { haptic(10); setActiveTab('more'); setSelectedLeave(null); setShowMenu(false); }}
          >
            <MoreHorizontal size={18} />
            <span>Profile</span>
          </button>
        </nav>
      )}

      {/* Check-in Bottom Sheet */}
      {showCheckInSheet && (
        <div className="sheet-backdrop" onClick={() => setShowCheckInSheet(false)}>
          <div className="checkin-sheet" onClick={(e) => e.stopPropagation()}>
            <div className="sheet-handle" />
            <h2 className="sheet-title">Check in as</h2>
            <p className="sheet-subtitle">
              {today.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' })}
            </p>
            <div className="sheet-options">
              <button
                className="sheet-option primary"
                onClick={() => {
                  setShowCheckInSheet(false);
                  handleCheckIn('P');
                }}
              >
                <span className="sheet-option-title">Present</span>
                <span className="sheet-option-desc">Working from the office</span>
              </button>
              <button
                className="sheet-option"
                onClick={() => {
                  setShowCheckInSheet(false);
                  handleCheckIn('OD');
                }}
              >
                <span className="sheet-option-title">On Duty</span>
                <span className="sheet-option-desc">Working away from the office</span>
              </button>
            </div>
            <button className="sheet-cancel" onClick={() => setShowCheckInSheet(false)}>
              Cancel
            </button>
          </div>
        </div>
      )}

      <MobileAppSheet
        isOpen={showMobileAppSheet}
        onClose={() => setShowMobileAppSheet(false)}
        onInstalled={() => showToast('App installed!')}
      />

      <OfflineIndicator />

      {toast && (
        <div className="app-toast" role="status" aria-live="polite">
          {toast}
        </div>
      )}
    </div>
  );
}
