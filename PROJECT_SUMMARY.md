# Attendance & Work Log PWA — Project Summary

## Tech Stack
- **Frontend**: React + Vite (`npm.cmd run dev -- --host`, `npm.cmd run build`)
- **Backend / Auth**: Supabase (`@supabase/supabase-js`)
- **Hosting**: Vercel (`vercel.json` configured with SPA rewrites for `/admin`)

## Key Files
- [src/App.jsx](file:///C:/Users/Sharvan/Documents/GitHub/attendance-pwa/src/App.jsx) — Main PWA (Login gate, Today & Calendar, Leave Balances & Detail, Leave History, More, Check-in & Day Editor bottom sheets, Settings modal, global haptic feedback).
- [src/AdminPanel.jsx](file:///C:/Users/Sharvan/Documents/GitHub/attendance-pwa/src/AdminPanel.jsx) — Admin dashboard at `/admin` with username/password login, all-users monthly summary, individual user editor, and CSV export (single user or all users).
- [src/supabase.js](file:///C:/Users/Sharvan/Documents/GitHub/attendance-pwa/src/supabase.js) — Google OAuth (`signInWithGoogle`), Admin password login (`signInWithPassword`), `loadUserAttendance`, `saveUserAttendance` (saves `full_name` + `user_id`), and `loadAllUsersAttendance`.
- [src/attendanceData.js](file:///C:/Users/Sharvan/Documents/GitHub/attendance-pwa/src/attendanceData.js) — Status definitions (`P`, `SL`, `OD`, `PL`, `WOH`, `CO`, `A`, `W-OFF`, `PH`), helpers, and localStorage persistence.
- [src/App.css](file:///C:/Users/Sharvan/Documents/GitHub/attendance-pwa/src/App.css) — Dark theme (`#0b0c14`), fixed `100dvh` mobile viewport, bottom navigation, bottom sheets, and tactile press animations.
- [vercel.json](file:///C:/Users/Sharvan/Documents/GitHub/attendance-pwa/vercel.json) — SPA rewrite rule so `/admin` works on Vercel.

## Implemented Features & Rules
- **Authentication**:
  - Users sign in with Google OAuth.
  - Admin signs in at `/admin` with username + password (`admin` maps to `admin@admin.local` in Supabase Auth).
- **Today & Check-in**:
  - `Check in` opens the bottom sheet (`Present` or `On Duty`) and records time + GPS coordinates (`checkInLocation` / `checkOutLocation` in `state.entries[dateKey]`).
  - `Check out` highlights in red when checked in and not yet checked out.
- **Calendar & Day Editor**:
  - Borderless calendar grid with status dots and `Present / Week off / Comp off` legend.
  - Tapping a date opens the Day Editor (`P, OD, WOH, A` on left; `SL, PL, CO, W-OFF` on right).
  - Changes are staged in local draft state and only saved when tapping **Save**.
  - Selecting `CO`, `PL`, `OD`, or `A` reveals **Start date / End date** range pickers.
  - `P` is blocked for future dates and manual today entry; `SL` is capped at 3 consecutive days.
- **Leave Balances**:
  - `Paid Leave` and `Sick Leave` accrue **3 days per quarter** (`Jan`, `Apr`, `Jul`, `Oct`).
  - `WOH` automatically credits `+1.0` Comp Off.
- **PWA Feedback**:
  - Global `pointerdown` haptic feedback (`navigator.vibrate`) + CSS `:active` press animations.

## Next Steps
1. **Add Public Holidays**: Share your list of public holiday dates to pre-populate them.
2. **Supabase RLS**: Add a Row Level Security policy on `attendance_data` allowing the admin user to read and update all rows.
3. **Deploy**: Push to GitHub and deploy on Vercel (`https://<your-domain>/admin` for the Admin Panel).
