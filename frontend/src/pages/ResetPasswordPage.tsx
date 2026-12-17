import { useState, type FormEvent } from 'react';
import { KeyRound } from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { authService } from '../services/authService';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') || '');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSuccessMsg(null);
    setErrorMsg(null);
    setFieldErrors(undefined);

    if (newPassword !== confirmPassword) {
      setErrorMsg('Passwords do not match.');
      return;
    }

    setIsSubmitting(true);
    try {
      const response = await authService.resetPassword(token.trim(), newPassword);
      setSuccessMsg(response.message || 'Password reset successfully.');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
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
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Reset Password</h1>
        <p className="text-sm text-slate-600">
          Provide your single-use reset token and choose a strong new password.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="mt-6 space-y-4">
        {errorMsg ? (
          <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
        ) : null}
        {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

        <div>
          <label htmlFor="rp-token" className="block text-xs font-semibold text-slate-700">
            Reset Token *
          </label>
          <input
            id="rp-token"
            type="text"
            required
            value={token}
            onChange={(e) => setToken(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div>
          <label htmlFor="rp-pwd" className="block text-xs font-semibold text-slate-700">
            New Password *
          </label>
          <input
            id="rp-pwd"
            type="password"
            required
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div>
          <label htmlFor="rp-confirm" className="block text-xs font-semibold text-slate-700">
            Confirm New Password *
          </label>
          <input
            id="rp-confirm"
            type="password"
            required
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700 disabled:opacity-60"
        >
          <KeyRound className="h-4 w-4" aria-hidden="true" />
          {isSubmitting ? 'Resetting Password...' : 'Reset Password'}
        </button>
      </form>

      <p className="mt-5 text-center text-xs text-slate-600">
        <Link to="/login" className="font-semibold text-brand-600 hover:underline">
          Proceed to Login
        </Link>
      </p>
    </div>
  );
}
