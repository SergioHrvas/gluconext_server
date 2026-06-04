import { useEffect, useState, type ReactNode } from 'react';
import * as AuthService from '@/services/AuthService';
import { AuthContext } from '@/provider/authContext';

interface AuthProviderProps {
  config: AuthService.AuthConfig;
  children: ReactNode;
}

export function AuthProvider({ config, children }: AuthProviderProps) {
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    AuthService.initAuth(config)
      .then(setIsAuthenticated)
      .catch(() => setIsAuthenticated(false))
      .finally(() => setIsLoading(false));
  }, [config]);

  const login = async () => {
    await AuthService.login();
  };

  const logout = async () => {
    await AuthService.logout();
    setIsAuthenticated(false);
  };

  const getToken = () => AuthService.getToken();

  const getUser = () => AuthService.getUser();

  const value = {
    isAuthenticated,
    isLoading,
    login,
    logout,
    getToken,
    getUser,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
