import { createContext, useContext } from 'react';

// The context object and its hook live here, the JobProvider component in JobContext.jsx:
// React Fast Refresh can only hot-reload files that export nothing but components.
export const JobContext = createContext();

export const useJobs = () => {
  const context = useContext(JobContext);
  if (!context) {
    throw new Error('useJobs must be used within a JobProvider');
  }
  return context;
};
