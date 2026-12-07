import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react'
import { apiGet, apiPostForm, apiPostJson, apiPostMultipart, ensureCsrf } from '../api/client'
import type { AuthResponse, UserProfile } from '../types'

interface AuthContextValue {
  user: UserProfile | null
  loading: boolean
  login: (email: string, password: string) => Promise<UserProfile>
  register: (data: Record<string, string>, file?: File) => Promise<AuthResponse>
  verifyOtp: (email: string, otp: string) => Promise<AuthResponse>
  resendOtp: (email: string) => Promise<AuthResponse>
  logout: () => Promise<void>
  refresh: () => Promise<void>
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null)
  const [loading, setLoading] = useState(true)

  const refresh = useCallback(async () => {
    try {
      const u = await apiGet<UserProfile>('/api/auth/user')
      setUser(u)
    } catch {
      setUser(null)
    }
  }, [])

  useEffect(() => {
    let mounted = true
    ;(async () => {
      await ensureCsrf()
      await refresh()
      if (mounted) setLoading(false)
    })()
    return () => {
      mounted = false
    }
  }, [refresh])

  const login = async (email: string, password: string): Promise<UserProfile> => {
    await apiPostForm<AuthResponse>('/api/auth/login', { email, password })
    const authenticatedUser = await apiGet<UserProfile>('/api/auth/user')
    setUser(authenticatedUser)
    return authenticatedUser
  }

  const register = async (data: Record<string, string>, file?: File): Promise<AuthResponse> => {
    if (file) {
      const formData = new FormData()
      formData.append('fullName', data.fullName)
      formData.append('email', data.email)
      formData.append('phone', data.phone)
      formData.append('password', data.password)
      formData.append('confirmPassword', data.confirmPassword)
      formData.append('drivingLicense', file)
      return apiPostMultipart<AuthResponse>('/api/auth/register', formData)
    }
    return apiPostJson<AuthResponse>('/api/auth/register', data)
  }

  const verifyOtp = (email: string, otp: string) =>
    apiPostJson<AuthResponse>('/api/auth/verify-otp', { email, otp })

  const resendOtp = (email: string) =>
    apiPostJson<AuthResponse>('/api/auth/resend-otp', { email })

  const logout = async () => {
    try {
      await apiPostForm('/api/auth/logout', {})
    } catch {
      // ignore
    }
    setUser(null)
  }

  return (
    <AuthContext.Provider
      value={{ user, loading, login, register, verifyOtp, resendOtp, logout, refresh }}
    >
      {children}
    </AuthContext.Provider>
  )
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
