import { useEffect, useState, type FormEvent } from 'react';
import { Save } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { profileService } from '../services/profileService';
import type { FieldValidationError } from '../types/api';
import type { RoleCode, UserProfileSummary } from '../types/auth';
import { parseApiError } from '../utils/errorParser';
import { AccountStatusBadge } from './AccountStatusBadge';
import { FormAlert } from './FormAlert';

interface ProfileEditorCardProps {
  user: UserProfileSummary;
  portalRole: RoleCode;
}

export function ProfileEditorCard({ user, portalRole }: ProfileEditorCardProps) {
  const { setUserSummary } = useAuth();

  const [fullName, setFullName] = useState(user.fullName || '');
  const [phone, setPhone] = useState(user.phone || '');
  const [avatarUrl, setAvatarUrl] = useState(user.avatarUrl || '');
  const [preferredLanguage, setPreferredLanguage] = useState<'en' | 'ta' | 'hi'>(
    (user.preferredLanguage as 'en' | 'ta' | 'hi') || 'en'
  );
  const [dietaryPreference, setDietaryPreference] = useState(user.dietaryPreference || '');
  const [businessName, setBusinessName] = useState(user.businessName || '');
  const [fssaiLicenseNumber, setFssaiLicenseNumber] = useState(user.fssaiLicenseNumber || '');
  const [vehicleType, setVehicleType] = useState<'' | 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV'>(
    (user.vehicleType as '' | 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV') || ''
  );
  const [vehicleNumber, setVehicleNumber] = useState(user.vehicleNumber || '');
  const [drivingLicenseNumber, setDrivingLicenseNumber] = useState(
    user.drivingLicenseNumber || ''
  );

  const [isSaving, setIsSaving] = useState(false);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  useEffect(() => {
    setFullName(user.fullName || '');
    setPhone(user.phone || '');
    setAvatarUrl(user.avatarUrl || '');
    setPreferredLanguage((user.preferredLanguage as 'en' | 'ta' | 'hi') || 'en');
    setDietaryPreference(user.dietaryPreference || '');
    setBusinessName(user.businessName || '');
    setFssaiLicenseNumber(user.fssaiLicenseNumber || '');
    setVehicleType((user.vehicleType as '' | 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV') || '');
    setVehicleNumber(user.vehicleNumber || '');
    setDrivingLicenseNumber(user.drivingLicenseNumber || '');
  }, [user]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSuccessMsg(null);
    setErrorMsg(null);
    setFieldErrors(undefined);

    if (fullName.trim().length < 2) {
      setErrorMsg('Full name must be at least 2 characters.');
      return;
    }

    const cleanedPhone = phone.trim();
    if (!/^(\+91)?[6-9]\d{9}$/.test(cleanedPhone)) {
      setErrorMsg('Enter a valid 10-digit Indian mobile number (e.g. +919876543210).');
      return;
    }

    setIsSaving(true);
    try {
      const response = await profileService.updateMyProfile({
        fullName: fullName.trim(),
        phone: phone.trim(),
        avatarUrl: avatarUrl.trim(),
        preferredLanguage,
        dietaryPreference: dietaryPreference.trim() || undefined,
        businessName: portalRole === 'RESTAURANT_OWNER' ? businessName.trim() : undefined,
        fssaiLicenseNumber:
          portalRole === 'RESTAURANT_OWNER' ? fssaiLicenseNumber.trim() : undefined,
        vehicleType: portalRole === 'DELIVERY_PARTNER' ? vehicleType : undefined,
        vehicleNumber: portalRole === 'DELIVERY_PARTNER' ? vehicleNumber.trim() : undefined,
        drivingLicenseNumber:
          portalRole === 'DELIVERY_PARTNER' ? drivingLicenseNumber.trim() : undefined,
      });
      setUserSummary(response.data);
      setSuccessMsg(response.message || 'Profile updated successfully.');
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <form
      onSubmit={handleSubmit}
      className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 pb-4">
        <div>
          <h2 className="text-lg font-bold text-slate-900">Personal &amp; Portal Details</h2>
          <p className="text-xs text-slate-500">
            Email: <span className="font-mono text-slate-700">{user.email}</span> &bull; Role:{' '}
            <span className="font-semibold text-slate-700">{user.roles.join(', ')}</span>
          </p>
        </div>
        <AccountStatusBadge status={user.status} />
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div>
          <label htmlFor="profile-full-name" className="block text-xs font-semibold text-slate-700">
            Full Name *
          </label>
          <input
            id="profile-full-name"
            type="text"
            required
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div>
          <label htmlFor="profile-phone" className="block text-xs font-semibold text-slate-700">
            Mobile Number (+91) *
          </label>
          <input
            id="profile-phone"
            type="tel"
            required
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            placeholder="+919876543210"
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        <div>
          <label htmlFor="profile-language" className="block text-xs font-semibold text-slate-700">
            Preferred Language
          </label>
          <select
            id="profile-language"
            value={preferredLanguage}
            onChange={(e) => setPreferredLanguage(e.target.value as 'en' | 'ta' | 'hi')}
            className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          >
            <option value="en">English (en)</option>
            <option value="ta">Tamil (ta)</option>
            <option value="hi">Hindi (hi)</option>
          </select>
        </div>

        <div>
          <label htmlFor="profile-avatar" className="block text-xs font-semibold text-slate-700">
            Profile Image URL
          </label>
          <input
            id="profile-avatar"
            type="url"
            value={avatarUrl}
            onChange={(e) => setAvatarUrl(e.target.value)}
            placeholder="https://example.com/avatar.jpg"
            className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
          />
        </div>

        {portalRole === 'CUSTOMER' ? (
          <div className="sm:col-span-2">
            <label htmlFor="profile-dietary" className="block text-xs font-semibold text-slate-700">
              Dietary Preference
            </label>
            <select
              id="profile-dietary"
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
        ) : null}

        {portalRole === 'RESTAURANT_OWNER' ? (
          <>
            <div>
              <label htmlFor="owner-business" className="block text-xs font-semibold text-slate-700">
                Restaurant / Business Name
              </label>
              <input
                id="owner-business"
                type="text"
                value={businessName}
                onChange={(e) => setBusinessName(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
              />
            </div>
            <div>
              <label htmlFor="owner-fssai" className="block text-xs font-semibold text-slate-700">
                FSSAI License Number (14 digits)
              </label>
              <input
                id="owner-fssai"
                type="text"
                value={fssaiLicenseNumber}
                disabled={user.status !== 'PENDING_APPROVAL'}
                onChange={(e) => setFssaiLicenseNumber(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm disabled:bg-slate-100 disabled:text-slate-500 focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
              />
            </div>
          </>
        ) : null}

        {portalRole === 'DELIVERY_PARTNER' ? (
          <>
            <div>
              <label htmlFor="partner-vehicle-type" className="block text-xs font-semibold text-slate-700">
                Vehicle Type
              </label>
              <select
                id="partner-vehicle-type"
                value={vehicleType}
                onChange={(e) =>
                  setVehicleType(e.target.value as '' | 'BIKE' | 'SCOOTER' | 'BICYCLE' | 'EV')
                }
                className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
              >
                <option value="BIKE">Bike</option>
                <option value="SCOOTER">Scooter</option>
                <option value="EV">Electric Two-Wheeler</option>
                <option value="BICYCLE">Bicycle</option>
              </select>
            </div>
            <div>
              <label htmlFor="partner-vehicle-num" className="block text-xs font-semibold text-slate-700">
                Vehicle Number
              </label>
              <input
                id="partner-vehicle-num"
                type="text"
                value={vehicleNumber}
                onChange={(e) => setVehicleNumber(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
              />
            </div>
            <div className="sm:col-span-2">
              <label htmlFor="partner-dl" className="block text-xs font-semibold text-slate-700">
                Driving License Number
              </label>
              <input
                id="partner-dl"
                type="text"
                value={drivingLicenseNumber}
                disabled={user.status !== 'PENDING_APPROVAL'}
                onChange={(e) => setDrivingLicenseNumber(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm disabled:bg-slate-100 disabled:text-slate-500 focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
              />
            </div>
          </>
        ) : null}
      </div>

      <div className="flex justify-end">
        <button
          type="submit"
          disabled={isSaving}
          className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700 disabled:opacity-60"
        >
          <Save className="h-4 w-4" aria-hidden="true" />
          {isSaving ? 'Saving Changes...' : 'Save Profile'}
        </button>
      </div>
    </form>
  );
}
