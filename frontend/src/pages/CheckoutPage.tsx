import { useCallback, useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  Banknote,
  CheckCircle2,
  CreditCard,
  MapPin,
  Minus,
  Pencil,
  Plus,
  Receipt,
  ShieldCheck,
  Tag,
  Trash2,
} from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { FoodImage } from '../components/FoodImage';
import { useCart } from '../context/CartContext';
import { useCustomer } from '../context/CustomerContext';
import { useMobileAppMode } from '../hooks/useMobileAppMode';
import { addressService } from '../services/addressService';
import { checkoutService } from '../services/checkoutService';
import { orderService } from '../services/orderService';
import { paymentService } from '../services/paymentService';
import type { AddressFormPayload, AddressType } from '../types/address';
import type {
  CheckoutQuoteResponse,
  PaymentMethod,
  RazorpayClientConfigResponse,
} from '../types/phase5';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

declare global {
  interface Window {
    Razorpay?: new (options: Record<string, unknown>) => {
      open: () => void;
      on: (event: string, cb: (response: { error?: { description?: string } }) => void) => void;
    };
  }
}

export function CheckoutPage() {
  const { addresses, selectedAddressId, selectAddress, refreshAddresses } = useCustomer();
  const { cart, refreshCart, updateCartItem, removeCartItem, applyCoupon, removeCoupon } = useCart();
  const navigate = useNavigate();
  const isMobileApp = useMobileAppMode();

  const [quote, setQuote] = useState<CheckoutQuoteResponse | null>(null);
  const [updatingItemId, setUpdatingItemId] = useState<number | null>(null);
  const [showAddAddress, setShowAddAddress] = useState(false);
  const [editingAddressId, setEditingAddressId] = useState<number | null>(null);
  const [savingAddress, setSavingAddress] = useState(false);
  const [addressError, setAddressError] = useState<string | null>(null);
  const [newAddress, setNewAddress] = useState<AddressFormPayload>({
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
  });
  const [rzpConfig, setRzpConfig] = useState<RazorpayClientConfigResponse | null>(null);
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('COD');
  const [couponInput, setCouponInput] = useState('');
  const [redeemPointsInput, setRedeemPointsInput] = useState('');
  const [appliedRedeemPoints, setAppliedRedeemPoints] = useState<number>(0);
  const [loading, setLoading] = useState(true);
  const [paying, setPaying] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [paymentNotice, setPaymentNotice] = useState<string | null>(null);
  const loadedKeyRef = useRef<string | null>(null);

  const loadQuote = useCallback(
    async (addrId?: number | null, couponCode?: string | null, redeemPts?: number) => {
      const targetRedeem = redeemPts ?? appliedRedeemPoints;
      setLoading(true);
      setErrorMsg(null);
      try {
        const [quoteRes, cfgRes] = await Promise.all([
          checkoutService.getQuote({
            addressId: addrId ?? undefined,
            couponCode: couponCode ?? undefined,
            redeemPoints: targetRedeem > 0 ? targetRedeem : undefined,
          }),
          paymentService.getRazorpayConfig().catch(() => null),
        ]);
        if (quoteRes.success && quoteRes.data) {
          setQuote(quoteRes.data);
          setCouponInput(quoteRes.data.appliedCoupon?.code ?? cart?.appliedCouponCode ?? '');
          const resolvedAddrId = quoteRes.data.selectedAddress?.id ?? addrId ?? null;
          loadedKeyRef.current = `${resolvedAddrId ?? 'none'}|${couponCode ?? ''}|${targetRedeem}`;
          if (quoteRes.data.selectedAddress && !selectedAddressId) {
            selectAddress(quoteRes.data.selectedAddress.id);
          }
        }
        if (cfgRes?.success && cfgRes.data) {
          setRzpConfig(cfgRes.data);
        } else if (!cfgRes) {
          setRzpConfig({ configured: false, keyId: null, mode: 'TEST', currency: 'INR' });
        }
      } catch (err) {
        setErrorMsg(parseApiError(err).message || 'Unable to load checkout summary');
      } finally {
        setLoading(false);
      }
    },
    [cart?.appliedCouponCode, selectedAddressId, selectAddress, appliedRedeemPoints]
  );

  useEffect(() => {
    const key = `${selectedAddressId ?? 'none'}|${cart?.appliedCouponCode ?? ''}|${appliedRedeemPoints}`;
    if (loadedKeyRef.current === key) {
      return;
    }
    void loadQuote(selectedAddressId, cart?.appliedCouponCode ?? null, appliedRedeemPoints);
  }, [loadQuote, selectedAddressId, cart?.appliedCouponCode, appliedRedeemPoints]);

  const handleApplyCoupon = async (code: string) => {
    setErrorMsg(null);
    try {
      await applyCoupon(code.trim());
      await loadQuote(selectedAddressId, code.trim());
    } catch (err) {
      setErrorMsg(parseApiError(err).message || 'Unable to apply coupon');
    }
  };

  const handleRemoveCoupon = async () => {
    setErrorMsg(null);
    try {
      await removeCoupon();
      setCouponInput('');
      await loadQuote(selectedAddressId, null);
    } catch (err) {
      setErrorMsg(parseApiError(err).message || 'Unable to remove coupon');
    }
  };

  const handleUpdateItemQty = async (itemId: number, nextQty: number) => {
    setErrorMsg(null);
    setUpdatingItemId(itemId);
    try {
      if (nextQty <= 0) {
        await removeCartItem(itemId);
      } else {
        await updateCartItem(itemId, { quantity: nextQty });
      }
      await loadQuote(selectedAddressId, cart?.appliedCouponCode ?? null, appliedRedeemPoints);
    } catch (err) {
      setErrorMsg(parseApiError(err).message || 'Unable to update item quantity');
    } finally {
      setUpdatingItemId(null);
    }
  };

  const handlePlaceOrderAndPay = async () => {
    if (paying || !quote?.validForCheckout || !quote.selectedAddress) {
      return;
    }

    const idempotencyKey = `ff-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;

    if (paymentMethod === 'COD') {
      setPaying(true);
      setErrorMsg(null);
      setPaymentNotice(null);
      try {
        const res = await orderService.placeCodOrder({
          addressId: quote.selectedAddress.id,
          couponCode: quote.appliedCoupon?.code ?? null,
          redeemPoints: quote.bill.loyaltyPointsRedeemed ?? 0,
          idempotencyKey,
        });
        if (!res.success || !res.data) {
          throw new Error(res.message || 'Unable to place COD order');
        }
        await refreshCart();
        navigate(`/customer/orders/${res.data.id}/confirmation`, { replace: true });
      } catch (err) {
        setErrorMsg(parseApiError(err).message || 'Unable to place COD order');
      } finally {
        setPaying(false);
      }
      return;
    }

    if (!rzpConfig?.configured) {
      setPaymentNotice(
        'Payment is currently unavailable. Please try again later. (Razorpay Test Mode credentials are not configured on the server.)'
      );
      return;
    }
    setPaymentNotice(null);
    if (!window.Razorpay) {
      setErrorMsg('Razorpay Checkout SDK could not be loaded. Check your network and try again.');
      return;
    }

    setPaying(true);
    setErrorMsg(null);

    try {
      const createdRes = await paymentService.createRazorpayOrder({
        addressId: quote.selectedAddress.id,
        couponCode: quote.appliedCoupon?.code ?? null,
        redeemPoints: quote.bill.loyaltyPointsRedeemed ?? 0,
        idempotencyKey,
      });

      if (!createdRes.success || !createdRes.data) {
        throw new Error(createdRes.message || 'Failed to initiate payment order');
      }

      const orderInfo = createdRes.data;

      const rzp = new window.Razorpay({
        key: orderInfo.keyId,
        amount: orderInfo.amountPaise,
        currency: orderInfo.currency,
        name: 'FoodFly',
        description: `Order ${orderInfo.orderNumber}`,
        order_id: orderInfo.razorpayOrderId,
        prefill: {
          name: orderInfo.customerName,
          email: orderInfo.customerEmail,
          contact: orderInfo.customerPhone ?? undefined,
        },
        theme: { color: '#e23744' },
        handler: async (response: {
          razorpay_order_id: string;
          razorpay_payment_id: string;
          razorpay_signature: string;
        }) => {
          try {
            const verified = await paymentService.verifyRazorpayPayment({
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            await refreshCart();
            const confirmedOrderId = verified.data?.order?.id ?? orderInfo.orderId;
            navigate(`/customer/orders/${confirmedOrderId}/confirmation`);
          } catch (verifyErr) {
            setErrorMsg(parseApiError(verifyErr).message || 'Payment verification failed');
            navigate(`/customer/payment/status?paymentId=${orderInfo.paymentId}&status=failed`);
          } finally {
            setPaying(false);
          }
        },
        modal: {
          ondismiss: async () => {
            try {
              await paymentService.markCancelled(
                orderInfo.paymentId,
                'Customer dismissed Razorpay checkout modal'
              );
            } catch {
              // ignore secondary error
            }
            setPaying(false);
            navigate(`/customer/payment/status?paymentId=${orderInfo.paymentId}&status=cancelled`);
          },
        },
      });

      rzp.on('payment.failed', async (failResp) => {
        const reason = failResp.error?.description ?? 'Payment declined at Razorpay gateway';
        try {
          await paymentService.markFailed(orderInfo.paymentId, reason);
        } catch {
          // ignore
        }
        setPaying(false);
        navigate(`/customer/payment/status?paymentId=${orderInfo.paymentId}&status=failed`);
      });

      rzp.open();
    } catch (err) {
      setErrorMsg(parseApiError(err).message || 'Unable to start payment');
      setPaying(false);
    }
  };

  if (loading && !quote) {
    return (
      <div className="mx-auto max-w-5xl space-y-4">
        <div className="h-44 animate-pulse rounded-3xl bg-slate-200" />
        <div className="h-44 animate-pulse rounded-3xl bg-slate-200" />
      </div>
    );
  }

  if (!quote || quote.items.length === 0) {
    return (
      <div className="mx-auto max-w-2xl space-y-4">
        {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
        <div className="rounded-3xl border border-slate-200/90 bg-white p-10 text-center shadow-card">
          <h1 className="text-xl font-bold text-slate-900">No items to check out</h1>
          <p className="mt-2 text-sm text-slate-600">Add items to your cart before proceeding.</p>
          <Link
            to="/restaurants"
            className="mt-5 inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white"
          >
            Browse Restaurants
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <Link
            to="/customer/cart"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to Cart
          </Link>
          <h1 className="mt-1 text-2xl font-bold text-slate-900">Checkout</h1>
          {quote.restaurant ? (
            <p className="text-sm text-slate-600">
              {quote.restaurant.name} &bull; Est. prep {quote.restaurant.estimatedPrepMinutes} mins
            </p>
          ) : null}
        </div>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}

      {!quote.validForCheckout && quote.validationMessages.length > 0 ? (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900 space-y-1">
          <p className="flex items-center gap-1.5 font-bold">
            <AlertTriangle className="h-4 w-4 text-amber-600" aria-hidden="true" />
            Checkout Requirements
          </p>
          <ul className="list-disc pl-5 space-y-0.5">
            {quote.validationMessages.map((msg) => (
              <li key={msg}>{msg}</li>
            ))}
          </ul>
        </div>
      ) : null}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          {/* Delivery Address */}
          <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <MapPin className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Delivery Address
              </h2>
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => {
                    setAddressError(null);
                    setEditingAddressId(null);
                    setShowAddAddress((prev) => !prev);
                  }}
                  className="text-xs font-semibold text-brand-700 hover:underline"
                >
                  {showAddAddress ? 'Close Form' : '+ Add New Address'}
                </button>
                <Link
                  to="/customer/addresses"
                  className="text-xs font-semibold text-slate-600 hover:text-brand-700 hover:underline"
                >
                  Manage All
                </Link>
              </div>
            </div>

            {showAddAddress ? (
              <form
                onSubmit={async (e) => {
                  e.preventDefault();
                  setAddressError(null);
                  if (
                    !newAddress.recipientName.trim() ||
                    !newAddress.phoneNumber.trim() ||
                    !newAddress.buildingDetails.trim() ||
                    !newAddress.street.trim() ||
                    !newAddress.area.trim() ||
                    !newAddress.city.trim() ||
                    !newAddress.state.trim() ||
                    !/^\d{6}$/.test(newAddress.postalCode.trim())
                  ) {
                    setAddressError('Please fill all required fields and enter a valid 6-digit PIN code.');
                    return;
                  }
                  setSavingAddress(true);
                  try {
                    const payload = {
                      ...newAddress,
                      recipientName: newAddress.recipientName.trim(),
                      phoneNumber: newAddress.phoneNumber.trim(),
                      buildingDetails: newAddress.buildingDetails.trim(),
                      street: newAddress.street.trim(),
                      area: newAddress.area.trim(),
                      city: newAddress.city.trim(),
                      state: newAddress.state.trim(),
                      postalCode: newAddress.postalCode.trim(),
                      landmark: newAddress.landmark?.trim() || undefined,
                    };
                    const res = editingAddressId
                      ? await addressService.updateAddress(editingAddressId, payload)
                      : await addressService.createAddress(payload);
                    await refreshAddresses();
                    if (res.data?.id) {
                      selectAddress(res.data.id);
                    }
                    setShowAddAddress(false);
                    setEditingAddressId(null);
                    setNewAddress({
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
                    });
                  } catch (err) {
                    setAddressError(parseApiError(err).message || 'Unable to save address');
                  } finally {
                    setSavingAddress(false);
                  }
                }}
                className="rounded-2xl border border-brand-200 bg-brand-50/30 p-4 space-y-3"
              >
                <div className="flex flex-wrap gap-2">
                  {(['HOME', 'WORK', 'OTHER'] as AddressType[]).map((label) => (
                    <button
                      key={label}
                      type="button"
                      onClick={() => setNewAddress((prev) => ({ ...prev, addressType: label }))}
                      className={`rounded-full px-3 py-1 text-[11px] font-bold ${
                        newAddress.addressType === label
                          ? 'bg-brand-600 text-white'
                          : 'bg-white text-slate-700 border border-slate-200'
                      }`}
                    >
                      {label}
                    </button>
                  ))}
                </div>
                {addressError ? <FormAlert variant="error" message={addressError} /> : null}
                <div className="grid gap-2.5 sm:grid-cols-2">
                  <input
                    type="text"
                    required
                    placeholder="Recipient Name *"
                    value={newAddress.recipientName}
                    onChange={(e) => setNewAddress((p) => ({ ...p, recipientName: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="tel"
                    required
                    placeholder="Mobile Number *"
                    value={newAddress.phoneNumber}
                    onChange={(e) => setNewAddress((p) => ({ ...p, phoneNumber: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="text"
                    required
                    placeholder="House / Flat / Building *"
                    value={newAddress.buildingDetails}
                    onChange={(e) => setNewAddress((p) => ({ ...p, buildingDetails: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="text"
                    required
                    placeholder="Street / Road *"
                    value={newAddress.street}
                    onChange={(e) => setNewAddress((p) => ({ ...p, street: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="text"
                    required
                    placeholder="Area / Locality *"
                    value={newAddress.area}
                    onChange={(e) => setNewAddress((p) => ({ ...p, area: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="text"
                    required
                    maxLength={6}
                    placeholder="6-Digit PIN Code *"
                    value={newAddress.postalCode}
                    onChange={(e) => setNewAddress((p) => ({ ...p, postalCode: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="text"
                    required
                    placeholder="City *"
                    value={newAddress.city}
                    onChange={(e) => setNewAddress((p) => ({ ...p, city: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="text"
                    required
                    placeholder="State *"
                    value={newAddress.state}
                    onChange={(e) => setNewAddress((p) => ({ ...p, state: e.target.value }))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  />
                </div>
                <div className="flex items-center justify-between gap-2 pt-1">
                  <label className="inline-flex items-center gap-2 text-xs text-slate-700">
                    <input
                      type="checkbox"
                      checked={newAddress.defaultAddress}
                      onChange={(e) => setNewAddress((p) => ({ ...p, defaultAddress: e.target.checked }))}
                    />
                    Set as default address
                  </label>
                  <button
                    type="submit"
                    disabled={savingAddress}
                    className="rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
                  >
                    {savingAddress ? 'Saving...' : 'Save & Use Address'}
                  </button>
                </div>
              </form>
            ) : null}

            {addresses.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-300 bg-surface-canvas p-5 text-center">
                <p className="text-xs text-slate-600">You don&apos;t have a saved delivery address yet.</p>
                <button
                  type="button"
                  onClick={() => setShowAddAddress(true)}
                  className="mt-3 inline-flex rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
                >
                  Add Delivery Address
                </button>
              </div>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2">
                {addresses.map((addr) => {
                  const isSelected = quote.selectedAddress?.id === addr.id;
                  return (
                    <div
                      key={addr.id}
                      className={`rounded-2xl border p-3.5 text-left transition ${
                        isSelected
                          ? 'border-brand-500 bg-brand-50/40 ring-1 ring-brand-300'
                          : 'border-slate-200 hover:border-slate-300'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => selectAddress(addr.id)}
                        className="w-full text-left"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[10px] font-bold uppercase text-slate-700">
                            {addr.addressType}
                          </span>
                          {isSelected ? (
                            <CheckCircle2 className="h-4 w-4 text-brand-600" aria-hidden="true" />
                          ) : null}
                        </div>
                        <p className="mt-2 text-xs font-bold text-slate-900">{addr.recipientName}</p>
                        <p className="mt-0.5 text-[11px] text-slate-600">
                          {addr.buildingDetails}, {addr.street}, {addr.area}, {addr.city} -{' '}
                          {addr.postalCode}
                        </p>
                        <p className="mt-1 text-[11px] text-slate-500">Phone: {addr.phoneNumber}</p>
                      </button>
                      <div className="mt-2.5 flex items-center justify-end gap-2 border-t border-slate-100 pt-2">
                        <button
                          type="button"
                          aria-label={`Edit address ${addr.addressType}`}
                          onClick={() => {
                            setAddressError(null);
                            setEditingAddressId(addr.id);
                            setNewAddress({
                              recipientName: addr.recipientName,
                              phoneNumber: addr.phoneNumber,
                              buildingDetails: addr.buildingDetails,
                              street: addr.street,
                              area: addr.area,
                              city: addr.city,
                              state: addr.state,
                              postalCode: addr.postalCode,
                              landmark: addr.landmark ?? '',
                              addressType: addr.addressType,
                              defaultAddress: addr.defaultAddress,
                            });
                            setShowAddAddress(true);
                          }}
                          className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                        >
                          <Pencil className="h-3 w-3" aria-hidden="true" />
                          Edit
                        </button>
                        {addresses.length > 1 ? (
                          <button
                            type="button"
                            aria-label={`Delete address ${addr.addressType}`}
                            onClick={async () => {
                              setAddressError(null);
                              try {
                                await addressService.deleteAddress(addr.id);
                                await refreshAddresses();
                              } catch (err) {
                                setErrorMsg(parseApiError(err).message || 'Unable to delete address');
                              }
                            }}
                            className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-rose-600 hover:bg-rose-50"
                          >
                            <Trash2 className="h-3 w-3" aria-hidden="true" />
                            Delete
                          </button>
                        ) : null}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>

          {/* Items Summary */}
          <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <h2 className="text-sm font-bold text-slate-900">
              Order Items ({quote.items.reduce((acc, i) => acc + i.quantity, 0)})
            </h2>
            <div className="divide-y divide-slate-100">
              {quote.items.map((item) => (
                <div key={item.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-xs">
                  <div className="flex min-w-0 flex-1 items-center gap-3">
                    <div className="h-12 w-12 shrink-0 overflow-hidden rounded-xl border border-slate-200 bg-surface-canvas">
                      <FoodImage src={item.imageUrl} alt={item.name} iconClassName="h-4 w-4" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="font-semibold text-slate-900">
                        {item.name}
                      </p>
                      <p className="text-[11px] text-slate-500">
                        {formatInr(item.unitPrice)} each
                      </p>
                      {item.selectedCustomizations.length > 0 ? (
                        <p className="text-[11px] text-slate-500">
                          {item.selectedCustomizations
                            .map((c) => `${c.groupName}: ${c.optionName}`)
                            .join(', ')}
                        </p>
                      ) : null}
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    <div className="inline-flex items-center rounded-xl border border-slate-200 bg-slate-50">
                      <button
                        type="button"
                        aria-label={`Decrease quantity of ${item.name}`}
                        disabled={updatingItemId === item.id}
                        onClick={() => void handleUpdateItemQty(item.id, item.quantity - 1)}
                        className="px-2 py-1 text-slate-700 hover:bg-slate-200/70 rounded-l-xl disabled:opacity-50"
                      >
                        <Minus className="h-3 w-3" aria-hidden="true" />
                      </button>
                      <span className="min-w-[1.5rem] text-center font-semibold text-slate-900">
                        {item.quantity}
                      </span>
                      <button
                        type="button"
                        aria-label={`Increase quantity of ${item.name}`}
                        disabled={updatingItemId === item.id}
                        onClick={() => void handleUpdateItemQty(item.id, item.quantity + 1)}
                        className="px-2 py-1 text-slate-700 hover:bg-slate-200/70 rounded-r-xl disabled:opacity-50"
                      >
                        <Plus className="h-3 w-3" aria-hidden="true" />
                      </button>
                    </div>
                    <button
                      type="button"
                      aria-label={`Remove ${item.name}`}
                      disabled={updatingItemId === item.id}
                      onClick={() => void handleUpdateItemQty(item.id, 0)}
                      className="text-slate-400 hover:text-rose-600 disabled:opacity-50"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    <span className="min-w-[4rem] text-right font-mono font-semibold text-slate-900">
                      {formatInr(item.lineTotal)}
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </section>
        </div>

        {/* Right Column: Coupon & Bill */}
        <div className="space-y-4">
          <div className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <div className="flex items-center justify-between gap-2">
              <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <Tag className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Coupon (Optional)
              </h2>
              <span className="text-[11px] text-slate-500">Not required</span>
            </div>
            <div className="flex gap-2">
              <input
                type="text"
                placeholder="Enter promo code (optional)"
                value={couponInput}
                onChange={(e) => setCouponInput(e.target.value.toUpperCase())}
                className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold uppercase"
              />
              {quote.appliedCoupon ? (
                <button
                  type="button"
                  onClick={handleRemoveCoupon}
                  className="rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700"
                >
                  Remove
                </button>
              ) : (
                <button
                  type="button"
                  disabled={!couponInput.trim()}
                  onClick={() => handleApplyCoupon(couponInput)}
                  className="rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white disabled:opacity-40"
                >
                  Apply
                </button>
              )}
            </div>
            {!quote.appliedCoupon && quote.availableCoupons.length > 0 ? (
              <div className="flex flex-wrap gap-1.5 pt-1">
                {quote.availableCoupons.slice(0, 3).map((coupon) => (
                  <button
                    key={coupon.code}
                    type="button"
                    onClick={() => {
                      setCouponInput(coupon.code);
                      void handleApplyCoupon(coupon.code);
                    }}
                    className="rounded-lg border border-brand-200 bg-brand-50 px-2.5 py-1 text-[11px] font-semibold text-brand-700 hover:bg-brand-100"
                  >
                    {coupon.code}
                  </button>
                ))}
              </div>
            ) : null}
          </div>

          {(quote.bill.loyaltyPointsAvailable ?? 0) > 0 ? (
            <div className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-sm font-bold text-slate-900">Redeem Reward Points</h2>
                <span className="text-[11px] font-semibold text-brand-700">
                  {quote.bill.loyaltyPointsAvailable} pts (max {quote.bill.maxRedeemablePoints ?? 0})
                </span>
              </div>
              <div className="flex gap-2">
                <input
                  type="number"
                  min={0}
                  max={quote.bill.maxRedeemablePoints ?? quote.bill.loyaltyPointsAvailable}
                  aria-label="Loyalty points to redeem"
                  value={redeemPointsInput}
                  onChange={(e) => setRedeemPointsInput(e.target.value)}
                  placeholder={`Up to ${quote.bill.maxRedeemablePoints ?? 0} pts`}
                  className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold"
                />
                {(quote.bill.loyaltyPointsRedeemed ?? 0) > 0 ? (
                  <button
                    type="button"
                    onClick={() => {
                      setRedeemPointsInput('');
                      setAppliedRedeemPoints(0);
                      void loadQuote(selectedAddressId, quote.appliedCoupon?.code ?? null, 0);
                    }}
                    className="rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700"
                  >
                    Clear
                  </button>
                ) : (
                  <button
                    type="button"
                    disabled={!redeemPointsInput.trim() || Number(redeemPointsInput) <= 0}
                    onClick={() => {
                      const pts = Math.max(0, Math.floor(Number(redeemPointsInput) || 0));
                      setAppliedRedeemPoints(pts);
                      void loadQuote(selectedAddressId, quote.appliedCoupon?.code ?? null, pts);
                    }}
                    className="rounded-xl bg-brand-600 px-3.5 py-2 text-xs font-semibold text-white disabled:opacity-40"
                  >
                    Redeem
                  </button>
                )}
              </div>
            </div>
          ) : null}

          <div className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
              <Receipt className="h-4 w-4 text-brand-600" aria-hidden="true" />
              Bill Breakdown
            </h2>

            <div className="space-y-2 text-xs text-slate-600">
              <div className="flex justify-between">
                <span>Item Subtotal</span>
                <span className="font-mono">{formatInr(quote.bill.netItemSubtotal)}</span>
              </div>
              {quote.bill.couponDiscount > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Coupon ({quote.appliedCoupon?.code})</span>
                  <span className="font-mono">-{formatInr(quote.bill.couponDiscount)}</span>
                </div>
              ) : null}
              {(quote.bill.loyaltyDiscount ?? 0) > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Reward Points ({quote.bill.loyaltyPointsRedeemed} pts)</span>
                  <span className="font-mono">-{formatInr(quote.bill.loyaltyDiscount)}</span>
                </div>
              ) : null}
              <div className="flex justify-between">
                <span>
                  Delivery Fee{' '}
                  {quote.bill.freeDeliveryApplied ? (
                    <span className="rounded bg-emerald-50 px-1.5 py-0.5 text-[10px] font-semibold text-emerald-700">
                      FREE
                    </span>
                  ) : null}
                </span>
                <span className="font-mono">{formatInr(quote.bill.deliveryFee)}</span>
              </div>
              <div className="flex justify-between">
                <span>Packaging Fee</span>
                <span className="font-mono">{formatInr(quote.bill.packagingFee)}</span>
              </div>
              {quote.bill.taxBreakdown.map((tax) => (
                <div key={tax.label} className="flex justify-between">
                  <span>
                    {tax.label} ({tax.ratePercent}%)
                  </span>
                  <span className="font-mono">{formatInr(tax.amount)}</span>
                </div>
              ))}
              <div className="flex justify-between border-t border-slate-200 pt-2.5 text-sm font-bold text-slate-900">
                <span>Total Payable</span>
                <span className="font-mono text-base">
                  {formatInr(quote.bill.finalPayableAmount)}
                </span>
              </div>
            </div>

            <div className="space-y-2 border-t border-slate-100 pt-3">
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Payment Method
              </p>
              <div className={`grid grid-cols-1 gap-2 ${isMobileApp ? '' : 'sm:grid-cols-2'}`}>
                <button
                  type="button"
                  onClick={() => {
                    setPaymentMethod('COD');
                    setPaymentNotice(null);
                    setErrorMsg(null);
                  }}
                  className={`flex min-h-[48px] items-center gap-2 rounded-xl border px-3 py-2.5 text-left text-xs font-semibold transition ${
                    paymentMethod === 'COD'
                      ? 'border-brand-500 bg-brand-50/70 text-brand-800 ring-1 ring-brand-500'
                      : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  <Banknote className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <div>
                    <div>Cash on Delivery</div>
                    <div className="text-[10px] font-normal text-slate-500">Pay cash at doorstep</div>
                  </div>
                </button>
                {!isMobileApp ? (
                  <button
                    type="button"
                    onClick={() => {
                      setPaymentMethod('RAZORPAY');
                      setPaymentNotice(null);
                      setErrorMsg(null);
                    }}
                    className={`flex items-center gap-2 rounded-xl border px-3 py-2.5 text-left text-xs font-semibold transition ${
                      paymentMethod === 'RAZORPAY'
                        ? 'border-brand-500 bg-brand-50/70 text-brand-800 ring-1 ring-brand-500'
                        : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <CreditCard className="h-4 w-4 shrink-0" aria-hidden="true" />
                    <div>
                      <div>Online Payment</div>
                      <div className="text-[10px] font-normal text-slate-500">Razorpay Test Mode</div>
                    </div>
                  </button>
                ) : null}
              </div>
            </div>

            {paymentMethod === 'RAZORPAY' && rzpConfig && !rzpConfig.configured ? (
              <div className="rounded-2xl border border-amber-200 bg-amber-50 p-3 text-[11px] text-amber-900">
                Payment gateway is not configured (`RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` missing on server). Select Cash on Delivery or configure Razorpay Test Mode.
              </div>
            ) : null}

            {!quote.validForCheckout && quote.validationMessages.length > 0 ? (
              <div className="rounded-2xl border border-amber-200 bg-amber-50 p-3 text-[11px] text-amber-900 space-y-1">
                <p className="flex items-center gap-1.5 font-bold">
                  <AlertTriangle className="h-3.5 w-3.5 shrink-0 text-amber-600" aria-hidden="true" />
                  Cannot Place Order Yet
                </p>
                <ul className="list-disc pl-4 space-y-0.5">
                  {quote.validationMessages.map((msg) => (
                    <li key={msg}>{msg}</li>
                  ))}
                </ul>
              </div>
            ) : null}

            <button
              type="button"
              disabled={!quote.validForCheckout || paying}
              onClick={handlePlaceOrderAndPay}
              className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-3 text-sm font-bold text-white shadow-sm hover:from-brand-700 hover:to-red-700 disabled:opacity-50"
            >
              {paymentMethod === 'COD' ? (
                <Banknote className="h-4 w-4" aria-hidden="true" />
              ) : (
                <CreditCard className="h-4 w-4" aria-hidden="true" />
              )}
              {paying
                ? paymentMethod === 'COD'
                  ? 'Placing Order...'
                  : 'Processing Payment...'
                : paymentMethod === 'COD'
                ? `Place Order (${formatInr(quote.bill.finalPayableAmount)} · Cash on Delivery)`
                : rzpConfig && !rzpConfig.configured
                ? `Place Order (${formatInr(quote.bill.finalPayableAmount)} · Payment Required)`
                : `Place Order & Pay ${formatInr(quote.bill.finalPayableAmount)}`}
            </button>
            {paymentNotice ? <FormAlert variant="error" message={paymentNotice} /> : null}

            <p className="flex items-center justify-center gap-1 text-[11px] text-slate-500">
              <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" aria-hidden="true" />
              {paymentMethod === 'COD'
                ? 'Pay cash directly to the delivery partner on arrival'
                : 'Server-side HMAC-SHA256 verified test payment'}
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
