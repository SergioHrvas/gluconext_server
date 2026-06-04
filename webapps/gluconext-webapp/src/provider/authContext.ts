import { createContext } from 'react';
import type { User } from '@/types/User';

export interface AuthContextValue {
  isAuthenticated: boolean;
  isLoading: boolean;
  login: () => Promise<void>;
  logout: () => Promise<void>;
  getToken: () => string | undefined;
  getUser: () => User | undefined;
}

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);
