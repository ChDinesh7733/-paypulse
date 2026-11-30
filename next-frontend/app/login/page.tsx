'use client';

import React, { useState } from 'react';
import axios from 'axios';
import { useRouter } from 'next/navigation';
import { startAuthentication, startRegistration } from '@simplewebauthn/browser';

const API_BASE = 'http://localhost:5000/api/auth';

export default function LoginPage() {
  const router = useRouter();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [saveDetails, setSaveDetails] = useState(true);
  const [isLoading, setIsLoading] = useState(false);
  const [isPasskeyLoading, setIsPasskeyLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [statusMessage, setStatusMessage] = useState('');

  // 1. Standard Email/Password Authenticate
  const handleStandardLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsLoading(true);
    setErrorMessage('');
    setStatusMessage('');

    try {
      const response = await axios.post(
        `${API_BASE}/login`,
        { email, password, saveDetails },
        { withCredentials: true }
      );

      if (response.data.success) {
        setStatusMessage('Authentication verified. Redirecting to enclave...');
        setTimeout(() => router.push('/dashboard'), 400);
      }
    } catch (err: any) {
      setErrorMessage(
        err.response?.data?.error || 'Authentication rejected. Verify institutional credentials.'
      );
    } finally {
      setIsLoading(false);
    }
  };

  // 2. Passkey / Fingerprint Authentication
  const handlePasskeyLogin = async () => {
    if (!email) {
      setErrorMessage('Please enter your institutional email to initiate passkey assertion.');
      return;
    }

    setIsPasskeyLoading(true);
    setErrorMessage('');
    setStatusMessage('Querying WebAuthn relying party options...');

    try {
      let optionsResponse;
      try {
        optionsResponse = await axios.post(
          `${API_BASE}/passkey/login/start`,
          { email },
          { withCredentials: true }
        );
      } catch (startErr: any) {
        if (startErr.response?.status === 404) {
          setStatusMessage('No passkey found on account. Initializing enrollment...');
          const regOptions = await axios.post(
            `${API_BASE}/passkey/register/start`,
            { email },
            { withCredentials: true }
          );

          const regAttestation = await startRegistration(regOptions.data);
          await axios.post(
            `${API_BASE}/passkey/register/finish`,
            { email, body: regAttestation },
            { withCredentials: true }
          );

          setStatusMessage('Passkey registered! Authenticating session...');
          optionsResponse = await axios.post(
            `${API_BASE}/passkey/login/start`,
            { email },
            { withCredentials: true }
          );
        } else {
          throw startErr;
        }
      }

      setStatusMessage('Touch fingerprint sensor or present FaceID authenticator...');
      const authAssertion = await startAuthentication(optionsResponse.data);

      const finishResponse = await axios.post(
        `${API_BASE}/passkey/login/finish`,
        { email, body: authAssertion },
        { withCredentials: true }
      );

      if (finishResponse.data.success) {
        setStatusMessage('Biometric signature validated. Entering settlement enclave...');
        setTimeout(() => router.push('/dashboard'), 400);
      }
    } catch (err: any) {
      console.error('Passkey authentication error:', err);
      setErrorMessage(
        err.response?.data?.error ||
          err.message ||
          'Passkey authentication was cancelled or rejected by hardware.'
      );
    } finally {
      setIsPasskeyLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-950 px-4 py-12 relative overflow-hidden">
      <div className="absolute inset-0 bg-[radial-gradient(#1e293b_1px,transparent_1px)] [background-size:24px_24px] opacity-40 pointer-events-none" />

      <div className="w-full max-w-md bg-slate-900/80 backdrop-blur-xl rounded-2xl border border-slate-800/90 shadow-2xl p-8 relative z-10">
        <div className="mb-8">
          <div className="flex items-center gap-2 mb-3">
            <div className="w-8 h-8 rounded-lg bg-cyan-500/10 border border-cyan-500/30 flex items-center justify-center text-cyan-400 font-bold text-sm">
              PP
            </div>
            <span className="text-xs font-mono uppercase tracking-wider text-cyan-400 font-semibold px-2 py-0.5 rounded bg-cyan-950/60 border border-cyan-800/50">
              Enclave v2.4 · IAM
            </span>
          </div>
          <h1 className="text-2xl font-bold text-white tracking-tight">PayPulse Settlement</h1>
          <p className="text-sm text-slate-400 mt-1">Authorized Institutional Operator Login</p>
        </div>

        {errorMessage && (
          <div className="mb-5 p-3.5 bg-red-500/10 border border-red-500/30 rounded-xl flex items-start gap-3 text-red-400 text-sm">
            <svg className="w-5 h-5 flex-shrink-0 mt-0.5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
            </svg>
            <span>{errorMessage}</span>
          </div>
        )}

        {statusMessage && !errorMessage && (
          <div className="mb-5 p-3.5 bg-cyan-500/10 border border-cyan-500/30 rounded-xl flex items-start gap-3 text-cyan-300 text-sm animate-pulse">
            <svg className="w-5 h-5 flex-shrink-0 mt-0.5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
            </svg>
            <span>{statusMessage}</span>
          </div>
        )}

        <form onSubmit={handleStandardLogin} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-300 uppercase tracking-wider mb-1.5">
              Operator Email
            </label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="operator@paypulse.finance"
              required
              className="w-full bg-slate-950/80 border border-slate-700/80 rounded-xl px-3.5 py-2.5 text-white placeholder-slate-500 text-sm transition focus:outline-none focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-300 uppercase tracking-wider mb-1.5">
              Password
            </label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••••••"
              required
              className="w-full bg-slate-950/80 border border-slate-700/80 rounded-xl px-3.5 py-2.5 text-white placeholder-slate-500 text-sm transition focus:outline-none focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500"
            />
          </div>

          <div className="flex items-center justify-between pt-1">
            <label className="flex items-center gap-2 cursor-pointer select-none">
              <input
                type="checkbox"
                checked={saveDetails}
                onChange={(e) => setSaveDetails(e.target.checked)}
                className="w-4 h-4 rounded border-slate-700 bg-slate-950 text-cyan-500 focus:ring-cyan-500 focus:ring-offset-slate-900 accent-cyan-500"
              />
              <span className="text-xs text-slate-400">Save my details for 7 days</span>
            </label>

            <span className="text-xs text-slate-500 hover:text-cyan-400 transition cursor-pointer">
              Forgot Key?
            </span>
          </div>

          <button
            type="submit"
            disabled={isLoading}
            className="w-full mt-2 bg-cyan-600 hover:bg-cyan-500 disabled:bg-cyan-800 disabled:cursor-not-allowed text-white font-semibold py-2.5 px-4 rounded-xl text-sm transition duration-150 shadow-lg shadow-cyan-900/30 flex items-center justify-center gap-2"
          >
            {isLoading ? (
              <>
                <svg className="animate-spin h-4 w-4 text-white" viewBox="0 0 24 24" fill="none">
                  <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                  <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
                </svg>
                <span>Authenticating...</span>
              </>
            ) : (
              <span>Authenticate &rarr;</span>
            )}
          </button>
        </form>

        <div className="relative my-6">
          <div className="absolute inset-0 flex items-center">
            <div className="w-full border-t border-slate-800" />
          </div>
          <div className="relative flex justify-center text-xs uppercase">
            <span className="bg-slate-900 px-3 text-slate-500 font-mono">OR ENCLAVE BIOMETRICS</span>
          </div>
        </div>

        <button
          type="button"
          onClick={handlePasskeyLogin}
          disabled={isPasskeyLoading}
          className="w-full border border-slate-700/80 hover:border-cyan-500/60 bg-slate-950/60 hover:bg-slate-800/80 text-slate-200 font-medium py-2.5 px-4 rounded-xl text-sm transition duration-150 flex items-center justify-center gap-2.5"
        >
          <svg
            className="w-5 h-5 text-cyan-400"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.8"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <path d="M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4" />
            <path d="M14 13.12c0 2.38 0 6.38-1 8.88" />
            <path d="M17.29 21.02c.12-.6.43-2.3.43-3.02 0-2.61-1.07-5.06-2.82-6.84a9.98 9.98 0 0 0-7.07-2.92c-.37 0-.74.02-1.11.06" />
            <path d="M2 10.87A8 8 0 0 1 14 3.73" />
            <path d="M22 13.29a10 10 0 0 0-1.71-5.11" />
            <path d="M6 14.28c0 1.94-.12 3.86-.34 5.72" />
          </svg>
          <span>{isPasskeyLoading ? 'Awaiting Sensor Touch...' : 'Sign in with Passkey / Fingerprint'}</span>
        </button>

        <p className="mt-8 text-center text-xs text-slate-600 font-mono">
          TLS 1.3 &middot; WebAuthn Level 3 &middot; Demo Environment &middot; No real funds
        </p>
      </div>
    </div>
  );
}