import { createContext, useContext, useState, ReactNode, useCallback } from 'react';
import { User } from '../types';
import { authApi } from '../api/auth';

interface AuthContextType {
  user: User | null;
  login: (userInfo: User) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

// 从 localStorage 恢复用户信息
function loadUserFromStorage(): User | null {
  try {
    const raw = localStorage.getItem('userInfo');
    if (!raw) return null;
    const user: User = JSON.parse(raw);
    // 检查 token 是否过期
    if (user.expiresAt && Date.now() > user.expiresAt) {
      localStorage.clear();
      return null;
    }
    return user;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(loadUserFromStorage);

  const login = useCallback((userInfo: User) => {
    setUser(userInfo);
    localStorage.setItem('token', userInfo.token);
    localStorage.setItem('userInfo', JSON.stringify(userInfo));
  }, []);

  const logout = useCallback(async () => {
    try { await authApi.logout(); } catch { }
    setUser(null);
    localStorage.removeItem('token');
    localStorage.removeItem('userInfo');
  }, []);

  return (
    <AuthContext.Provider value={{ user, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
