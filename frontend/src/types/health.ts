export type HealthDetailMode = 'full' | 'basic';

export interface DatabaseHealth {
  status: 'UP' | 'DOWN';
  engine: string;
  schemaVersion?: string | null;
  appliedMigrations?: number | null;
  activeRolesCount?: number | null;
  activeServiceZonesCount?: number | null;
  error?: string | null;
}

export interface HealthStatusData {
  service: string;
  status: 'UP' | 'DOWN';
  version: string;
  environment: string;
  serviceRegion: string;
  timestamp: string;
  database: DatabaseHealth;
}

export type ConnectionState = 'loading' | 'connected' | 'disconnected';
