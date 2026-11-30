import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/useAuth';
import { confirmPremiumPayment } from '../services/paymentService';
import PremiumBadge from '../components/PremiumBadge';

/**
 * Stripe sends the job seeker here after paying, with ?session_id=cs_...
 * The page does not trust that address: it asks the backend, which asks Stripe whether the payment really happened.
 */
const PremiumSuccess = () => {
  const [searchParams] = useSearchParams();
  const sessionId = searchParams.get('session_id');
  const { markPremium } = useAuth();
  const [status, setStatus] = useState(sessionId ? 'checking' : 'error');
  const [error, setError] = useState(sessionId ? null : 'No payment to confirm.');
  // <StrictMode> runs effects twice in development; one confirmation is enough (the backend would accept both)
  const confirmedRef = useRef(false);

  useEffect(() => {
    if (!sessionId || confirmedRef.current) return;
    confirmedRef.current = true;

    confirmPremiumPayment(sessionId)
      .then(() => {
        markPremium();
        setStatus('success');
      })
      .catch(err => {
        setError(err.response?.data?.detail || 'We could not confirm the payment.');
        setStatus('error');
      });
  }, [sessionId, markPremium]);

  return (
    <div className="min-h-[calc(100vh-5rem)] bg-gradient-to-br from-amber-50 via-white to-primary-50 dark:from-gray-900 dark:via-gray-800 dark:to-gray-900 py-16 px-4">
      <div className="max-w-xl mx-auto bg-white dark:bg-gray-800 rounded-3xl shadow-xl border-2 border-amber-200 dark:border-amber-700/50 p-8 md:p-10 text-center">
        {status === 'checking' && (
          <>
            <div className="w-14 h-14 border-4 border-amber-200 border-t-amber-500 rounded-full animate-spin mx-auto mb-6"></div>
            <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Confirming your payment...</h1>
          </>
        )}

        {status === 'success' && (
          <div className="animate-scaleIn">
            <div className="flex justify-center mb-6">
              <PremiumBadge className="w-24 h-24" />
            </div>
            <h1 className="text-3xl font-black text-gray-900 dark:text-white mb-3">Welcome to Premium!</h1>
            <p className="text-gray-600 dark:text-gray-300 mb-8">
              The payment went through. Your golden check now shows next to your name.
            </p>
            <Link to="/jobs" className="inline-flex px-6 py-3 rounded-xl font-semibold text-white bg-gradient-to-r from-primary-600 to-purple-600 hover:from-primary-700 hover:to-purple-700">
              Browse jobs
            </Link>
          </div>
        )}

        {status === 'error' && (
          <>
            <h1 className="text-2xl font-bold text-gray-900 dark:text-white mb-3">Payment not confirmed</h1>
            <p role="alert" className="text-red-600 dark:text-red-400 mb-8">{error}</p>
            <Link to="/premium" className="inline-flex px-6 py-3 rounded-xl font-semibold text-white bg-gradient-to-r from-amber-500 to-amber-600 hover:from-amber-600 hover:to-amber-700">
              Back to Premium
            </Link>
          </>
        )}
      </div>
    </div>
  );
};

export default PremiumSuccess;
