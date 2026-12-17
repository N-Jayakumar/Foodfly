import { useState, type FormEvent } from 'react';
import { Mail } from 'lucide-react';
import { Link } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { authService } from '../services/authService';
import type { ForgotPasswordResponse } from '../types/auth';
import { parseApiError } from '../utils/errorParser';

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [result, setResult] = useState<ForgotPasswordResponse | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setResult(null);
    setIsSubmitting(true);

    try {
      const response = await authService.forgotPassword(email.trim());
      setResult(response.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-md rounded-3xl border border-slate-200/90 bg-white p-7 shadow-card sm:p-8">
      <div className="space-y-1.5">
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          Account Recovery
        </p>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Forgot Password</h1>
        <p className="text-sm text-slate-600">
          Enter your registered email to generate a secure, single-use password reset token.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="mt-6 space-y-4">
        {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}

        {result ? (
          <div className="space-y-3 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-950">
            <p className="font-semibold">
              Delivery Mode: <span className="font-mono">{result.deliveryMode}</span> &bull; Email Sent:{' '}
              {result.emailDispatched ? 'Yes' : 'No'}
            </p>
            <p>{result.notice}</p>
            {result.devResetToken ? (
              <div className="space-y-2 rounded-xl bg-white p-3 border border-amber-200">
                <p className="font-semibold text-slate-700">Development-Only Reset Token:</p>
                <p className="break-all font-mono text-[11px] text-slate-900">
                  {result.devResetToken}
                </p>
                <Link
                  to={`/reset-password?token=${encodeURIComponent(result.devResetToken)}`}
                  className="inline-block font-semibold text-brand-600 hover:underline"
                >
                  Continue to Reset Password &rarr;
                </Link>
              </div>
            ) : null}
          </div>
        ) : null}

        <div>
          <label htmlFor="fp-email" className="block text-xs font-semibold text-slate-700">
            Registered Email *
          </label>
          <input
            id="fp-email"
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="name@example.com"
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700 disabled:opacity-60"
        >
          <Mail className="h-4 w-4" aria-hidden="true" />
          {isSubmitting ? 'Generating Reset Token...' : 'Request Password Reset'}
        </button>
      </form>

      <div className="mt-5 flex items-center justify-between text-xs text-slate-600">
        <Link to="/login" className="font-semibold text-brand-600 hover:underline">
          Back to Login
        </Link>
        <Link to="/reset-password" className="font-semibold text-slate-700 hover:underline">
          Already have a token?
        </Link>
      </div>
    </div>
  );
}
