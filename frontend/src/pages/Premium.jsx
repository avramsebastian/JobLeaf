import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/useAuth';
import { startPremiumCheckout } from '../services/paymentService';
import PremiumBadge from '../components/PremiumBadge';

const BENEFITS = [
  'A golden check next to your name',
  'Pay once, keep it for good',
  'Support the development of JobLeaf',
];

/**
 * Upgrade page: explains Premium and sends the job seeker to Stripe's payment page.
 */
const Premium = () => {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const [isRedirecting, setIsRedirecting] = useState(false);
  const [error, setError] = useState(null);
  // Stripe sends the user back here with ?canceled=true when they leave the payment page without paying
  const canceled = searchParams.get('canceled') === 'true';

  const handleUpgrade = async () => {
    setIsRedirecting(true);
    setError(null);
    try {
      const checkoutUrl = await startPremiumCheckout();
      // Leave JobLeaf for Stripe's page; the card details are only ever typed there
      window.location.assign(checkoutUrl);
    } catch (err) {
      setError(err.response?.data?.detail || 'Could not open the payment page. Please try again.');
      setIsRedirecting(false);
    }
  };

  return (
    <div className="min-h-[calc(100vh-5rem)] bg-gradient-to-br from-amber-50 via-white to-primary-50 dark:from-gray-900 dark:via-gray-800 dark:to-gray-900 py-16 px-4">
      <div className="max-w-xl mx-auto bg-white dark:bg-gray-800 rounded-3xl shadow-xl border-2 border-amber-200 dark:border-amber-700/50 p-8 md:p-10 text-center animate-fadeInUp">
        <div className="flex justify-center mb-6">
          <PremiumBadge className="w-20 h-20" />
        </div>

        {user?.premium ? (
          <>
            <h1 className="text-3xl font-black text-gray-900 dark:text-white mb-3">You are Premium</h1>
            <p className="text-gray-600 dark:text-gray-300 mb-8">Thank you for supporting JobLeaf! Your golden check is active.</p>
            <Link to="/jobs" className="inline-flex px-6 py-3 rounded-xl font-semibold text-white bg-gradient-to-r from-primary-600 to-purple-600 hover:from-primary-700 hover:to-purple-700">
              Browse jobs
            </Link>
          </>
        ) : (
          <>
            <h1 className="text-3xl font-black text-gray-900 dark:text-white mb-3">Upgrade to Premium</h1>
            <p className="text-gray-600 dark:text-gray-300 mb-6">One payment, yours for good.</p>

            <div className="text-5xl font-black bg-gradient-to-r from-amber-500 to-amber-700 bg-clip-text text-transparent mb-1">10 €</div>
            <p className="text-sm text-gray-500 dark:text-gray-400 mb-8">one-time purchase, no subscription</p>

            <ul className="text-left space-y-3 mb-8">
              {BENEFITS.map(benefit => (
                <li key={benefit} className="flex items-start gap-3 text-gray-700 dark:text-gray-300">
                  <span className="text-amber-500 font-bold">✓</span>
                  {benefit}
                </li>
              ))}
            </ul>

            {/* Payments run in Stripe's test mode: real cards are refused and nothing is ever charged */}
            <div role="note" className="mb-6 p-4 rounded-xl border-2 border-amber-300 dark:border-amber-600 bg-amber-50 dark:bg-amber-900/20 text-left text-sm text-amber-900 dark:text-amber-200">
              <p className="font-bold mb-1">⚠️ Test mode: do not enter real card details</p>
              <p className="mb-2">
                This is a student project. Payments run in Stripe&apos;s test mode, no real money is charged and real
                cards will not work.
              </p>
              <p>
                To try it, use the test card <span className="font-mono font-semibold whitespace-nowrap">4242 4242 4242 4242</span>,
                any future date (e.g. <span className="font-mono">12/34</span>) and any CVC (e.g. <span className="font-mono">123</span>).
              </p>
            </div>

            {canceled && (
              <p className="mb-4 p-3 rounded-xl bg-gray-100 dark:bg-gray-700 text-gray-700 dark:text-gray-300 text-sm">
                The payment was canceled, nothing was charged.
              </p>
            )}
            {error && (
              <p role="alert" className="mb-4 p-3 rounded-xl bg-red-50 dark:bg-red-900/30 text-red-700 dark:text-red-300 text-sm">
                {error}
              </p>
            )}

            <button
              type="button"
              onClick={handleUpgrade}
              disabled={isRedirecting}
              className="w-full px-6 py-4 rounded-xl font-bold text-lg text-white bg-gradient-to-r from-amber-500 to-amber-600 hover:from-amber-600 hover:to-amber-700 shadow-lg shadow-amber-500/25 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              {isRedirecting ? 'Opening the payment page...' : 'Pay 10 € with Stripe'}
            </button>
            <p className="mt-4 text-xs text-gray-500 dark:text-gray-400">
              🔒 You pay on Stripe&apos;s secure page. JobLeaf never sees your card details.
            </p>
          </>
        )}
      </div>
    </div>
  );
};

export default Premium;
