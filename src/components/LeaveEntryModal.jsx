import { useEffect, useMemo, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { toDateKey } from '../attendanceData';

const WEEKDAYS = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'];

function expandRange(startKey, endKey) {
  const [a, b] = startKey <= endKey ? [startKey, endKey] : [endKey, startKey];
  const result = [];
  const cur = new Date(`${a}T00:00:00`);
  const end = new Date(`${b}T00:00:00`);
  while (cur <= end) {
    result.push(toDateKey(cur.getFullYear(), cur.getMonth(), cur.getDate()));
    cur.setDate(cur.getDate() + 1);
  }
  return result;
}

function formatShortDate(key) {
  if (!key) return '--';
  const d = new Date(`${key}T00:00:00`);
  return d.toLocaleDateString('en-US', { day: '2-digit', month: 'short', year: 'numeric' });
}

export default function LeaveEntryModal({
  isOpen,
  leaveTitle,
  todayKey,
  onClose,
  onApply,
}) {
  const scrollRef = useRef(null);
  const initialDate = todayKey ? new Date(`${todayKey}T00:00:00`) : new Date();
  const currentMonthKey = `${initialDate.getFullYear()}-${String(initialDate.getMonth() + 1).padStart(2, '0')}`;

  const [mode, setMode] = useState('single'); // 'single' | 'range' | 'multi'
  const [anchorDates, setAnchorDates] = useState([]);
  const [selectedDates, setSelectedDates] = useState([]);
  const [reason, setReason] = useState('');

  const selectedSet = useMemo(() => new Set(selectedDates), [selectedDates]);

  const months = useMemo(() => {
    const list = [];
    for (let offset = -3; offset <= 6; offset++) {
      const d = new Date(initialDate.getFullYear(), initialDate.getMonth() + offset, 1);
      const y = d.getFullYear();
      const m = d.getMonth();
      const daysInMonth = new Date(y, m + 1, 0).getDate();
      const leadingEmpty = (d.getDay() + 6) % 7;
      const monthKey = `${y}-${String(m + 1).padStart(2, '0')}`;
      const label = d.toLocaleDateString('en-US', { month: 'long', year: 'numeric' });
      const days = [];
      for (let day = 1; day <= daysInMonth; day++) {
        days.push({ day, dateKey: toDateKey(y, m, day) });
      }
      list.push({ monthKey, label, leadingEmpty, days });
    }
    return list;
  }, [currentMonthKey]);

  useEffect(() => {
    if (!isOpen) return;
    setMode('single');
    setAnchorDates([]);
    setSelectedDates([]);
    setReason('');
    requestAnimationFrame(() => {
      const container = scrollRef.current;
      if (!container) return;
      const target = container.querySelector(`[data-month="${currentMonthKey}"]`);
      if (target) {
        container.scrollTop = target.offsetTop;
      }
    });
  }, [isOpen, currentMonthKey]);

  if (!isOpen) return null;

  const handleDateClick = (dateKey) => {
    if (mode === 'single') {
      if (selectedDates.length === 1 && selectedDates[0] === dateKey) {
        return;
      }
      if (selectedDates.length === 0) {
        setAnchorDates([dateKey]);
        setSelectedDates([dateKey]);
        return;
      }
      const first = selectedDates[0];
      setMode('range');
      setAnchorDates([first, dateKey]);
      setSelectedDates(expandRange(first, dateKey));
      return;
    }

    if (mode === 'range') {
      if (selectedSet.has(dateKey)) {
        setMode('single');
        setAnchorDates([dateKey]);
        setSelectedDates([dateKey]);
      } else {
        const next = Array.from(new Set([...anchorDates, dateKey])).sort();
        setMode('multi');
        setAnchorDates(next);
        setSelectedDates(next);
      }
      return;
    }

    if (selectedSet.has(dateKey)) {
      const next = selectedDates.filter((d) => d !== dateKey);
      if (next.length <= 1) {
        setMode('single');
      }
      setAnchorDates(next);
      setSelectedDates(next);
    } else {
      const next = [...selectedDates, dateKey].sort();
      setAnchorDates(next);
      setSelectedDates(next);
    }
  };

  const sortedDates = [...selectedDates].sort();
  const startKey = sortedDates[0];
  const endKey = sortedDates[sortedDates.length - 1];
  const dayCount = sortedDates.length;

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="bottom-sheet calendar-sheet leave-entry-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="sheet-header">
          <div>
            <h3>Entry Leave — {leaveTitle}</h3>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close">
            <X size={18} />
          </button>
        </div>

        <div className="leave-entry-body">
          <div className="leave-range-summary">
            {mode === 'multi' ? (
              <div className="leave-range-custom">
                <small>CUSTOM DATES</small>
                <strong>Applying for {dayCount} {dayCount === 1 ? 'Day' : 'Days'}</strong>
              </div>
            ) : (
              <>
                <div className="leave-range-col">
                  <small>Start Date</small>
                  <strong>{formatShortDate(startKey)}</strong>
                </div>
                <span className="leave-range-pill">
                  {dayCount} {dayCount === 1 ? 'Day' : 'Days'}
                </span>
                <div className="leave-range-col right">
                  <small>End Date</small>
                  <strong>{formatShortDate(endKey)}</strong>
                </div>
              </>
            )}
          </div>

          <div className="leave-months-scroll" ref={scrollRef}>
            {months.map((m) => (
              <div key={m.monthKey} data-month={m.monthKey} className="leave-month-block">
                <div className="leave-month-heading">{m.label}</div>
                <div className="calendar-weekdays">
                  {WEEKDAYS.map((w) => (
                    <span key={w}>{w}</span>
                  ))}
                </div>
                <div className="calendar-grid">
                  {Array.from({ length: m.leadingEmpty }).map((_, i) => (
                    <div key={`e-${i}`} className="calendar-cell empty" />
                  ))}
                  {m.days.map((d) => {
                    const isSelected = selectedSet.has(d.dateKey);
                    return (
                      <button
                        key={d.dateKey}
                        type="button"
                        className={`calendar-cell ${isSelected ? 'is-selected' : ''}`}
                        onClick={() => handleDateClick(d.dateKey)}
                      >
                        <span className="cal-day-num">{d.day}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>

          <div className="leave-entry-options">
            <input
              type="text"
              className="editor-input"
              placeholder="Reason (optional)"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
            />
          </div>
        </div>

        <div className="day-editor-footer">
          <button
            type="button"
            className="done-btn"
            style={{ width: '100%' }}
            disabled={dayCount === 0}
            onClick={() => {
              onApply(sortedDates, reason);
              onClose();
            }}
          >
            Enter Leave
          </button>
        </div>
      </div>
    </div>
  );
}
