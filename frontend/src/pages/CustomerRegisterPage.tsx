import { useState, type FormEvent } from 'react';
import { Eye, EyeOff, UserPlus } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { FoodFlyLogo } from '../components/FoodFlyLogo';
import { FormAlert } from '../components/FormAlert';
import { authService } from '../services/authService';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

export function CustomerRegisterPage() {
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [dietaryPreference, setDietaryPreference] = useState('');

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
      await authService.registerCustomer({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password,
        dietaryPreference: dietaryPreference || undefined,
      });
      navigate('/login', {
        state: {
          registeredNotice: 'Customer account created successfully. Please sign in to continue.',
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
    <div className="mx-auto max-w-lg ff-card p-7 sm:p-8">
      <div className="flex items-center gap-3.5">
        <FoodFlyLogo alt="FoodFly logo" size="md" />
        <div className="space-y-1">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Create Customer Account
          </h1>
          <p className="text-sm text-slate-600">
            Join FoodFly to order from Chennai restaurants.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="mt-6 space-y-4">
        {errorMsg ? (
          <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
        ) : null}

        <div>
          <label htmlFor="cust-name" className="block text-xs font-semibold text-slate-700">
            Full Name *
          </label>
          <input
            id="cust-name"
            type="text"
            required
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            placeholder="Karthik Subramanian"
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="cust-email" className="block text-xs font-semibold text-slate-700">
              Email Address *
            </label>
            <input
              id="cust-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="karthik@example.com"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
          <div>
            <label htmlFor="cust-phone" className="block text-xs font-semibold text-slate-700">
              Mobile Number (+91) *
            </label>
            <input
              id="cust-phone"
              type="tel"
              required
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="9876543210"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>

        <div>
          <label htmlFor="cust-diet" className="block text-xs font-semibold text-slate-700">
            Dietary Preference (Optional)
          </label>
          <select
            id="cust-diet"
            value={dietaryPreference}
            onChange={(e) => setDietaryPreference(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          >
            <option value="">No preference</option>
            <option value="VEG">Vegetarian</option>
            <option value="NON_VEG">Non-Vegetarian</option>
            <option value="VEGAN">Vegan</option>
            <option value="EGGETARIAN">Eggetarian</option>
          </select>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="cust-pwd" className="block text-xs font-semibold text-slate-700">
              Password *
            </label>
            <div className="relative mt-1.5">
              <input
                id="cust-pwd"
                type={showPassword ? 'text' : 'password'}
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full rounded-xl border border-slate-300 pl-3.5 pr-10 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
              />
              <button
                type="button"
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                onClick={() => setShowPassword((prev) => !prev)}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-lg p-1 text-slate-400 hover:text-slate-700"
              >
                {showPassword ? (
                  <EyeOff className="h-4 w-4" aria-hidden="true" />
                ) : (
                  <Eye className="h-4 w-4" aria-hidden="true" />
                )}
              </button>
            </div>
          </div>
          <div>
            <label htmlFor="cust-confirm" className="block text-xs font-semibold text-slate-700">
              Confirm Password *
            </label>
            <input
              id="cust-confirm"
              type={showPassword ? 'text' : 'password'}
              required
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>
        <p className="text-[11px] text-slate-500">
          Use at least 8 characters with uppercase, lowercase, number, and symbol.
        </p>

        <button
          type="submit"
          disabled={isSubmitting}
          className="ff-btn-primary w-full"
        >
          <UserPlus className="h-4 w-4" aria-hidden="true" />
          {isSubmitting ? 'Creating Account...' : 'Create Customer Account'}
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
