import { useState, type FormEvent } from 'react';
import { KeyRound } from 'lucide-react';
import { profileService } from '../services/profileService';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';
import { FormAlert } from './FormAlert';

export function ChangePasswordCard() {
  const [currentPassword, setCurrentPassword] = useState('');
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
      setErrorMsg('New password and confirmation do not match.');
      return;
    }

    setIsSubmitting(true);
    try {
      const response = await profileService.changePassword({
        currentPassword,
        newPassword,
      });
      setSuccessMsg(response.message || 'Password updated successfully.');
      setCurrentPassword('');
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
    <form
      onSubmit={handleSubmit}
      className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-5"
    >
      <div className="border-b border-slate-100 pb-4">
        <h2 className="text-lg font-bold text-slate-900">Change Password</h2>
        <p className="text-xs text-slate-500">
          Minimum 8 characters with uppercase, lowercase, number, and special character.
        </p>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div>
          <label htmlFor="pwd-current" className="block text-xs font-semibold text-slate-700">
            Current Password *
          </label>
          <input
            id="pwd-current"
            type="password"
            required
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div>
          <label htmlFor="pwd-new" className="block text-xs font-semibold text-slate-700">
            New Password *
          </label>
          <input
            id="pwd-new"
            type="password"
            required
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div>
          <label htmlFor="pwd-confirm" className="block text-xs font-semibold text-slate-700">
            Confirm New Password *
          </label>
          <input
            id="pwd-confirm"
            type="password"
            required
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>
      </div>

      <div className="flex justify-end">
        <button
          type="submit"
          disabled={isSubmitting}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-5 py-2.5 text-sm font-semibold text-slate-800 transition hover:bg-slate-50 disabled:opacity-60"
        >
          <KeyRound className="h-4 w-4 text-brand-600" aria-hidden="true" />
          {isSubmitting ? 'Updating Password...' : 'Update Password'}
        </button>
      </div>
    </form>
  );
}
