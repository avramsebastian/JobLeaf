import { createContext, useContext } from 'react'

// The context object and its hook live here, the ThemeProvider component in ThemeContext.jsx:
// React Fast Refresh can only hot-reload files that export nothing but components.
export const ThemeContext = createContext()

export const useTheme = () => {
  const context = useContext(ThemeContext)
  if (context === undefined) {
    throw new Error('useTheme must be used within a ThemeProvider')
  }
  return context
}
