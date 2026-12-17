import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AxiosError, AxiosHeaders } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { healthService } from '../services/healthService';
import { profileService } from '../services/profileService';
import type { ApiResponse } from '../types/api';
import type { UserProfileSummary } from '../types/auth';
import type { HealthStatusData } from '../types/health';
import { clearStoredSession, saveStoredSession } from '../utils/sessionStorage';

vi.mock('../services/healthService', () => ({
  healthService: {
    fetchHealth: vi.fn(),
  },
}));

vi.mock('../services/profileService', () => ({
  profileService: {
    getMyProfile: vi.fn(),
  },
}));

const mockedFetchHealth = vi.mocked(healthService.fetchHealth);
const mockedGetMyProfile = vi.mocked(profileService.getMyProfile);

const adminUser: UserProfileSummary = {
  id: 1,
  uuid: 'admin-uuid',
  fullName: 'Platform Admin',
  email: 'admin@foodfly.local',
  phone: '+919840000000',
  status: 'ACTIVE',
  roles: ['ADMIN'],
  emailVerified: true,
  phoneVerified: true,
  preferredLanguage: 'en',
  createdAt: '2026-12-07T15:30:00Z',
};

const healthyPayload: ApiResponse<HealthStatusData> = {
  success: true,
  message: 'FoodFly backend is operational',
  timestamp: '2026-12-07T15:30:00Z',
  data: {
    service: 'foodfly-backend',
    status: 'UP',
    version: '0.1.0',
    environment: 'dev',
    serviceRegion: 'Chennai, India',
    timestamp: '2026-12-07T15:30:00Z',
    database: {
      status: 'UP',
      engine: 'MySQL 8.0.45',
      schemaVersion: '2',
      appliedMigrations: 2,
      activeRolesCount: 4,
      activeServiceZonesCount: 1,
    },
  },
};

describe('FoodFly Phase 1 System Health App', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    saveStoredSession({
      accessToken: 'admin-token',
      refreshToken: 'admin-refresh',
      user: adminUser,
    });
    mockedGetMyProfile.mockResolvedValue({
      success: true,
      message: 'OK',
      data: adminUser,
      timestamp: '2026-12-15T10:00:00Z',
    });
    window.history.pushState({}, '', '/system-status');
  });

  it('renders loading state while backend health request is in flight', async () => {
    mockedFetchHealth.mockReturnValue(new Promise(() => {}));

    render(<App />);

    expect((await screen.findAllByText('FoodFly')).length).toBeGreaterThan(0);
    expect(screen.getByText(/Serving Chennai, India/i)).toBeInTheDocument();
    expect(screen.getByText('Checking Backend')).toBeInTheDocument();
    expect(screen.getByLabelText('Loading backend health status')).toBeInTheDocument();
  });

  it('displays live connected status and database metrics when backend responds UP', async () => {
    mockedFetchHealth.mockResolvedValueOnce(healthyPayload);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Connected')).toBeInTheDocument();
    });

    expect(mockedFetchHealth).toHaveBeenCalledWith('full');
    expect(screen.getByText('foodfly-backend (UP)')).toBeInTheDocument();
    expect(screen.getByText('MySQL 8.0.45')).toBeInTheDocument();
    expect(screen.getByText('Schema v2')).toBeInTheDocument();
    expect(screen.getByText('2 applied migrations')).toBeInTheDocument();
    expect(screen.getAllByText('Chennai, India').length).toBeGreaterThan(0);
  });

  it('displays disconnected error state when backend is unavailable and retries on click', async () => {
    const networkErr = new AxiosError(
      'Network Error',
      'ERR_NETWORK',
      undefined,
      undefined,
      undefined
    );
    mockedFetchHealth.mockRejectedValueOnce(networkErr);
    mockedFetchHealth.mockResolvedValueOnce(healthyPayload);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Disconnected')).toBeInTheDocument();
    });

    expect(screen.getByRole('alert')).toBeInTheDocument();
    expect(screen.getByText('Backend Connection Unavailable')).toBeInTheDocument();
    expect(screen.getByText('ERR_NETWORK')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Retry Check/i }));

    await waitFor(() => {
      expect(screen.getByText('Connected')).toBeInTheDocument();
    });
    expect(mockedFetchHealth).toHaveBeenCalledTimes(2);
  });

  it('switches detail mode between full and basic and queries the backend', async () => {
    mockedFetchHealth.mockResolvedValue(healthyPayload);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Connected')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /basic/i }));

    await waitFor(() => {
      expect(mockedFetchHealth).toHaveBeenCalledWith('basic');
    });
  });

  it('switches to disconnected state when backend returns HTTP 503 degraded database error', async () => {
    const err503 = new AxiosError(
      'Service Unavailable',
      'ERR_BAD_RESPONSE',
      undefined,
      undefined,
      {
        status: 503,
        statusText: 'Service Unavailable',
        headers: new AxiosHeaders(),
        config: { headers: new AxiosHeaders() },
        data: {
          success: false,
          message: 'FoodFly backend is degraded: database connectivity check failed',
          data: {
            service: 'foodfly-backend',
            status: 'DOWN',
            database: {
              status: 'DOWN',
              engine: 'MySQL',
              error: 'Communications link failure',
            },
          },
        },
      }
    );

    mockedFetchHealth.mockRejectedValueOnce(err503);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Disconnected')).toBeInTheDocument();
    });

    expect(screen.getByText('Communications link failure')).toBeInTheDocument();
    expect(screen.getByText('HTTP 503')).toBeInTheDocument();
  });

  it('blocks non-admin users from /system-status and renders clean FoodFly footer', async () => {
    const customerUser: UserProfileSummary = {
      ...adminUser,
      id: 31,
      fullName: 'Customer User',
      email: 'cust@foodfly.in',
      roles: ['CUSTOMER'],
    };
    saveStoredSession({
      accessToken: 'cust-token',
      refreshToken: 'cust-refresh',
      user: customerUser,
    });
    mockedGetMyProfile.mockResolvedValue({
      success: true,
      message: 'OK',
      data: customerUser,
      timestamp: '2026-12-15T10:00:00Z',
    });
    window.history.pushState({}, '', '/system-status');

    render(<App />);

    await waitFor(() => {
      expect(window.location.pathname).toBe('/access-denied');
    });

    clearStoredSession();
    window.history.pushState({}, '', '/login');
    render(<App />);
    expect(screen.getAllByText(/Delicious food\. Delivered to your doorstep\./i).length).toBeGreaterThan(0);
    expect(screen.queryByText(/Quarkus/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/OpenAPI Docs/i)).not.toBeInTheDocument();
  });
});
