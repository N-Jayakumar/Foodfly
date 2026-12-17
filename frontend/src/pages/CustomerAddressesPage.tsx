import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Edit3, Home, MapPin, Plus, Star, Trash2, Briefcase, Navigation } from 'lucide-react';
import { FormAlert } from '../components/FormAlert';
import { useCustomer } from '../context/CustomerContext';
import { addressService } from '../services/addressService';
import type { AddressFormPayload, AddressItem, AddressType } from '../types/address';
import type { FieldValidationError } from '../types/api';
import { parseApiError } from '../utils/errorParser';

const INITIAL_FORM: AddressFormPayload = {
  recipientName: '',
  phoneNumber: '',
  buildingDetails: '',
  street: '',
  area: '',
  city: 'Chennai',
  state: 'Tamil Nadu',
  postalCode: '',
  landmark: '',
  addressType: 'HOME',
  defaultAddress: false,
};

export function CustomerAddressesPage() {
  const { refreshAddresses } = useCustomer();
  const [addresses, setAddresses] = useState<AddressItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<AddressFormPayload>(INITIAL_FORM);
  const [isSaving, setIsSaving] = useState(false);
  const [confirmDeleteId, setConfirmDeleteId] = useState<number | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  const loadAddresses = useCallback(async () => {
    setIsLoading(true);
    try {
      const response = await addressService.listAddresses();
      setAddresses(response.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAddresses();
  }, [loadAddresses]);

  const openCreateForm = () => {
    setEditingId(null);
    setForm({ ...INITIAL_FORM, defaultAddress: addresses.length === 0 });
    setErrorMsg(null);
    setFieldErrors(undefined);
    setFormOpen(true);
  };

  const openEditForm = (addr: AddressItem) => {
    setEditingId(addr.id);
    setForm({
      recipientName: addr.recipientName,
      phoneNumber: addr.phoneNumber,
      buildingDetails: addr.buildingDetails,
      street: addr.street,
      area: addr.area,
      city: addr.city,
      state: addr.state,
      postalCode: addr.postalCode,
      landmark: addr.landmark || '',
      addressType: addr.addressType,
      defaultAddress: addr.defaultAddress,
    });
    setErrorMsg(null);
    setFieldErrors(undefined);
    setFormOpen(true);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSuccessMsg(null);
    setErrorMsg(null);
    setFieldErrors(undefined);
    setIsSaving(true);

    try {
      if (editingId !== null) {
        const res = await addressService.updateAddress(editingId, form);
        setSuccessMsg(res.message || 'Address updated.');
      } else {
        const res = await addressService.createAddress(form);
        setSuccessMsg(res.message || 'Address added.');
      }
      setFormOpen(false);
      setEditingId(null);
      await loadAddresses();
      await refreshAddresses();
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
    } finally {
      setIsSaving(false);
    }
  };

  const handleSetDefault = async (id: number) => {
    setSuccessMsg(null);
    setErrorMsg(null);
    try {
      const res = await addressService.setDefaultAddress(id);
      setSuccessMsg(res.message || 'Default address updated.');
      await loadAddresses();
      await refreshAddresses();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleDelete = async (id: number) => {
    setSuccessMsg(null);
    setErrorMsg(null);
    try {
      const res = await addressService.deleteAddress(id);
      setSuccessMsg(res.message || 'Address deleted.');
      setConfirmDeleteId(null);
      await loadAddresses();
      await refreshAddresses();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const TypeIcon = ({ type }: { type: AddressType }) => {
    if (type === 'WORK') return <Briefcase className="h-4 w-4 text-brand-600" aria-hidden="true" />;
    if (type === 'OTHER') return <Navigation className="h-4 w-4 text-brand-600" aria-hidden="true" />;
    return <Home className="h-4 w-4 text-brand-600" aria-hidden="true" />;
  };

  return (
    <div className="space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Customer Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Saved Delivery Addresses
          </h1>
          <p className="text-sm text-slate-600">
            Manage your Chennai delivery locations. Only one default address may be active at a time.
          </p>
        </div>
        <button
          type="button"
          onClick={openCreateForm}
          className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700"
        >
          <Plus className="h-4 w-4" aria-hidden="true" />
          Add New Address
        </button>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      {formOpen ? (
        <form
          onSubmit={handleSubmit}
          className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4"
        >
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <h2 className="text-lg font-bold text-slate-900">
              {editingId !== null ? 'Edit Delivery Address' : 'Add Delivery Address'}
            </h2>
            <button
              type="button"
              onClick={() => setFormOpen(false)}
              className="text-xs font-semibold text-slate-500 hover:text-slate-800"
            >
              Cancel
            </button>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="addr-recipient" className="block text-xs font-semibold text-slate-700">
                Recipient Name *
              </label>
              <input
                id="addr-recipient"
                type="text"
                required
                value={form.recipientName}
                onChange={(e) => setForm({ ...form, recipientName: e.target.value })}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-phone" className="block text-xs font-semibold text-slate-700">
                Phone Number (+91) *
              </label>
              <input
                id="addr-phone"
                type="tel"
                required
                value={form.phoneNumber}
                onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })}
                placeholder="9876543210"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-building" className="block text-xs font-semibold text-slate-700">
                House / Flat / Building Details *
              </label>
              <input
                id="addr-building"
                type="text"
                required
                value={form.buildingDetails}
                onChange={(e) => setForm({ ...form, buildingDetails: e.target.value })}
                placeholder="Flat 4B, Lotus Residency"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-street" className="block text-xs font-semibold text-slate-700">
                Street *
              </label>
              <input
                id="addr-street"
                type="text"
                required
                value={form.street}
                onChange={(e) => setForm({ ...form, street: e.target.value })}
                placeholder="2nd Main Road"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-area" className="block text-xs font-semibold text-slate-700">
                Area / Locality *
              </label>
              <input
                id="addr-area"
                type="text"
                required
                value={form.area}
                onChange={(e) => setForm({ ...form, area: e.target.value })}
                placeholder="Adyar"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-landmark" className="block text-xs font-semibold text-slate-700">
                Landmark (Optional)
              </label>
              <input
                id="addr-landmark"
                type="text"
                value={form.landmark || ''}
                onChange={(e) => setForm({ ...form, landmark: e.target.value })}
                placeholder="Near Adyar Depot"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-city" className="block text-xs font-semibold text-slate-700">
                City *
              </label>
              <input
                id="addr-city"
                type="text"
                required
                value={form.city}
                onChange={(e) => setForm({ ...form, city: e.target.value })}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-state" className="block text-xs font-semibold text-slate-700">
                State *
              </label>
              <input
                id="addr-state"
                type="text"
                required
                value={form.state}
                onChange={(e) => setForm({ ...form, state: e.target.value })}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>

            <div>
              <label htmlFor="addr-pin" className="block text-xs font-semibold text-slate-700">
                Postal Code (PIN) *
              </label>
              <input
                id="addr-pin"
                type="text"
                required
                value={form.postalCode}
                onChange={(e) => setForm({ ...form, postalCode: e.target.value })}
                placeholder="600020"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm font-mono"
              />
            </div>

            <div>
              <label htmlFor="addr-type" className="block text-xs font-semibold text-slate-700">
                Address Type *
              </label>
              <select
                id="addr-type"
                value={form.addressType}
                onChange={(e) => setForm({ ...form, addressType: e.target.value as AddressType })}
                className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm"
              >
                <option value="HOME">HOME</option>
                <option value="WORK">WORK</option>
                <option value="OTHER">OTHER</option>
              </select>
            </div>
          </div>

          <label className="inline-flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={form.defaultAddress}
              onChange={(e) => setForm({ ...form, defaultAddress: e.target.checked })}
              className="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
            />
            Set as default delivery address
          </label>

          <div className="flex justify-end gap-3">
            <button
              type="button"
              onClick={() => setFormOpen(false)}
              className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSaving}
              className="rounded-xl bg-brand-600 px-5 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
            >
              {isSaving ? 'Saving...' : editingId !== null ? 'Update Address' : 'Save Address'}
            </button>
          </div>
        </form>
      ) : null}

      {isLoading ? (
        <div className="h-32 animate-pulse rounded-3xl border border-slate-200 bg-white" />
      ) : addresses.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <MapPin className="mx-auto h-8 w-8 text-slate-400" aria-hidden="true" />
          <p className="mt-3 text-sm font-semibold text-slate-800">No saved delivery addresses yet</p>
          <p className="mt-1 text-xs text-slate-500">
            Add your home or office address in Chennai to get started.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {addresses.map((addr) => (
            <div
              key={addr.id}
              className={`rounded-2xl border bg-white p-5 shadow-card ${
                addr.defaultAddress ? 'border-brand-400 ring-1 ring-brand-200' : 'border-slate-200/90'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div className="flex items-center gap-2">
                  <TypeIcon type={addr.addressType} />
                  <span className="text-xs font-bold uppercase tracking-wider text-slate-700">
                    {addr.addressType}
                  </span>
                  {addr.defaultAddress ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-brand-50 px-2.5 py-0.5 text-[11px] font-semibold text-brand-700 border border-brand-200">
                      <Star className="h-3 w-3 fill-brand-600 text-brand-600" aria-hidden="true" />
                      Default
                    </span>
                  ) : null}
                </div>
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    aria-label={`Edit address ${addr.buildingDetails}`}
                    onClick={() => openEditForm(addr)}
                    className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
                  >
                    <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                  {confirmDeleteId === addr.id ? (
                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        onClick={() => void handleDelete(addr.id)}
                        className="rounded-lg bg-rose-600 px-2.5 py-1 text-[11px] font-semibold text-white hover:bg-rose-700"
                      >
                        Confirm
                      </button>
                      <button
                        type="button"
                        onClick={() => setConfirmDeleteId(null)}
                        className="rounded-lg border border-slate-200 px-2 py-1 text-[11px] font-semibold text-slate-600 hover:bg-slate-50"
                      >
                        Cancel
                      </button>
                    </div>
                  ) : (
                    <button
                      type="button"
                      aria-label={`Delete address ${addr.buildingDetails}`}
                      onClick={() => setConfirmDeleteId(addr.id)}
                      className="rounded-lg border border-slate-200 p-1.5 text-rose-600 hover:bg-rose-50"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  )}
                </div>
              </div>

              <p className="mt-3 text-sm font-semibold text-slate-900">
                {addr.recipientName} &bull; <span className="font-mono text-xs">{addr.phoneNumber}</span>
              </p>
              <p className="mt-1 text-sm text-slate-600">
                {addr.buildingDetails}, {addr.street}, {addr.area}
              </p>
              <p className="text-sm text-slate-600">
                {addr.city}, {addr.state} &ndash; <span className="font-mono">{addr.postalCode}</span>
              </p>
              {addr.landmark ? (
                <p className="mt-1 text-xs text-slate-500">Landmark: {addr.landmark}</p>
              ) : null}

              {!addr.defaultAddress ? (
                <button
                  type="button"
                  onClick={() => void handleSetDefault(addr.id)}
                  className="mt-4 text-xs font-semibold text-brand-600 hover:underline"
                >
                  Set as Default Address
                </button>
              ) : null}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
