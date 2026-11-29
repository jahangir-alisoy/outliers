// localStorage can throw (private mode, blocked storage) — never let that break the app.
export function read(key) {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

export function write(key, value) {
  try {
    if (value === null || value === undefined) localStorage.removeItem(key)
    else localStorage.setItem(key, value)
  } catch {
    /* ignore */
  }
}
