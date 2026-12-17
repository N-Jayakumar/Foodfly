import { useEffect, useState, type FormEvent } from 'react';
import { Save } from 'lucide-react';
import { useNavigate, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { ImageUploadField } from '../components/ImageUploadField';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

export function RestaurantFormPage() {
  const { restaurantId } = useParams();
  const isEdit = Boolean(restaurantId);
  const numericId = restaurantId ? Number(restaurantId) : null;
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [logoUrl, setLogoUrl] = useState('');
  const [coverImageUrl, setCoverImageUrl] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [addressLine, setAddressLine] = useState('');
  const [locality, setLocality] = useState('Adyar');
  const [city, setCity] = useState('Chennai');
  const [state, setState] = useState('Tamil Nadu');
  const [postalCode, setPostalCode] = useState('600020');
  const [latitude, setLatitude] = useState('13.0067000');
  const [longitude, setLongitude] = useState('80.2572000');
  const [cuisinesText, setCuisinesText] = useState('South Indian, Chettinad');
  const [openingTime, setOpeningTime] = useState('08:00');
  const [closingTime, setClosingTime] = useState('23:00');
  const [estimatedPrepMinutes, setEstimatedPrepMinutes] = useState('25');
  const [minimumOrderAmount, setMinimumOrderAmount] = useState('149.00');
  const [submitForApproval, setSubmitForApproval] = useState(true);

  const [isLoading, setIsLoading] = useState(isEdit);
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  useEffect(() => {
    if (!isEdit || !numericId) return;
    let active = true;
    setIsLoading(true);
    restaurantOwnerService
      .getRestaurantDetail(numericId)
      .then((res) => {
        if (!active) return;
        const r = res.data.restaurant;
        setName(r.name);
        setDescription(r.description);
        setLogoUrl(r.logoUrl || '');
        setCoverImageUrl(r.coverImageUrl || '');
        setContactPhone(r.contactPhone);
        setContactEmail(r.contactEmail);
        setAddressLine(r.addressLine);
        setLocality(r.locality);
        setCity(r.city);
        setState(r.state);
        setPostalCode(r.postalCode);
        setLatitude(String(r.latitude));
        setLongitude(String(r.longitude));
        setCuisinesText(r.cuisineCategories.join(', '));
        setOpeningTime(r.openingTime.slice(0, 5));
        setClosingTime(r.closingTime.slice(0, 5));
        setEstimatedPrepMinutes(String(r.estimatedPrepMinutes));
        setMinimumOrderAmount(String(r.minimumOrderAmount));
        setSubmitForApproval(r.approvalStatus === 'PENDING_APPROVAL');
      })
      .catch((err) => {
        if (active) setErrorMsg(parseApiError(err).message);
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [isEdit, numericId]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSuccessMsg(null);
    setFieldErrors(undefined);

    const cuisines = cuisinesText
      .split(',')
      .map((c) => c.trim())
      .filter(Boolean);
    if (cuisines.length === 0) {
      setErrorMsg('Enter at least one cuisine category.');
      return;
    }

    setIsSaving(true);
    try {
      const payload = {
        name: name.trim(),
        description: description.trim(),
        logoUrl: logoUrl.trim() || undefined,
        coverImageUrl: coverImageUrl.trim() || undefined,
        contactPhone: contactPhone.trim(),
        contactEmail: contactEmail.trim(),
        addressLine: addressLine.trim(),
        locality: locality.trim(),
        city: city.trim(),
        state: state.trim(),
        postalCode: postalCode.trim(),
        latitude: Number(latitude),
        longitude: Number(longitude),
        cuisineCategories: cuisines,
        openingTime: openingTime.length === 5 ? `${openingTime}:00` : openingTime,
        closingTime: closingTime.length === 5 ? `${closingTime}:00` : closingTime,
        estimatedPrepMinutes: Number(estimatedPrepMinutes),
        minimumOrderAmount: Number(minimumOrderAmount),
        submitForApproval,
      };

      if (isEdit && numericId) {
        const res = await restaurantOwnerService.updateRestaurant(numericId, payload);
        setSuccessMsg(res.message);
      } else {
        await restaurantOwnerService.createRestaurant(payload);
        navigate('/restaurant/dashboard');
      }
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
    } finally {
      setIsSaving(false);
    }
  };

  if (isLoading) {
    return <div className="h-48 animate-pulse rounded-3xl border border-slate-200 bg-white" />;
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          Restaurant Owner Portal
        </p>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          {isEdit ? 'Edit Restaurant Profile & Images' : 'Create Restaurant Profile'}
        </h1>
      </div>

      {isEdit && numericId ? <OwnerRestaurantSubnav restaurantId={numericId} /> : null}

      <form
        onSubmit={handleSubmit}
        className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-5"
      >
        {errorMsg ? (
          <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
        ) : null}
        {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="rest-name" className="block text-xs font-semibold text-slate-700">
              Restaurant Name *
            </label>
            <input
              id="rest-name"
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="rest-cuisines" className="block text-xs font-semibold text-slate-700">
              Cuisine Categories (comma-separated) *
            </label>
            <input
              id="rest-cuisines"
              type="text"
              required
              value={cuisinesText}
              onChange={(e) => setCuisinesText(e.target.value)}
              placeholder="South Indian, Biryani, Chinese"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="rest-desc" className="block text-xs font-semibold text-slate-700">
              Description *
            </label>
            <textarea
              id="rest-desc"
              rows={3}
              required
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <ImageUploadField
            id="rest-logo"
            label="Restaurant Logo"
            folder="restaurants"
            value={logoUrl}
            onChange={setLogoUrl}
          />
          <ImageUploadField
            id="rest-cover"
            label="Cover Banner Image"
            folder="restaurants"
            value={coverImageUrl}
            onChange={setCoverImageUrl}
          />

          <div>
            <label htmlFor="rest-phone" className="block text-xs font-semibold text-slate-700">
              Contact Phone (+91) *
            </label>
            <input
              id="rest-phone"
              type="tel"
              required
              value={contactPhone}
              onChange={(e) => setContactPhone(e.target.value)}
              placeholder="9876543210"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="rest-email" className="block text-xs font-semibold text-slate-700">
              Contact Email *
            </label>
            <input
              id="rest-email"
              type="email"
              required
              value={contactEmail}
              onChange={(e) => setContactEmail(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="rest-addr" className="block text-xs font-semibold text-slate-700">
              Street Address *
            </label>
            <input
              id="rest-addr"
              type="text"
              required
              value={addressLine}
              onChange={(e) => setAddressLine(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="rest-locality" className="block text-xs font-semibold text-slate-700">
              Locality *
            </label>
            <input
              id="rest-locality"
              type="text"
              required
              value={locality}
              onChange={(e) => setLocality(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="rest-city" className="block text-xs font-semibold text-slate-700">
              City *
            </label>
            <input
              id="rest-city"
              type="text"
              required
              value={city}
              onChange={(e) => setCity(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="rest-state" className="block text-xs font-semibold text-slate-700">
              State *
            </label>
            <input
              id="rest-state"
              type="text"
              required
              value={state}
              onChange={(e) => setState(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="rest-pin" className="block text-xs font-semibold text-slate-700">
              Postal Code *
            </label>
            <input
              id="rest-pin"
              type="text"
              required
              value={postalCode}
              onChange={(e) => setPostalCode(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono"
            />
          </div>

          <div>
            <label htmlFor="rest-lat" className="block text-xs font-semibold text-slate-700">
              Latitude *
            </label>
            <input
              id="rest-lat"
              type="number"
              step="0.0000001"
              required
              value={latitude}
              onChange={(e) => setLatitude(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono"
            />
          </div>
          <div>
            <label htmlFor="rest-lng" className="block text-xs font-semibold text-slate-700">
              Longitude *
            </label>
            <input
              id="rest-lng"
              type="number"
              step="0.0000001"
              required
              value={longitude}
              onChange={(e) => setLongitude(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono"
            />
          </div>

          <div>
            <label htmlFor="rest-open" className="block text-xs font-semibold text-slate-700">
              Opening Time *
            </label>
            <input
              id="rest-open"
              type="time"
              required
              value={openingTime}
              onChange={(e) => setOpeningTime(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="rest-close" className="block text-xs font-semibold text-slate-700">
              Closing Time *
            </label>
            <input
              id="rest-close"
              type="time"
              required
              value={closingTime}
              onChange={(e) => setClosingTime(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="rest-prep" className="block text-xs font-semibold text-slate-700">
              Estimated Prep Time (mins) *
            </label>
            <input
              id="rest-prep"
              type="number"
              min={5}
              max={180}
              required
              value={estimatedPrepMinutes}
              onChange={(e) => setEstimatedPrepMinutes(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label htmlFor="rest-min" className="block text-xs font-semibold text-slate-700">
              Minimum Order Amount (INR) *
            </label>
            <input
              id="rest-min"
              type="number"
              min={0}
              step="0.01"
              required
              value={minimumOrderAmount}
              onChange={(e) => setMinimumOrderAmount(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
        </div>

        <label className="inline-flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
          <input
            type="checkbox"
            checked={submitForApproval}
            onChange={(e) => setSubmitForApproval(e.target.checked)}
            className="h-4 w-4 rounded border-slate-300 text-brand-600"
          />
          Submit restaurant for Admin approval immediately
        </label>

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={isSaving}
            className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-brand-700 disabled:opacity-60"
          >
            <Save className="h-4 w-4" aria-hidden="true" />
            {isSaving ? 'Saving...' : isEdit ? 'Save Restaurant' : 'Create Restaurant'}
          </button>
        </div>
      </form>
    </div>
  );
}
