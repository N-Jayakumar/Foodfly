import { useState, type FormEvent } from 'react';
import { Store } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { FoodFlyLogo } from '../components/FoodFlyLogo';
import { FormAlert } from '../components/FormAlert';
import { authService } from '../services/authService';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

export function RestaurantRegisterPage() {
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [businessName, setBusinessName] = useState('');
  const [fssaiLicenseNumber, setFssaiLicenseNumber] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setFieldErrors(undefined);

    if (password !== confirmPassword) {
      setErrorMsg('Password and confirmation do not match.');
      return;
    }

    setIsSubmitting(true);
    try {
      await authService.registerRestaurantOwner({
        fullName: fullName.trim(),
        businessName: businessName.trim(),
        fssaiLicenseNumber: fssaiLicenseNumber.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password,
      });
      navigate('/login', {
        state: {
          registeredNotice:
            'Restaurant owner registration submitted (status: PENDING_APPROVAL). Sign in to view onboarding status.',
        },
      });
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-lg rounded-3xl border border-slate-200/90 bg-white p-7 shadow-card sm:p-8">
      <div className="flex items-start gap-3.5">
        <FoodFlyLogo alt="FoodFly logo" size="md" />
        <div className="space-y-1">
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Restaurant Owner Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Partner Your Restaurant
          </h1>
          <p className="text-sm text-slate-600">
            New restaurant owner accounts start in <span className="font-semibold">PENDING_APPROVAL</span> until reviewed by a FoodFly Admin.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="mt-6 space-y-4">
        {errorMsg ? (
          <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
        ) : null}

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="owner-name" className="block text-xs font-semibold text-slate-700">
              Owner Full Name *
            </label>
            <input
              id="owner-name"
              type="text"
              required
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
          <div>
            <label htmlFor="owner-biz" className="block text-xs font-semibold text-slate-700">
              Restaurant / Business Name *
            </label>
            <input
              id="owner-biz"
              type="text"
              required
              value={businessName}
              onChange={(e) => setBusinessName(e.target.value)}
              placeholder="Madras Spice Kitchen"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>

        <div>
          <label htmlFor="owner-fssai" className="block text-xs font-semibold text-slate-700">
            FSSAI License Number (14 digits) *
          </label>
          <input
            id="owner-fssai"
            type="text"
            required
            value={fssaiLicenseNumber}
            onChange={(e) => setFssaiLicenseNumber(e.target.value)}
            placeholder="12423008000123"
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="owner-email" className="block text-xs font-semibold text-slate-700">
              Business Email *
            </label>
            <input
              id="owner-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
          <div>
            <label htmlFor="owner-phone" className="block text-xs font-semibold text-slate-700">
              Mobile Number (+91) *
            </label>
            <input
              id="owner-phone"
              type="tel"
              required
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="9876543211"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="owner-pwd" className="block text-xs font-semibold text-slate-700">
              Password *
            </label>
            <input
              id="owner-pwd"
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
          <div>
            <label htmlFor="owner-confirm" className="block text-xs font-semibold text-slate-700">
              Confirm Password *
            </label>
            <input
              id="owner-confirm"
              type="password"
              required
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700 disabled:opacity-60"
        >
          <Store className="h-4 w-4" aria-hidden="true" />
          {isSubmitting ? 'Submitting Onboarding...' : 'Submit Restaurant Registration'}
        </button>
      </form>

      <p className="mt-5 text-center text-xs text-slate-600">
        Already registered?{' '}
        <Link to="/login" className="font-semibold text-brand-600 hover:underline">
          Sign in here
        </Link>
      </p>
    </div>
  );
}
