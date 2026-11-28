import { useState, useEffect, useMemo } from 'react';
import { ChevronLeft, ChevronRight, Download, LogOut, Save, ArrowLeft } from 'lucide-react';
import {
  signInWithPassword,
  signOutUser,
  loadAllUsersAttendance,
  saveUserAttendance,
} from './supabase';
import { STATUS_OPTIONS, STATUS_MAP, MONTH_NAMES_FULL } from './attendanceData';
import { exportTextFile } from './utils/nativeBridge';

export default function AdminPanel({ user: initialUser = null }) {
  const [adminUser, setAdminUser] = useState(initialUser);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [authError, setAuthError] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    setAdminUser(initialUser);
  }, [initialUser]);

  const [usersData, setUsersData] = useState([]);
  const [selectedUserId, setSelectedUserId] = useState(null);
  const [year, setYear] = useState(() => new Date().getFullYear());
  const [month, setMonth] = useState(() => new Date().getMonth());
  const [toast, setToast] = useState('');

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 2500);
  };

  const fetchAll = async () => {
    setLoading(true);
    try {
      const rows = await loadAllUsersAttendance();
      setUsersData(rows);
    } catch (err) {
      showToast(err.message || 'Failed to load users');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (adminUser) fetchAll();
  }, [adminUser]);

  const handleLogin = async (e) => {
    e.preventDefault();
    setAuthError('');
    setLoading(true);
    try {
      const user = await signInWithPassword(username.trim(), password);
      setAdminUser(user);
    } catch (err) {
      setAuthError(err.message || 'Invalid credentials');
    } finally {
      setLoading(false);
    }
  };

  const monthPrefix = `${year}-${String(month + 1).padStart(2, '0')}`;

  const summarizeUser = (entries = {}) => {
    let present = 0;
    let absent = 0;
    let sick = 0;
    let paid = 0;
    let comp = 0;
    for (const [k, e] of Object.entries(entries)) {
      if (!k.startsWith(monthPrefix) || !e?.status) continue;
      if (e.status === 'P' || e.status === 'OD' || e.status === 'WOH') present += 1;
      else if (e.status === 'A') absent += 1;
      else if (e.status === 'SL') sick += 1;
      else if (e.status === 'PL') paid += 1;
      else if (e.status === 'CO') comp += 1;
    }
    return { present, absent, sick, paid, comp };
  };

  const downloadCSV = (filename, rows) => {
    const csv = rows.map((r) => r.map((c) => `"${String(c ?? '').replace(/"/g, '""')}"`).join(',')).join('\n');
    exportTextFile({
      filename,
      content: csv,
      mimeType: 'text/csv;charset=utf-8;',
      title: filename,
    });
  };

  const handleExportAll = () => {
    const rows = [['User', 'User ID', 'Date', 'Status', 'Check In', 'Check Out', 'Notes']];
    for (const u of usersData) {
      const name = u.full_name || u.user_id;
      const entries = Object.entries(u.entries || {})
        .filter(([k]) => k.startsWith(monthPrefix))
        .sort(([a], [b]) => a.localeCompare(b));
      for (const [dateKey, e] of entries) {
        rows.push([name, u.user_id, dateKey, e.status || '', e.checkInTime || '', e.checkOutTime || '', e.notes || '']);
      }
    }
    downloadCSV(`attendance-all-${monthPrefix}.csv`, rows);
    showToast('Exported all users CSV');
  };

  const handleExportUser = (u) => {
    const name = u.full_name || u.user_id;
    const rows = [['Date', 'Status', 'Check In', 'Check Out', 'Notes']];
    const entries = Object.entries(u.entries || {})
      .filter(([k]) => k.startsWith(monthPrefix))
      .sort(([a], [b]) => a.localeCompare(b));
    for (const [dateKey, e] of entries) {
      rows.push([dateKey, e.status || '', e.checkInTime || '', e.checkOutTime || '', e.notes || '']);
    }
    downloadCSV(`attendance-${name.replace(/\s+/g, '_')}-${monthPrefix}.csv`, rows);
    showToast(`Exported ${name} CSV`);
  };

  const selectedUser = useMemo(
    () => usersData.find((u) => u.user_id === selectedUserId) || null,
    [usersData, selectedUserId]
  );

  const updateSelectedEntry = (dateKey, patch) => {
    setUsersData((prev) =>
      prev.map((u) => {
        if (u.user_id !== selectedUserId) return u;
        const nextEntries = {
          ...(u.entries || {}),
          [dateKey]: { ...(u.entries?.[dateKey] || {}), ...patch },
        };
        return { ...u, entries: nextEntries };
      })
    );
  };

  const saveSelectedUser = async () => {
    if (!selectedUser) return;
    try {
      await saveUserAttendance(
        selectedUser.user_id,
        { entries: selectedUser.entries, openingBalances: selectedUser.opening_balances },
        selectedUser.full_name || ''
      );
      showToast('Saved changes to Supabase');
    } catch (err) {
      showToast(err.message || 'Save failed');
    }
  };

  if (!adminUser) {
    return (
      <div className="auth-screen">
        <form className="auth-gate-card" onSubmit={handleLogin} style={{ justifyContent: 'center' }}>
          <div className="auth-hero" style={{ marginTop: 0 }}>
            <h1>Admin Panel</h1>
            <p className="auth-subtitle">Sign in with your admin username and password.</p>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <input
              type="text"
              className="quick-note-input"
              style={{ background: 'var(--surface-soft)', color: 'var(--text)', padding: '14px 16px', borderRadius: 14, border: '1px solid var(--border)', width: '100%' }}
              placeholder="Username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              required
            />
            <input
              type="password"
              className="quick-note-input"
              style={{ background: 'var(--surface-soft)', color: 'var(--text)', padding: '14px 16px', borderRadius: 14, border: '1px solid var(--border)', width: '100%' }}
              placeholder="Password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
            {authError && <p style={{ color: '#f87171', fontSize: 13, margin: 0 }}>{authError}</p>}
            <button type="submit" className="checkin-btn primary" disabled={loading}>
              {loading ? 'Signing in...' : 'Sign in'}
            </button>
          </div>
        </form>
      </div>
    );
  }

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="header-top">
          <div className="header-greeting">
            <span className="header-kicker">Admin</span>
            <h1 className="header-title">
              {selectedUser ? selectedUser.full_name || selectedUser.user_id : 'All Users'}
            </h1>
          </div>
          <button
            className="avatar-badge"
            onClick={async () => {
              await signOutUser();
              setAdminUser(null);
            }}
            title="Log out"
          >
            <LogOut size={16} />
          </button>
        </div>
      </header>

      <main className="main-content" style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <div className="calendar-month-bar" style={{ marginBottom: 4 }}>
          <div className="month-title">
            <span>{MONTH_NAMES_FULL[month]} {year}</span>
          </div>
          <div className="calendar-nav-group">
            <button
              className="nav-btn"
              onClick={() => (month === 0 ? (setMonth(11), setYear((y) => y - 1)) : setMonth((m) => m - 1))}
            >
              <ChevronLeft size={18} />
            </button>
            <button
              className="nav-btn"
              onClick={() => (month === 11 ? (setMonth(0), setYear((y) => y + 1)) : setMonth((m) => m + 1))}
            >
              <ChevronRight size={18} />
            </button>
          </div>
        </div>

        {!selectedUser ? (
          <>
            <button className="checkin-btn primary" onClick={handleExportAll} style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}>
              <Download size={16} /> Export All Users ({MONTH_NAMES_FULL[month]})
            </button>
            {loading && <p style={{ color: '#9499ad', fontSize: 14 }}>Loading users...</p>}
            {usersData.map((u) => {
              const s = summarizeUser(u.entries);
              return (
                <button
                  key={u.user_id}
                  className="more-item-card"
                  onClick={() => setSelectedUserId(u.user_id)}
                >
                  <div className="more-item-text">
                    <div className="more-item-title">{u.full_name || u.user_id}</div>
                    <div className="more-item-sub">
                      P: {s.present} • A: {s.absent} • SL: {s.sick} • PL: {s.paid} • CO: {s.comp}
                    </div>
                  </div>
                  <ChevronRight size={18} className="more-chevron" />
                </button>
              );
            })}
          </>
        ) : (
          <>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
              <button className="checkout-btn" onClick={() => setSelectedUserId(null)} style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6, flex: '0 1 auto', minWidth: 88 }}>
                <ArrowLeft size={16} /> Back
              </button>
              <button className="checkout-btn" onClick={() => handleExportUser(selectedUser)} style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6, flex: '0 1 auto', minWidth: 88 }}>
                <Download size={16} /> CSV
              </button>
              <button className="checkin-btn primary" onClick={saveSelectedUser} style={{ flex: '1 1 120px', display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6 }}>
                <Save size={16} /> Save
              </button>
            </div>

            {Object.entries(selectedUser.entries || {})
              .filter(([k]) => k.startsWith(monthPrefix))
              .sort(([a], [b]) => b.localeCompare(a))
              .map(([dateKey, entry]) => (
                <div key={dateKey} className="today-card" style={{ padding: 14 }}>
                  <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: 8, marginBottom: 8 }}>
                    <strong style={{ color: 'var(--text)', fontSize: 14 }}>{dateKey}</strong>
                    <select
                      value={entry.status || ''}
                      onChange={(e) => updateSelectedEntry(dateKey, { status: e.target.value })}
                      style={{ background: 'var(--surface-soft)', color: 'var(--text)', border: '1px solid var(--border)', borderRadius: 10, padding: '8px 10px', maxWidth: '100%', minWidth: 0 }}
                    >
                      <option value="">None</option>
                      {STATUS_OPTIONS.map((o) => (
                        <option key={o.code} value={o.code}>
                          {o.code} — {STATUS_MAP[o.code]?.label}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: 8, marginBottom: 8 }}>
                    <input
                      type="text"
                      className="quick-note-input"
                      style={{ background: 'var(--surface-soft)', color: 'var(--text)', padding: '8px 10px', borderRadius: 10, border: '1px solid var(--border)', width: '100%', minWidth: 0 }}
                      placeholder="Check in (e.g. 10:00 AM)"
                      value={entry.checkInTime || ''}
                      onChange={(e) => updateSelectedEntry(dateKey, { checkInTime: e.target.value })}
                    />
                    <input
                      type="text"
                      className="quick-note-input"
                      style={{ background: 'var(--surface-soft)', color: 'var(--text)', padding: '8px 10px', borderRadius: 10, border: '1px solid var(--border)', width: '100%', minWidth: 0 }}
                      placeholder="Check out (e.g. 07:00 PM)"
                      value={entry.checkOutTime || ''}
                      onChange={(e) => updateSelectedEntry(dateKey, { checkOutTime: e.target.value })}
                    />
                  </div>
                  <input
                    type="text"
                    className="quick-note-input"
                    style={{ background: 'var(--surface-soft)', color: 'var(--text)', padding: '8px 12px', borderRadius: 10, border: '1px solid var(--border)', width: '100%', minWidth: 0 }}
                    placeholder="Notes..."
                    value={entry.notes || ''}
                    onChange={(e) => updateSelectedEntry(dateKey, { notes: e.target.value })}
                  />
                </div>
              ))}
          </>
        )}
      </main>
      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}
