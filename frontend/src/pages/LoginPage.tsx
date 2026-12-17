import { useEffect, useState, type FormEvent } from 'react';
import { Eye, EyeOff, LogIn } from 'lucide-react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { FoodFlyLogo } from '../components/FoodFlyLogo';
import { FormAlert } from '../components/FormAlert';
import { getDefaultRouteForRoles, useAuth } from '../context/AuthContext';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

export function LoginPage() {
  const { user, isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const stateFrom = (location.state as { from?: string; registeredNotice?: string } | null) || null;

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  useEffect(() => {
    if (isAuthenticated && user) {
      navigate(getDefaultRouteForRoles(user.roles, user.status), { replace: true });
    }
  }, [isAuthenticated, user, navigate]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setFieldErrors(undefined);

    if (!email.trim() || !password) {
      setErrorMsg('Email and password are required.');
      return;
    }

    setIsSubmitting(true);
    try {
      const loggedInUser = await login(email.trim(), password);
      const target =
        stateFrom?.from && stateFrom.from !== '/login'
          ? stateFrom.from
          : getDefaultRouteForRoles(loggedInUser.roles, loggedInUser.status);
      navigate(target, { replace: true });
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="mx-auto flex min-h-[68vh] max-w-md flex-col justify-center">
      <div className="ff-card p-7 sm:p-8">
        <div className="flex flex-col items-center text-center space-y-2.5">
          <FoodFlyLogo alt="FoodFly logo" size="lg" />
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Sign in to FoodFly</h1>
        </div>

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          {stateFrom?.registeredNotice ? (
            <FormAlert variant="success" message={stateFrom.registeredNotice} />
          ) : null}
          {errorMsg ? (
            <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
          ) : null}

          <div>
            <label htmlFor="login-email" className="block text-xs font-semibold text-slate-700">
              Email Address
            </label>
            <input
              id="login-email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="name@example.com"
              className="ff-input mt-1.5"
            />
          </div>

          <div>
            <div className="flex items-center justify-between">
              <label htmlFor="login-password" className="block text-xs font-semibold text-slate-700">
                Password *
              </label>
              <Link
                to="/forgot-password"
                className="text-xs font-semibold text-brand-600 hover:text-brand-700"
              >
                Forgot password?
              </Link>
            </div>
            <div className="relative mt-1.5">
              <input
                id="login-password"
                type={showPassword ? 'text' : 'password'}
                required
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="ff-input pr-10"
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

          <button type="submit" disabled={isSubmitting} className="ff-btn-primary w-full">
            <LogIn className="h-4 w-4" aria-hidden="true" />
            {isSubmitting ? 'Signing In...' : 'Sign In'}
          </button>
        </form>

        <div className="mt-6 border-t border-slate-100 pt-4 text-center text-xs text-slate-600 space-y-2">
          <p>
            New to FoodFly?{' '}
            <Link to="/register/customer" className="font-semibold text-brand-600 hover:underline">
              Create an account
            </Link>
          </p>
          <div className="flex flex-wrap justify-center gap-4 text-[11px] text-slate-500">
            <Link to="/register/restaurant" className="hover:text-brand-600 hover:underline">
              Partner Restaurant
            </Link>
            <Link to="/register/delivery" className="hover:text-brand-600 hover:underline">
              Delivery Partner
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
