import { useState, useEffect } from 'react';
import { X, Trash2 } from 'lucide-react';

const STATUS_GROUPS = [
  {
    title: 'Working',
    items: [
      { code: 'P', label: 'Present', tone: 'green' },
      { code: 'OD', label: 'On Duty', tone: 'green' },
      { code: 'WOH', label: 'Worked on Holiday', tone: 'green' },
    ],
  },
  {
    title: 'Leave',
    items: [
      { code: 'SL', label: 'Sick Leave', tone: 'orange' },
      { code: 'PL', label: 'Paid Leave', tone: 'orange' },
      { code: 'CO', label: 'Compensation Off', tone: 'orange' },
    ],
  },
  {
    title: 'Not working',
    items: [
      { code: 'A', label: 'Absent / Unpaid', tone: 'red' },
    ],
  },
];

const LEAVE_CODES = ['SL', 'PL', 'CO'];

export default function DayEditor({
  isOpen,
  dateKey,
  savedEntry,
  publicHolidays = {},
  onSave,
  onClear,
  onClose,
}) {
  const [status, setStatus] = useState('');
  const [notes, setNotes] = useState('');
  const [duration, setDuration] = useState('full-day');
  const [half, setHalf] = useState('first');
  const [leaveReason, setLeaveReason] = useState('');
  const [attachmentName, setAttachmentName] = useState('');
  const [confirmAction, setConfirmAction] = useState(null); // 'discard' | 'clear' | null

  useEffect(() => {
    if (isOpen) {
      setStatus(savedEntry?.status || '');
      setNotes(savedEntry?.notes || '');
      setDuration(savedEntry?.duration || 'full-day');
      setHalf(savedEntry?.half || 'first');
      setLeaveReason(savedEntry?.leaveReason || '');
      setAttachmentName(savedEntry?.attachmentName || '');
    }
  }, [isOpen, dateKey, savedEntry]);

  if (!isOpen || !dateKey) return null;

  const displayDate = new Date(`${dateKey}T00:00:00`).toLocaleDateString('en-US', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
  });
  const isLeave = LEAVE_CODES.includes(status);
  const isDirty =
    status !== (savedEntry?.status || '') ||
    notes !== (savedEntry?.notes || '') ||
    (isLeave &&
      (duration !== (savedEntry?.duration || 'full-day') ||
        half !== (savedEntry?.half || 'first') ||
        leaveReason !== (savedEntry?.leaveReason || '') ||
        attachmentName !== (savedEntry?.attachmentName || '')));

  const dateObj = dateKey ? new Date(`${dateKey}T00:00:00`) : new Date();
  const dow = dateObj.getDay();
  const weekOfMonth = Math.ceil(dateObj.getDate() / 7);
  const isHolidayOrWeekOff =
    dow === 0 ||
    (dow === 6 && (weekOfMonth === 1 || weekOfMonth === 3)) ||
    Boolean(publicHolidays?.[dateKey]) ||
    savedEntry?.status === 'W-OFF';

  const handleClose = () => {
    if (isDirty) {
      setConfirmAction('discard');
      return;
    }
    onClose();
  };

  const handleClear = () => {
    setConfirmAction('clear');
  };

  const handleSave = () => {
    onSave(dateKey, {
      status,
      notes,
      ...(isLeave ? { duration, half: duration === 'half-day' ? half : undefined, leaveReason, attachmentName } : {}),
    });
  };

  return (
    <div className="modal-backdrop" onClick={handleClose}>
      <div className="bottom-sheet day-editor-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="sheet-header">
          <div>
            <h3>{displayDate}</h3>
            <span className="sheet-day">Edit attendance</span>
          </div>
          <button type="button" className="icon-btn" onClick={handleClose} aria-label="Close editor">
            <X size={18} />
          </button>
        </div>

        <div className="day-editor-body">
          {STATUS_GROUPS.map((group) => (
            <div key={group.title} className="sheet-section">
              <label>{group.title}</label>
              <div className="status-group-grid">
                {group.items.map((item) => {
                  const isDisabled = isHolidayOrWeekOff ? item.code !== 'WOH' : item.code === 'WOH';
                  return (
                    <button
                      key={item.code}
                      type="button"
                      disabled={isDisabled}
                      title={isDisabled ? (isHolidayOrWeekOff ? 'Only WOH can be applied on week-offs or holidays' : 'WOH is only allowed on holidays or week-offs') : undefined}
                      className={`status-pill-btn tone-${item.tone} ${status === item.code ? 'active' : ''}`}
                      onClick={() => setStatus(item.code)}
                      style={isDisabled ? { opacity: 0.45, cursor: 'not-allowed' } : undefined}
                    >
                    <span className="status-code">{item.code}</span>
                    <span className="status-name">{item.label}</span>
                  </button>
                  );
                })}
              </div>
            </div>
          ))}

          {isLeave && (
            <div className="sheet-section leave-extra-box">
              <label>Leave Details</label>
              <div className="segmented-row">
                <button
                  type="button"
                  className={`seg-btn ${duration === 'full-day' ? 'active' : ''}`}
                  onClick={() => setDuration('full-day')}
                >
                  Full day
                </button>
                <button
                  type="button"
                  className={`seg-btn ${duration === 'half-day' ? 'active' : ''}`}
                  onClick={() => setDuration('half-day')}
                >
                  Half day
                </button>
              </div>

              {duration === 'half-day' && (
                <div className="segmented-row" style={{ marginTop: 8 }}>
                  <button
                    type="button"
                    className={`seg-btn ${half === 'first' ? 'active' : ''}`}
                    onClick={() => setHalf('first')}
                  >
                    First half
                  </button>
                  <button
                    type="button"
                    className={`seg-btn ${half === 'second' ? 'active' : ''}`}
                    onClick={() => setHalf('second')}
                  >
                    Second half
                  </button>
                </div>
              )}

              <input
                type="text"
                className="editor-input"
                placeholder="Leave reason (optional)"
                value={leaveReason}
                onChange={(e) => setLeaveReason(e.target.value)}
                style={{ marginTop: 8 }}
              />
            </div>
          )}

          {!isLeave && (
            <div className="sheet-section">
              <label>Work Note</label>
              <textarea
                className="editor-textarea"
                rows={3}
                placeholder="Add work notes for this day..."
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
              />
            </div>
          )}
        </div>

        <div className="day-editor-footer">
          <button type="button" className="clear-day-btn" onClick={handleClear}>
            <Trash2 size={15} /> Clear day
          </button>
          <button
            type="button"
            className="done-btn"
            disabled={!isDirty}
            onClick={handleSave}
          >
            Update
          </button>
        </div>
      </div>

      {confirmAction && (
        <div className="confirm-dialog-backdrop" onClick={() => setConfirmAction(null)}>
          <div className="confirm-dialog-card" onClick={(e) => e.stopPropagation()}>
            <h4>{confirmAction === 'clear' ? 'Clear day?' : 'Discard changes?'}</h4>
            <p>
              {confirmAction === 'clear'
                ? 'Clear all attendance data for this day?'
                : 'You have unsaved changes. Discard them?'}
            </p>
            <div className="confirm-dialog-actions">
              <button
                type="button"
                className="confirm-cancel-btn"
                onClick={() => setConfirmAction(null)}
              >
                Cancel
              </button>
              <button
                type="button"
                className="confirm-ok-btn"
                onClick={() => {
                  const action = confirmAction;
                  setConfirmAction(null);
                  if (action === 'clear') onClear(dateKey);
                  else onClose();
                }}
              >
                {confirmAction === 'clear' ? 'Clear' : 'Discard'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
