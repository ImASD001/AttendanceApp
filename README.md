# Attendance & Work Log

Native Android application built with Kotlin, Jetpack Compose, and Material Design 3 for daily attendance tracking, biometric-protected GPS check-ins, leave balance management, and work logging.

## Features

- **Today Workspace**: Live shift timer with 8-hour workday progress, one-tap biometric-protected GPS check-in and check-out, scrollable 63-day date strip, weekly work hours snapshot, and daily project/work logs.
- **Calendar & Day Editor**: Full month calendar grid with fixed week-off rules (Sundays + 1st & 3rd Saturdays), public holidays, half-day toggles, quick note reuse chips, and multi-date leave entry.
- **Leave Balances & History**: Automatic tracking of Comp-Off, Paid Leave, Sick Leave (with 3-consecutive-day cap and quarterly +3 PL/SL accrual), and Unpaid Leave, complete with progress rings and filterable leave history.
- **Offline-First Storage & Backup**: Local persistence via Jetpack DataStore, JSON backup/restore via Storage Access Framework, and CSV/JSON export via Android Share Sheet.
- **Optional Cloud Sync & Admin Panel**: Supports Supabase authentication (Username + 4-digit MPIN), real-time cloud sync, and an admin management panel when `VITE_SUPABASE_URL`, `VITE_SUPABASE_ANON_KEY`, and `VITE_ADMIN_EMAILS` are configured in the AI Studio Secrets panel.
- **Personalization**: Light and dark sage/forest themes with customizable accent hue slider and Manrope typography.

## Configuration

The app runs in local offline-first mode out of the box. To enable Supabase cloud sync and the Admin Panel, configure the following variables in the **Secrets panel in AI Studio**:

- `VITE_SUPABASE_URL`
- `VITE_SUPABASE_ANON_KEY`
- `VITE_ADMIN_EMAILS`
