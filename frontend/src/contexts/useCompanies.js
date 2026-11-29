import { createContext, useContext } from 'react'

// The context object and its hook live here, the CompaniesProvider component in CompaniesContext.jsx:
// React Fast Refresh can only hot-reload files that export nothing but components.
export const CompaniesContext = createContext()

export const useCompanies = () => {
  const context = useContext(CompaniesContext)
  if (!context) {
    throw new Error('useCompanies must be used within a CompaniesProvider')
  }
  return context
}
