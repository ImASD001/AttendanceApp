import { createClient } from '@supabase/supabase-js';

const supabaseUrl = import.meta.env.VITE_SUPABASE_URL;
const supabaseAnonKey = import.meta.env.VITE_SUPABASE_ANON_KEY;

export const isSupabaseConfigured = Boolean(supabaseUrl && supabaseAnonKey);

const ADMIN_EMAILS = (import.meta.env.VITE_ADMIN_EMAILS || 'admin@admin.local')
  .split(',')
  .map((e) => e.trim().toLowerCase())
  .filter(Boolean);

export function isAdminUser(user) {
  if (!user) return false;
  if (user.app_metadata?.role === 'admin' || user.user_metadata?.role === 'admin') {
    return true;
  }
  const email = (user.email || '').toLowerCase();
  return Boolean(email && ADMIN_EMAILS.includes(email));
}

export const supabase = isSupabaseConfigured
  ? createClient(supabaseUrl, supabaseAnonKey)
  : null;

const USERNAME_MAP_KEY = 'attendance_username_email_map';

function getUsernameEmailMap() {
  try {
    return JSON.parse(localStorage.getItem(USERNAME_MAP_KEY) || '{}');
  } catch {
    return {};
  }
}

function saveUsernameEmail(username, email) {
  const key = (username || '').trim().toLowerCase();
  const val = (email || '').trim().toLowerCase();
  if (!key || !val) return;
  const map = getUsernameEmailMap();
  map[key] = val;
  localStorage.setItem(USERNAME_MAP_KEY, JSON.stringify(map));
}

function formatMpinPassword(mpin) {
  const cleaned = String(mpin || '').trim();
  if (!/^\d{4}$/.test(cleaned)) {
    throw new Error('MPIN must be exactly 4 digits.');
  }
  // Supabase Auth requires at least 6 characters by default.
  return `${cleaned}__`;
}

export async function signInWithUsername(usernameOrEmail, mpin) {
  if (!supabase) {
    throw new Error('Supabase is not configured. Add VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY to .env.local.');
  }
  const identifier = (usernameOrEmail || '').trim().toLowerCase();
  if (!identifier) {
    throw new Error('Enter your username.');
  }
  let email = identifier.includes('@')
    ? identifier
    : getUsernameEmailMap()[identifier];

  if (!email) {
    try {
      const { data: resolvedEmail } = await supabase.rpc('get_email_by_username', {
        p_username: identifier,
      });
      if (resolvedEmail) {
        email = String(resolvedEmail).trim().toLowerCase();
      }
    } catch {
      // RPC optional — fall through to friendly error message
    }
  }

  if (!email) {
    throw new Error('Username not found on this device. Sign up first or enter your email.');
  }

  const { data, error } = await supabase.auth.signInWithPassword({
    email,
    password: formatMpinPassword(mpin),
  });
  if (error) throw error;
  if (!identifier.includes('@')) {
    saveUsernameEmail(identifier, email);
  }
  return data;
}

export async function signUpWithEmail(email, mpin, username = '') {
  if (!supabase) {
    throw new Error('Supabase is not configured. Add VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY to .env.local.');
  }
  const trimmedUsername = username.trim();
  if (!trimmedUsername) {
    throw new Error('Enter a username.');
  }
  const normalizedEmail = email.trim().toLowerCase();
  const { data, error } = await supabase.auth.signUp({
    email: normalizedEmail,
    password: formatMpinPassword(mpin),
    options: {
      data: {
        username: trimmedUsername.toLowerCase(),
        full_name: trimmedUsername,
      },
    },
  });
  if (error) throw error;
  saveUsernameEmail(trimmedUsername, normalizedEmail);
  return data;
}

export async function signInWithGoogle() {
  if (!supabase) {
    throw new Error('Supabase is not configured. Add VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY to .env.local.');
  }
  const { error } = await supabase.auth.signInWithOAuth({
    provider: 'google',
    options: {
      redirectTo: window.location.origin,
    },
  });
  if (error) throw error;
}

export async function signOutUser() {
  if (!supabase) return;
  await supabase.auth.signOut();
}

export function subscribeToAuth(callback) {
  if (!supabase) {
    callback(null);
    return () => {};
  }

  supabase.auth.getSession().then(({ data }) => {
    callback(data?.session?.user ?? null);
  });

  const { data: { subscription } } = supabase.auth.onAuthStateChange((_event, session) => {
    callback(session?.user ?? null);
  });

  return () => subscription.unsubscribe();
}

export async function loadUserAttendance(uid) {
  if (!supabase || !uid) return null;
  const { data, error } = await supabase
    .from('attendance_data')
    .select('entries, opening_balances, updated_at')
    .eq('user_id', uid)
    .maybeSingle();

  if (error) throw error;
  if (!data) return null;

  return {
    entries: data.entries || {},
    openingBalances: data.opening_balances || { sick: 0, comp: 0, paid: 0 },
    updatedAt: data.updated_at || null,
  };
}

export async function signInWithPassword(username, password) {
  if (!supabase) {
    throw new Error('Supabase is not configured.');
  }
  let email = username;
  if (!username.includes('@')) {
    const { data: resolvedEmail, error: rpcError } = await supabase.rpc('get_email_by_username', {
      p_username: username.toLowerCase(),
    });
    if (rpcError) throw rpcError;
    email = resolvedEmail || `${username}@admin.local`;
  }
  const { data, error } = await supabase.auth.signInWithPassword({ email, password });
  if (error) throw error;
  return data.user;
}

export async function saveUserAttendance(uid, state, fullName = '') {
  if (!supabase || !uid) return null;
  const updatedAt = new Date().toISOString();
  const payload = {
    user_id: uid,
    entries: state.entries || {},
    opening_balances: state.openingBalances || { sick: 0, comp: 0, paid: 0 },
    updated_at: updatedAt,
  };
  if (fullName) payload.full_name = fullName;
  const { error } = await supabase
    .from('attendance_data')
    .upsert(payload, { onConflict: 'user_id' });

  if (error) throw error;
  return { updatedAt };
}

export async function loadAllUsersAttendance() {
  if (!supabase) return [];
  const { data, error } = await supabase
    .from('attendance_data')
    .select('user_id, full_name, entries, opening_balances, updated_at')
    .order('updated_at', { ascending: false });

  if (error) throw error;
  return data || [];
}

export function subscribeToUserAttendance(uid, onUpdate) {
  if (!supabase || !uid) return () => {};
  const channel = supabase
    .channel(`attendance-${uid}`)
    .on(
      'postgres_changes',
      {
        event: '*',
        schema: 'public',
        table: 'attendance_data',
        filter: `user_id=eq.${uid}`,
      },
      (payload) => {
        const row = payload.new;
        if (!row) return;
        onUpdate({
          entries: row.entries || {},
          openingBalances: row.opening_balances || { sick: 0, comp: 0, paid: 0 },
          updatedAt: row.updated_at || null,
        });
      }
    )
    .subscribe();

  return () => {
    supabase.removeChannel(channel);
  };
}
