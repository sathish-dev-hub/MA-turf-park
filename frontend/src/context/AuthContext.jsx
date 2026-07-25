import { createContext, useCallback, useContext, useState } from 'react'
import * as authService from '../services/authService.js'

const AuthContext = createContext(undefined)

const TOKEN_KEY = 'maturf_user_token'
const USER_KEY = 'maturf_user'

const readStored = (key) => {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

const readUser = () => {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

const persistSession = (token, user) => {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token)
    else localStorage.removeItem(TOKEN_KEY)
    if (user) localStorage.setItem(USER_KEY, JSON.stringify(user))
    else localStorage.removeItem(USER_KEY)
  } catch {
    /* ignore */
  }
}

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => readStored(TOKEN_KEY))
  const [user, setUser] = useState(() => readUser())

  const isAuthenticated = !!token

  const applyAuth = useCallback((res) => {
    setToken(res.accessToken)
    setUser(res.user)
    persistSession(res.accessToken, res.user)
    return res
  }, [])

  const register = useCallback((payload) => authService.register(payload), [])

  const verifyOtp = useCallback(
    async (mobile, otp) => applyAuth(await authService.verifyOtp(mobile, otp)),
    [applyAuth],
  )

  const resendOtp = useCallback(
    (mobile, purpose) => authService.resendOtp(mobile, purpose),
    [],
  )

  const login = useCallback(
    async (mobile, password) => applyAuth(await authService.login(mobile, password)),
    [applyAuth],
  )

  const forgotPassword = useCallback((mobile) => authService.forgotPassword(mobile), [])

  const resetPassword = useCallback((payload) => authService.resetPassword(payload), [])

  const logout = useCallback(() => {
    setToken(null)
    setUser(null)
    persistSession(null, null)
  }, [])

  // Merge fresh profile fields (name/mobile/photo) into the stored session so
  // the navbar avatar and other UI stay in sync after an edit.
  const updateUser = useCallback((partial) => {
    setUser((prev) => {
      const next = { ...(prev || {}), ...partial }
      persistSession(readStored(TOKEN_KEY), next)
      return next
    })
  }, [])

  const value = {
    token,
    user,
    isAuthenticated,
    register,
    verifyOtp,
    resendOtp,
    login,
    forgotPassword,
    resetPassword,
    logout,
    updateUser,
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within AuthProvider')
  return ctx
}
