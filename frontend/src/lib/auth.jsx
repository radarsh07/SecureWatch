import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api, setSignedOutHandler } from './api.js'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [expired, setExpired] = useState(false)

  useEffect(() => {
    // The first check may simply find nobody signed in, so the handler is attached afterwards.
    api
      .get('/auth/me')
      .then(setUser)
      .catch(() => {})
      .finally(() => {
        setLoading(false)
        setSignedOutHandler(() => {
          setUser((current) => {
            if (current) setExpired(true)
            return null
          })
        })
      })
  }, [])

  const login = useCallback(async (username, password) => {
    const signedIn = await api.post('/auth/login', { username, password })
    setExpired(false)
    setUser(signedIn)
  }, [])

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout')
    } catch (error) {
      if (error.status !== 401) throw error
    }
    setExpired(false)
    setUser(null)
  }, [])

  const value = useMemo(
    () => ({ user, loading, expired, login, logout, setUser, isAdmin: user?.role === 'ADMIN' }),
    [user, loading, expired, login, logout],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
