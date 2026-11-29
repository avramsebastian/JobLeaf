import { createContext, useContext } from 'react';

// The context object and its hook live here, the JobsDataProvider component in JobsDataContext.jsx:
// React Fast Refresh can only hot-reload files that export nothing but components.
export const JobsDataContext = createContext();

export const useJobsData = () => {
  const context = useContext(JobsDataContext);
  if (!context) {
    throw new Error('useJobsData must be used within a JobsDataProvider');
  }
  return context;
};
