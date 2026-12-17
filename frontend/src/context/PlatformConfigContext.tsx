import { createContext, useContext, type ReactNode } from 'react';
import { API_BASE_URL } from '../services/httpClient';
import { deriveSwaggerUrl } from '../utils/formatters';

export interface PlatformConfig {
  appName: string;
  defaultCity: string;
  apiBaseUrl: string;
  swaggerUiUrl: string;
}

const defaultConfig: PlatformConfig = {
  appName: import.meta.env.VITE_APP_NAME?.trim() || 'FoodFly',
  defaultCity: import.meta.env.VITE_DEFAULT_CITY?.trim() || 'Chennai, India',
  apiBaseUrl: API_BASE_URL,
  swaggerUiUrl: deriveSwaggerUrl(API_BASE_URL),
};

const PlatformConfigContext = createContext<PlatformConfig>(defaultConfig);

export function PlatformConfigProvider({ children }: { children: ReactNode }) {
  return (
    <PlatformConfigContext.Provider value={defaultConfig}>
      {children}
    </PlatformConfigContext.Provider>
  );
}

export function usePlatformConfig(): PlatformConfig {
  return useContext(PlatformConfigContext);
}
