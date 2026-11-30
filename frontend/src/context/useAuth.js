import { createContext, useContext } from 'react';

// The context object and its hook live here, the AuthProvider component in AuthContext.jsx:
// React Fast Refresh can only hot-reload files that export nothing but components.
export const AuthContext = createContext();

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
