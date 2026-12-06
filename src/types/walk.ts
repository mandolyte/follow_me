export interface Coordinate {
  lat: number;
  lng: number;
  timestamp: number;
  accuracy?: number;
  altitude?: number | null;
}

export type DistanceUnit = 'mi' | 'km';

export type CompressionAction = 'added' | 'overwritten';

export interface AppSettings {
  unit: DistanceUnit;
  maxSavedWalks: number; // 1..99
}

export interface WalkRecord {
  id: string;
  walkNumber: number;
  slot: number;
  startedAt: number;
  endedAt: number;
  durationMs: number;
  distanceMeters: number;
  averageSpeedMps: number;
  rawPointCount: number;
  coordinates: Coordinate[];
  isSimulated?: boolean;
}

export interface WalkStorageState {
  nextWalkNumber: number;
  walks: WalkRecord[];
}
