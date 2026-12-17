import { useState, type FormEvent } from 'react';
import { Bike } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { FoodFlyLogo } from '../components/FoodFlyLogo';
import { FormAlert } from '../components/FormAlert';
import { authService } from '../services/authService';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

export function DeliveryRegisterPage() {
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [vehicleType, setVehicleType] = useState<'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV'>('BIKE');
  const [vehicleNumber, setVehicleNumber] = useState('');
  const [drivingLicenseNumber, setDrivingLicenseNumber] = useState('');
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
      await authService.registerDeliveryPartner({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        vehicleType,
        vehicleNumber: vehicleNumber.trim(),
        drivingLicenseNumber: drivingLicenseNumber.trim(),
        password,
      });
      navigate('/login', {
        state: {
          registeredNotice:
            'Delivery partner registration submitted (status: PENDING_APPROVAL). Sign in to check verification status.',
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
            Delivery Partner Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Register as a Delivery Partner
          </h1>
          <p className="text-sm text-slate-600">
            Delivery partner accounts remain <span className="font-semibold">PENDING_APPROVAL</span> until verified by an Admin.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="mt-6 space-y-4">
        {errorMsg ? (
          <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
        ) : null}

        <div>
          <label htmlFor="dp-name" className="block text-xs font-semibold text-slate-700">
            Full Name *
          </label>
          <input
            id="dp-name"
            type="text"
            required
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="dp-email" className="block text-xs font-semibold text-slate-700">
              Email Address *
            </label>
            <input
              id="dp-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
          <div>
            <label htmlFor="dp-phone" className="block text-xs font-semibold text-slate-700">
              Mobile Number (+91) *
            </label>
            <input
              id="dp-phone"
              type="tel"
              required
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="9876543212"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="dp-vtype" className="block text-xs font-semibold text-slate-700">
              Vehicle Type *
            </label>
            <select
              id="dp-vtype"
              value={vehicleType}
              onChange={(e) =>
                setVehicleType(e.target.value as 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV')
              }
              className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            >
              <option value="BIKE">Motorbike</option>
              <option value="SCOOTER">Scooter</option>
              <option value="EV">Electric Two-Wheeler</option>
              <option value="BICYCLE">Bicycle</option>
            </select>
          </div>
          <div>
            <label htmlFor="dp-vnum" className="block text-xs font-semibold text-slate-700">
              Vehicle Registration Number *
            </label>
            <input
              id="dp-vnum"
              type="text"
              required
              value={vehicleNumber}
              onChange={(e) => setVehicleNumber(e.target.value)}
              placeholder="TN09AB1234"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
        </div>

        <div>
          <label htmlFor="dp-dl" className="block text-xs font-semibold text-slate-700">
            Driving License Number *
          </label>
          <input
            id="dp-dl"
            type="text"
            required
            value={drivingLicenseNumber}
            onChange={(e) => setDrivingLicenseNumber(e.target.value)}
            placeholder="TN0920200012345"
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="dp-pwd" className="block text-xs font-semibold text-slate-700">
              Password *
            </label>
            <input
              id="dp-pwd"
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
            />
          </div>
          <div>
            <label htmlFor="dp-confirm" className="block text-xs font-semibold text-slate-700">
              Confirm Password *
            </label>
            <input
              id="dp-confirm"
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
          <Bike className="h-4 w-4" aria-hidden="true" />
          {isSubmitting ? 'Submitting Verification...' : 'Submit Partner Registration'}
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
