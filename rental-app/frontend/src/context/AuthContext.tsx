import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react'
import { apiGet, apiPostForm, apiPostJson, ensureCsrf } from '../api/client'
import type { AuthResponse, UserProfile } from '../types'

interface AuthContextValue {
  user: UserProfile | null
  loading: boolean
  login: (email: string, password: string) => Promise<UserProfile>
  register: (data: Record<string, string>) => Promise<void>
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
    const res = await apiPostForm<AuthResponse>('/api/auth/login', { email, password })
    const u = res.user ?? (await apiGet<UserProfile>('/api/auth/user'))
    setUser(u)
    return u
  }

  const register = async (data: Record<string, string>) => {
    await apiPostJson<AuthResponse>('/api/auth/register', data)
  }

  const logout = async () => {
    try {
      await apiPostForm('/api/auth/logout', {})
    } catch {
      // ignore
    }
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, register, logout, refresh }}>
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
