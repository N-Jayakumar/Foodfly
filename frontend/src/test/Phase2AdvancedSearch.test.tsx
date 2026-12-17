import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { CustomerRestaurantsPage } from '../pages/CustomerRestaurantsPage';
import { discoveryService } from '../services/discoveryService';

vi.mock('../services/discoveryService', () => ({
  discoveryService: {
    getSuggestions: vi.fn(),
    listRestaurants: vi.fn(),
    searchFoods: vi.fn(),
  },
}));

vi.mock('../components/CustomerFoodCard', () => ({
  CustomerFoodCard: ({ food }: { food: { name: string } }) => <div>{food.name}</div>,
}));

vi.mock('../components/CustomerRestaurantCard', () => ({
  CustomerRestaurantCard: ({ restaurant }: { restaurant: { name: string } }) => (
    <div>{restaurant.name}</div>
  ),
}));

describe('Phase 2 Advanced Search & Discovery UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(discoveryService.listRestaurants).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      meta: { page: 0, size: 12, totalElements: 0, totalPages: 0 },
      timestamp: new Date().toISOString(),
    });
    vi.mocked(discoveryService.searchFoods).mockResolvedValue({
      success: true,
      message: 'ok',
      data: [],
      meta: { page: 0, size: 12, totalElements: 0, totalPages: 0 },
      timestamp: new Date().toISOString(),
    });
    vi.mocked(discoveryService.getSuggestions).mockResolvedValue({
      success: true,
      message: 'ok',
      data: {
        query: 'Biryani',
        foods: [
          {
            id: 10,
            name: 'Chicken Dum Biryani',
            imageUrl: null,
            effectivePrice: 249,
            restaurantId: 1,
            restaurantName: 'Chennai Spice House',
            dietaryType: 'NON_VEG',
          },
        ],
        restaurants: [
          {
            id: 1,
            name: 'Chennai Spice House',
            locality: 'Adyar',
            logoUrl: null,
            cuisines: ['South Indian'],
            ratingAvg: 4.5,
            estimatedPrepMinutes: 25,
            open: true,
          },
        ],
      },
      timestamp: new Date().toISOString(),
    });
  });

  it('shows debounced live suggestions and allows clearing search', async () => {
    render(
      <MemoryRouter initialEntries={['/restaurants']}>
        <CustomerRestaurantsPage />
      </MemoryRouter>
    );

    const input = screen.getByLabelText('Search restaurants, dishes or localities');
    fireEvent.change(input, { target: { value: 'Biryani' } });

    await waitFor(() => {
      expect(discoveryService.getSuggestions).toHaveBeenCalledWith('Biryani', 5);
    });
    expect(await screen.findByText('Chicken Dum Biryani')).toBeInTheDocument();

    fireEvent.click(screen.getByLabelText('Clear search'));
    await waitFor(() => {
      expect((input as HTMLInputElement).value).toBe('');
    });
  });

  it('passes food price, rating, delivery time, and open filters and clears active chips', async () => {
    render(
      <MemoryRouter initialEntries={['/restaurants?tab=foods&minPrice=100&maxPrice=400&minRating=4.0&maxDeliveryMinutes=35']}>
        <CustomerRestaurantsPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(discoveryService.searchFoods).toHaveBeenCalledWith(
        expect.objectContaining({
          minPrice: 100,
          maxPrice: 400,
          minRating: 4,
          maxDeliveryMinutes: 35,
        })
      );
    });

    expect(screen.getByText('Min ₹100')).toBeInTheDocument();
    expect(screen.getByText('Max ₹400')).toBeInTheDocument();
    expect(screen.getByText('Rating 4.0+')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Under 35 mins/i })).toBeInTheDocument();

    fireEvent.click(screen.getAllByRole('button', { name: /Clear All Filters/i })[0]);
    await waitFor(() => {
      expect(screen.queryByText('Min ₹100')).not.toBeInTheDocument();
    });
  });

  it('opens and closes mobile filter drawer', async () => {
    render(
      <MemoryRouter initialEntries={['/restaurants?tab=foods']}>
        <CustomerRestaurantsPage />
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: /Filters/i }));
    expect(screen.getByRole('dialog', { name: 'Filter results' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Apply Filters' }));
    expect(screen.queryByRole('dialog', { name: 'Filter results' })).not.toBeInTheDocument();
  });

  it('shows error state and retries on failure', async () => {
    vi.mocked(discoveryService.listRestaurants).mockRejectedValueOnce(new Error('Network error'));

    render(
      <MemoryRouter initialEntries={['/restaurants']}>
        <CustomerRestaurantsPage />
      </MemoryRouter>
    );

    const retryBtn = await screen.findByRole('button', { name: 'Retry' });
    fireEvent.click(retryBtn);

    await waitFor(() => {
      expect(discoveryService.listRestaurants).toHaveBeenCalledTimes(2);
    });
  });
});
