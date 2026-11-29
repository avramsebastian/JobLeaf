import httpClient from '../config/httpClient';
import { API_ENDPOINTS } from '../config/api';

/**
 * Asks the backend to open a Stripe Checkout page for Premium (10 EUR, one-time).
 * @returns the URL of Stripe's payment page; the browser is sent there
 */
export const startPremiumCheckout = async () => {
  const response = await httpClient.post(API_ENDPOINTS.PREMIUM_CHECKOUT);
  return response.data.checkoutUrl;
};

/**
 * After Stripe sent the user back: the backend checks the payment with Stripe and turns Premium on.
 * @param {string} sessionId - The session_id Stripe added to the success URL
 * @returns the updated user (premium: true)
 */
export const confirmPremiumPayment = async (sessionId) => {
  const response = await httpClient.post(API_ENDPOINTS.PREMIUM_CONFIRM, { sessionId });
  return response.data;
};
