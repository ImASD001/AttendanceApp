import { useState } from 'react';
import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import { MONTH_NAMES_FULL, getMonthDays, STATUS_MAP } from '../attendanceData';

export default function CalendarView({
  isOpen,
  onClose,
  selectedDateKey,
  todayKey,
  entries,
  onSelectDate,
}) {
  const initial = new Date((selectedDateKey || todayKey) + 'T00:00:00');
  const [year, setYear] = useState(initial.getFullYear());
  const [month, setMonth] = useState(initial.getMonth());

  if (!isOpen) return null;

  const days = getMonthDays(year, month);
  const firstDow = new Date(year, month, 1).getDay();
  const leadingEmpty = firstDow === 0 ? 6 : firstDow - 1;

  const prevMonth = () => {
    if (month === 0) {
      setYear((y) => y - 1);
      setMonth(11);
    } else {
      setMonth((m) => m - 1);
    }
  };

  const nextMonth = () => {
    if (month === 11) {
      setYear((y) => y + 1);
      setMonth(0);
    } else {
      setMonth((m) => m + 1);
    }
  };

  const goToToday = () => {
    const t = new Date();
    setYear(t.getFullYear());
    setMonth(t.getMonth());
    onSelectDate(todayKey);
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="bottom-sheet calendar-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="sheet-header">
          <div className="cal-sheet-title-row">
            <button type="button" className="nav-btn" onClick={prevMonth} aria-label="Previous month">
              <ChevronLeft size={18} />
            </button>
            <h3>{MONTH_NAMES_FULL[month]} {year}</h3>
            <button type="button" className="nav-btn" onClick={nextMonth} aria-label="Next month">
              <ChevronRight size={18} />
            </button>
          </div>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center', flexShrink: 0 }}>
            <button type="button" className="today-pill" onClick={goToToday}>
              Today
            </button>
            <button type="button" className="icon-btn" onClick={onClose} aria-label="Close calendar">
              <X size={18} />
            </button>
          </div>
        </div>

        <div className="calendar-weekdays">
          {['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'].map((wd) => (
            <div key={wd} className="calendar-weekday">{wd}</div>
          ))}
        </div>

        <div className="calendar-grid">
          {Array.from({ length: leadingEmpty }).map((_, i) => (
            <div key={`e-${i}`} className="calendar-cell empty" />
          ))}
          {days.map((d) => {
            const entry = entries[d.dateKey];
            const statusObj = entry?.status ? STATUS_MAP[entry.status] : null;
            const isToday = d.dateKey === todayKey;
            const isSelected = d.dateKey === selectedDateKey;
            const dObj = new Date(`${d.dateKey}T00:00:00`);
            const dow = dObj.getDay();
            const weekOfMonth = Math.ceil(dObj.getDate() / 7);
            const isWeekOff = dow === 0 || (dow === 6 && (weekOfMonth === 1 || weekOfMonth === 3));

            return (
              <button
                key={d.dateKey}
                type="button"
                className={`calendar-cell ${isToday ? 'is-today' : ''} ${isSelected ? 'is-selected' : ''} ${isWeekOff ? 'is-weekoff' : ''}`}
                onClick={() => onSelectDate(d.dateKey)}
              >
                <span className="cal-day-num">{d.day}</span>
                {statusObj ? (
                  <span
                    className="cal-status-text"
                    style={{ color: statusObj.textColor }}
                    title={statusObj.label}
                  >
                    {entry.status}
                  </span>
                ) : isWeekOff ? (
                  <span
                    className="cal-status-text"
                    style={{ color: '#c2410c' }}
                    title="Week Off"
                  >
                    W-OFF
                  </span>
                ) : null}
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}
