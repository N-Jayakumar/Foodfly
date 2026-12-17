import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { ProtectedRoute } from '../components/ProtectedRoute';
import { getDefaultRouteForRoles, useAuth } from '../context/AuthContext';
import { AccessDeniedPage } from '../pages/AccessDeniedPage';
import { CustomerAddressesPage } from '../pages/CustomerAddressesPage';
import { CartPage } from '../pages/CartPage';
import { CheckoutPage } from '../pages/CheckoutPage';
import { CustomerFoodDetailPage } from '../pages/CustomerFoodDetailPage';
import { CustomerHomePage } from '../pages/CustomerHomePage';
import { CustomerOrderDetailPage } from '../pages/CustomerOrderDetailPage';
import { CustomerOrdersPage } from '../pages/CustomerOrdersPage';
import { CustomerScheduledOrdersPage } from '../pages/CustomerScheduledOrdersPage';
import { CustomerSupportPage } from '../pages/CustomerSupportPage';
import { CustomerProfilePage } from '../pages/CustomerProfilePage';
import { CustomerRewardsPage } from '../pages/CustomerRewardsPage';
import { CustomerRegisterPage } from '../pages/CustomerRegisterPage';
import { CustomerRestaurantDetailPage } from '../pages/CustomerRestaurantDetailPage';
import { CustomerRestaurantsPage } from '../pages/CustomerRestaurantsPage';
import { CustomerWishlistPage } from '../pages/CustomerWishlistPage';
import { OrderConfirmationPage } from '../pages/OrderConfirmationPage';
import { PaymentStatusPage } from '../pages/PaymentStatusPage';
import { DeliveryRegisterPage } from '../pages/DeliveryRegisterPage';
import { ForgotPasswordPage } from '../pages/ForgotPasswordPage';
import { LoginPage } from '../pages/LoginPage';
import { NotFoundPage } from '../pages/NotFoundPage';
import { ResetPasswordPage } from '../pages/ResetPasswordPage';
import { RestaurantRegisterPage } from '../pages/RestaurantRegisterPage';
import { SystemHealthPage } from '../pages/SystemHealthPage';

// Lazy-loaded role-specific portals to minimize initial customer bundle size
const AdminProfilePage = lazy(() => import('../pages/AdminProfilePage').then((m) => ({ default: m.AdminProfilePage })));
const AdminDashboardPage = lazy(() => import('../pages/AdminDashboardPage').then((m) => ({ default: m.AdminDashboardPage })));
const AdminDeliveryPartnersPage = lazy(() => import('../pages/AdminDeliveryPartnersPage').then((m) => ({ default: m.AdminDeliveryPartnersPage })));
const AdminOrdersPage = lazy(() => import('../pages/AdminOrdersPage').then((m) => ({ default: m.AdminOrdersPage })));
const AdminPaymentsRefundsPage = lazy(() => import('../pages/AdminPaymentsRefundsPage').then((m) => ({ default: m.AdminPaymentsRefundsPage })));
const AdminCouponsPage = lazy(() => import('../pages/AdminCouponsPage').then((m) => ({ default: m.AdminCouponsPage })));
const AdminSupportAuditPage = lazy(() => import('../pages/AdminSupportAuditPage').then((m) => ({ default: m.AdminSupportAuditPage })));
const AdminAnalyticsPage = lazy(() => import('../pages/AdminAnalyticsPage').then((m) => ({ default: m.AdminAnalyticsPage })));
const AdminRestaurantDetailPage = lazy(() => import('../pages/AdminRestaurantDetailPage').then((m) => ({ default: m.AdminRestaurantDetailPage })));
const AdminRestaurantsPage = lazy(() => import('../pages/AdminRestaurantsPage').then((m) => ({ default: m.AdminRestaurantsPage })));
const AdminUsersPage = lazy(() => import('../pages/AdminUsersPage').then((m) => ({ default: m.AdminUsersPage })));

const OwnerAnalyticsPage = lazy(() => import('../pages/OwnerAnalyticsPage').then((m) => ({ default: m.OwnerAnalyticsPage })));
const OwnerOrderDetailPage = lazy(() => import('../pages/OwnerOrderDetailPage').then((m) => ({ default: m.OwnerOrderDetailPage })));
const OwnerOrdersPage = lazy(() => import('../pages/OwnerOrdersPage').then((m) => ({ default: m.OwnerOrdersPage })));
const FoodCategoriesPage = lazy(() => import('../pages/FoodCategoriesPage').then((m) => ({ default: m.FoodCategoriesPage })));
const FoodCustomizationPage = lazy(() => import('../pages/FoodCustomizationPage').then((m) => ({ default: m.FoodCustomizationPage })));
const FoodFormPage = lazy(() => import('../pages/FoodFormPage').then((m) => ({ default: m.FoodFormPage })));
const FoodListingPage = lazy(() => import('../pages/FoodListingPage').then((m) => ({ default: m.FoodListingPage })));
const InventoryManagementPage = lazy(() => import('../pages/InventoryManagementPage').then((m) => ({ default: m.InventoryManagementPage })));
const RestaurantDashboardPage = lazy(() => import('../pages/RestaurantDashboardPage').then((m) => ({ default: m.RestaurantDashboardPage })));
const RestaurantFormPage = lazy(() => import('../pages/RestaurantFormPage').then((m) => ({ default: m.RestaurantFormPage })));
const RestaurantHoursPage = lazy(() => import('../pages/RestaurantHoursPage').then((m) => ({ default: m.RestaurantHoursPage })));
const RestaurantProfilePage = lazy(() => import('../pages/RestaurantProfilePage').then((m) => ({ default: m.RestaurantProfilePage })));

const DeliveryProfilePage = lazy(() => import('../pages/DeliveryProfilePage').then((m) => ({ default: m.DeliveryProfilePage })));
const DeliveryDashboardPage = lazy(() => import('../pages/DeliveryDashboardPage').then((m) => ({ default: m.DeliveryDashboardPage })));
const DeliveryHistoryPage = lazy(() => import('../pages/DeliveryHistoryPage').then((m) => ({ default: m.DeliveryHistoryPage })));
const DeliveryEarningsPage = lazy(() => import('../pages/DeliveryEarningsPage').then((m) => ({ default: m.DeliveryEarningsPage })));

function HomeOrRoleRedirect() {
  const { isAuthenticated, user } = useAuth();
  if (isAuthenticated && user && !user.roles.includes('CUSTOMER')) {
    return <Navigate to={getDefaultRouteForRoles(user.roles, user.status)} replace />;
  }
  return <CustomerHomePage />;
}

export function AppRoutes() {
  return (
    <Suspense fallback={<LoadingSkeleton />}>
      <Routes>
      {/* Public Landing & Canonical Redirect Routes */}
      <Route path="/" element={<HomeOrRoleRedirect />} />
      <Route path="/system-status" element={
        <ProtectedRoute allowedRoles={['ADMIN']}>
          <SystemHealthPage />
        </ProtectedRoute>
      } />

      {/* Customer Home & Public Discovery Routes */}
      <Route path="/home" element={<HomeOrRoleRedirect />} />
      <Route path="/customer/home" element={<Navigate to="/home" replace />} />
      <Route path="/restaurants" element={<CustomerRestaurantsPage />} />
      <Route path="/restaurants/:restaurantId" element={<CustomerRestaurantDetailPage />} />
      <Route path="/restaurants/:restaurantId/foods/:foodId" element={<CustomerFoodDetailPage />} />

      <Route path="/login" element={<LoginPage />} />
      <Route path="/register/customer" element={<CustomerRegisterPage />} />
      <Route path="/register/restaurant" element={<RestaurantRegisterPage />} />
      <Route path="/register/delivery" element={<DeliveryRegisterPage />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route path="/access-denied" element={<AccessDeniedPage />} />

      {/* Customer Portal Protected Routes */}
      <Route
        path="/customer/profile"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/wishlist"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerWishlistPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/addresses"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerAddressesPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/cart"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CartPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/checkout"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CheckoutPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/payment/status"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <PaymentStatusPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/orders"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerOrdersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/orders/:orderId"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerOrderDetailPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/orders/:orderId/confirmation"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <OrderConfirmationPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/scheduled-orders"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerScheduledOrdersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/support"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerSupportPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/customer/rewards"
        element={
          <ProtectedRoute allowedRoles={['CUSTOMER']}>
            <CustomerRewardsPage />
          </ProtectedRoute>
        }
      />

      {/* Restaurant Owner Portal Protected Routes */}
      <Route
        path="/restaurant/profile"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <RestaurantProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/dashboard"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <RestaurantDashboardPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/new"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <RestaurantFormPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/edit"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <RestaurantFormPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/hours"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <RestaurantHoursPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/categories"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <FoodCategoriesPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/foods"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <FoodListingPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/foods/new"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <FoodFormPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/foods/:foodId/edit"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <FoodFormPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/foods/:foodId/customizations"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <FoodCustomizationPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/inventory"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <InventoryManagementPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/orders"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <OwnerOrdersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/orders/:orderId"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <OwnerOrderDetailPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/restaurant/manage/:restaurantId/analytics"
        element={
          <ProtectedRoute allowedRoles={['RESTAURANT_OWNER']}>
            <OwnerAnalyticsPage />
          </ProtectedRoute>
        }
      />

      {/* Delivery Partner Portal Protected Routes */}
      <Route
        path="/delivery/dashboard"
        element={
          <ProtectedRoute allowedRoles={['DELIVERY_PARTNER']}>
            <DeliveryDashboardPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/delivery/history"
        element={
          <ProtectedRoute allowedRoles={['DELIVERY_PARTNER']}>
            <DeliveryHistoryPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/delivery/earnings"
        element={
          <ProtectedRoute allowedRoles={['DELIVERY_PARTNER']}>
            <DeliveryEarningsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/delivery/profile"
        element={
          <ProtectedRoute allowedRoles={['DELIVERY_PARTNER']}>
            <DeliveryProfilePage />
          </ProtectedRoute>
        }
      />

      {/* Admin Portal Protected Routes */}
      <Route
        path="/admin/dashboard"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminDashboardPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/delivery-partners"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminDeliveryPartnersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/orders"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminOrdersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/payments-refunds"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminPaymentsRefundsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/coupons"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminCouponsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/support-audit"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminSupportAuditPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/analytics"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAnalyticsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/profile"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/users"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminUsersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/restaurants"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminRestaurantsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/restaurants/:restaurantId"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminRestaurantDetailPage />
          </ProtectedRoute>
        }
      />

      <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  );
}
