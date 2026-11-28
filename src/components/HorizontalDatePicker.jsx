import { useEffect, useRef, useState } from 'react';
import { Calendar } from 'lucide-react';
import { toDateKey } from '../attendanceData';

const STATUS_DOT_COLOR = {
  P: '#4ade80',
  OD: '#4ade80',
  WOH: '#4ade80',
  SL: '#fb923c',
  PL: '#fb923c',
  CO: '#fb923c',
  A: '#f87171',
  'W-OFF': '#94a3b8',
};

export default function HorizontalDatePicker({
  selectedDateKey,
  todayKey,
  entries,
  onSelectDate,
  onOpenCalendar,
}) {
  const stripRef = useRef(null);
  const selected = new Date(`${selectedDateKey}T00:00:00`);
  const weekStart = new Date(selected);
  weekStart.setDate(selected.getDate() - ((selected.getDay() + 6) % 7));
  const weekStartKey = toDateKey(
    weekStart.getFullYear(),
    weekStart.getMonth(),
    weekStart.getDate()
  );

  // Render 4 weeks before and 4 weeks after the selected week (63 days total)
  const days = [];
  for (let offset = -28; offset <= 34; offset++) {
    const d = new Date(weekStart);
    d.setDate(weekStart.getDate() + offset);
    const key = toDateKey(d.getFullYear(), d.getMonth(), d.getDate());
    const dow = d.getDay();
    const weekOfMonth = Math.ceil(d.getDate() / 7);
    const isWeekOff = dow === 0 || (dow === 6 && (weekOfMonth === 1 || weekOfMonth === 3));
    days.push({
      key,
      dayNum: d.getDate(),
      weekday: d.toLocaleDateString('en-US', { weekday: 'short' }).toUpperCase(),
      isWeekOff,
    });
  }

  const [visibleStartKey, setVisibleStartKey] = useState(weekStartKey);
  const [visibleEndKey, setVisibleEndKey] = useState(() => {
    const end = new Date(weekStart);
    end.setDate(weekStart.getDate() + 6);
    return toDateKey(end.getFullYear(), end.getMonth(), end.getDate());
  });

  useEffect(() => {
    const alignToWeek = () => {
      const strip = stripRef.current;
      if (!strip) return;
      const target = strip.querySelector(`[data-date="${weekStartKey}"]`);
      if (target) {
        strip.scrollLeft = target.offsetLeft;
      }
    };
    alignToWeek();
    const end = new Date(weekStart);
    end.setDate(weekStart.getDate() + 6);
    setVisibleStartKey(weekStartKey);
    setVisibleEndKey(toDateKey(end.getFullYear(), end.getMonth(), end.getDate()));
    window.addEventListener('resize', alignToWeek);
    window.addEventListener('orientationchange', alignToWeek);
    return () => {
      window.removeEventListener('resize', alignToWeek);
      window.removeEventListener('orientationchange', alignToWeek);
    };
  }, [weekStartKey]);

  const handleStripScroll = () => {
    const strip = stripRef.current;
    if (!strip || !days.length) return;
    const step = strip.scrollWidth / days.length;
    if (!step) return;
    const firstIdx = Math.max(0, Math.min(days.length - 7, Math.round(strip.scrollLeft / step)));
    const lastIdx = Math.min(days.length - 1, firstIdx + 6);
    const nextStart = days[firstIdx].key;
    const nextEnd = days[lastIdx].key;
    if (nextStart !== visibleStartKey) setVisibleStartKey(nextStart);
    if (nextEnd !== visibleEndKey) setVisibleEndKey(nextEnd);
  };

  const rangeStartDate = new Date(`${visibleStartKey}T00:00:00`);
  const rangeEndDate = new Date(`${visibleEndKey}T00:00:00`);
  const sameMonth = rangeStartDate.getMonth() === rangeEndDate.getMonth();
  const rangeLabel = sameMonth
    ? `${rangeStartDate.toLocaleDateString('en-US', { month: 'long' })} ${rangeStartDate.getDate()}–${rangeEndDate.getDate()}`
    : `${rangeStartDate.toLocaleDateString('en-US', { month: 'short' })} ${rangeStartDate.getDate()}–${rangeEndDate.toLocaleDateString('en-US', { month: 'short' })} ${rangeEndDate.getDate()}`;

  return (
    <section className="hdp-section">
      <div className="hdp-header">
        <div>
          <div className="hdp-kicker">THIS WEEK</div>
          <div className="hdp-title">{rangeLabel}</div>
        </div>
        <button
          type="button"
          className="hdp-cal-btn"
          onClick={onOpenCalendar}
          aria-label="Open monthly calendar"
        >
          <Calendar size={18} />
        </button>
      </div>

      <div className="hdp-strip" ref={stripRef} onScroll={handleStripScroll}>
        {days.map((d) => {
          const entry = entries[d.key];
          const dotColor = entry?.status ? STATUS_DOT_COLOR[entry.status] : null;
          const isSelected = d.key === selectedDateKey;
          const isToday = d.key === todayKey;

          return (
            <button
              key={d.key}
              type="button"
              data-date={d.key}
              className={`hdp-pill ${isSelected ? 'selected' : ''} ${isToday ? 'is-today' : ''} ${d.isWeekOff ? 'is-weekoff' : ''}`}
              onClick={() => onSelectDate(d.key)}
            >
              <span className="hdp-wd">{d.weekday}</span>
              <span className="hdp-num">{d.dayNum}</span>
              {entry?.status && (
                <span
                  className="hdp-status-text"
                  style={{ color: isSelected ? '#ffffff' : dotColor || undefined }}
                >
                  {entry.status}
                </span>
              )}
            </button>
          );
        })}
      </div>
    </section>
  );
}
