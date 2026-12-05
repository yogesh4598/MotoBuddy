import {
  createContext,
  type ReactNode,
  useCallback,
  useContext,
  useEffect,
  useState,
} from 'react';
import {
  fuelService,
  maintenanceService,
  motorcycleService,
  tripService,
  userService,
} from '../services';
import type {
  EmergencyContact,
  FuelEntry,
  MaintenanceRecord,
  Motorcycle,
  RiderPreferences,
  Trip,
  VehicleDocument,
} from '../types';
import { useAuth } from './authStore';

const ACTIVE_BIKE_STORAGE_KEY = 'motobuddy_active_bike_id';

function readStoredBikeId(): string | null {
  try {
    return typeof window !== 'undefined' ? window.localStorage.getItem(ACTIVE_BIKE_STORAGE_KEY) : null;
  } catch {
    return null;
  }
}

function writeStoredBikeId(id: string | null) {
  try {
    if (typeof window === 'undefined') return;
    if (id) {
      window.localStorage.setItem(ACTIVE_BIKE_STORAGE_KEY, id);
    } else {
      window.localStorage.removeItem(ACTIVE_BIKE_STORAGE_KEY);
    }
  } catch {
    // Ignore storage access errors in restricted contexts
  }
}

const DEFAULT_PREFERENCES: RiderPreferences = {
  useKm: true,
  offlineMapCache: true,
  weatherAlerts: true,
  maintenanceAlerts: true,
  cornerCoachAlerts: true,
};

interface RiderDataContextValue {
  motorcycles: Motorcycle[];
  activeBike: Motorcycle | null;
  maintenance: MaintenanceRecord[];
  trips: Trip[];
  fuelEntries: FuelEntry[];
  contacts: EmergencyContact[];
  documents: VehicleDocument[];
  preferences: RiderPreferences;
  isLoading: boolean;
  loadError: string | null;
  reloadAll: () => Promise<void>;
  selectActiveBike: (id: string) => void;
  saveActiveBike: (bike: Motorcycle) => Promise<Motorcycle>;
  deleteBike: (id: string) => Promise<void>;
  addMaintenanceRecord: (record: MaintenanceRecord) => Promise<void>;
  deleteMaintenanceRecord: (id: string) => Promise<void>;
  addTrip: (trip: Trip) => Promise<void>;
  deleteTrip: (id: string) => Promise<void>;
  addFuelEntry: (entry: FuelEntry) => Promise<void>;
  deleteFuelEntry: (id: string) => Promise<void>;
  saveRiderMetadata: (next: {
    emergencyContacts?: EmergencyContact[];
    vehicleDocuments?: VehicleDocument[];
    preferences?: RiderPreferences;
  }) => Promise<void>;
}

const RiderDataContext = createContext<RiderDataContextValue | null>(null);

export function RiderDataProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated, user } = useAuth();

  const [motorcycles, setMotorcycles] = useState<Motorcycle[]>([]);
  const [selectedBikeId, setSelectedBikeId] = useState<string | null>(() => readStoredBikeId());
  const [maintenance, setMaintenance] = useState<MaintenanceRecord[]>([]);
  const [trips, setTrips] = useState<Trip[]>([]);
  const [fuelEntries, setFuelEntries] = useState<FuelEntry[]>([]);
  const [contacts, setContacts] = useState<EmergencyContact[]>([]);
  const [documents, setDocuments] = useState<VehicleDocument[]>([]);
  const [preferences, setPreferences] = useState<RiderPreferences>(DEFAULT_PREFERENCES);
  const [isLoading, setIsLoading] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  const reloadAll = useCallback(async () => {
    if (!isAuthenticated) return;
    setIsLoading(true);
    setLoadError(null);
    try {
      const [bikesRes, maintRes, tripsRes, fuelRes, riderRes] = await Promise.all([
        motorcycleService.getMotorcycles(),
        maintenanceService.getRecords(),
        tripService.getTrips(),
        fuelService.getEntries(),
        userService.getRiderDataBundle(),
      ]);
      setMotorcycles(Array.isArray(bikesRes) ? bikesRes : []);
      setMaintenance(Array.isArray(maintRes) ? maintRes : []);
      setTrips(Array.isArray(tripsRes) ? tripsRes : []);
      setFuelEntries(Array.isArray(fuelRes) ? fuelRes : []);
      setContacts(riderRes?.emergencyContacts ?? []);
      setDocuments(riderRes?.vehicleDocuments ?? []);
      setPreferences({
        ...DEFAULT_PREFERENCES,
        ...(riderRes?.preferences ?? {}),
      });
    } catch (err) {
      setLoadError(
        err instanceof Error ? err.message : 'Unable to fetch data from MotoBuddy server.'
      );
    } finally {
      setIsLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    if (isAuthenticated) {
      void reloadAll();
    } else {
      setMotorcycles([]);
      setMaintenance([]);
      setTrips([]);
      setFuelEntries([]);
      setContacts([]);
      setDocuments([]);
      setPreferences(DEFAULT_PREFERENCES);
      setLoadError(null);
    }
  }, [isAuthenticated, user?.id, reloadAll]);

  const selectActiveBike = useCallback((id: string) => {
    setSelectedBikeId(id);
    writeStoredBikeId(id);
  }, []);

  const saveActiveBike = useCallback(async (bike: Motorcycle) => {
    const saved = await motorcycleService.saveMotorcycle(bike);
    const merged = saved ?? bike;
    setMotorcycles((prev) => {
      const idx = merged.id
        ? prev.findIndex((b) => String(b.id) === String(merged.id))
        : prev.findIndex(
            (b) =>
              b.make.toLowerCase() === merged.make.toLowerCase() &&
              b.model.toLowerCase() === merged.model.toLowerCase()
          );
      if (idx >= 0) {
        const copy = [...prev];
        copy[idx] = merged;
        return copy;
      }
      return [merged, ...prev];
    });
    if (merged.id) {
      const nextId = String(merged.id);
      setSelectedBikeId(nextId);
      writeStoredBikeId(nextId);
    }
    return merged;
  }, []);

  const deleteBike = useCallback(
    async (id: string) => {
      await motorcycleService.deleteMotorcycle(id);
      const remaining = motorcycles.filter((b) => String(b.id) !== String(id));
      setMotorcycles(remaining);
      if (
        String(selectedBikeId) === String(id) ||
        !remaining.some((b) => String(b.id) === String(selectedBikeId))
      ) {
        const fallbackId = remaining[0]?.id ? String(remaining[0].id) : null;
        setSelectedBikeId(fallbackId);
        writeStoredBikeId(fallbackId);
      }
    },
    [motorcycles, selectedBikeId]
  );

  const addMaintenanceRecord = useCallback(async (record: MaintenanceRecord) => {
    const created = await maintenanceService.addRecord(record);
    const saved = created ?? { ...record, id: String(Date.now()) };
    setMaintenance((prev) => [saved, ...prev]);
  }, []);

  const deleteMaintenanceRecord = useCallback(async (id: string) => {
    await maintenanceService.deleteRecord(id);
    setMaintenance((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const addTrip = useCallback(async (trip: Trip) => {
    const created = await tripService.addTrip(trip);
    const saved = created ?? { ...trip, id: String(Date.now()) };
    setTrips((prev) => [saved, ...prev]);
  }, []);

  const deleteTrip = useCallback(async (id: string) => {
    await tripService.deleteTrip(id);
    setTrips((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const addFuelEntry = useCallback(async (entry: FuelEntry) => {
    const created = await fuelService.addEntry(entry);
    const saved = created ?? { ...entry, id: String(Date.now()) };
    setFuelEntries((prev) => [saved, ...prev]);
  }, []);

  const deleteFuelEntry = useCallback(async (id: string) => {
    await fuelService.deleteEntry(id);
    setFuelEntries((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const saveRiderMetadata = useCallback(
    async (next: {
      emergencyContacts?: EmergencyContact[];
      vehicleDocuments?: VehicleDocument[];
      preferences?: RiderPreferences;
    }) => {
      const bundle = {
        emergencyContacts: next.emergencyContacts ?? contacts,
        vehicleDocuments: next.vehicleDocuments ?? documents,
        preferences: next.preferences ?? preferences,
      };
      const synced = await userService.saveRiderDataBundle(bundle);
      setContacts(synced?.emergencyContacts ?? bundle.emergencyContacts);
      setDocuments(synced?.vehicleDocuments ?? bundle.vehicleDocuments);
      setPreferences({
        ...DEFAULT_PREFERENCES,
        ...(synced?.preferences ?? bundle.preferences),
      });
    },
    [contacts, documents, preferences]
  );

  const activeBike =
    (selectedBikeId
      ? motorcycles.find((b) => String(b.id) === String(selectedBikeId))
      : null) ??
    motorcycles[0] ??
    null;

  return (
    <RiderDataContext.Provider
      value={{
        motorcycles,
        activeBike,
        maintenance,
        trips,
        fuelEntries,
        contacts,
        documents,
        preferences,
        isLoading,
        loadError,
        reloadAll,
        selectActiveBike,
        saveActiveBike,
        deleteBike,
        addMaintenanceRecord,
        deleteMaintenanceRecord,
        addTrip,
        deleteTrip,
        addFuelEntry,
        deleteFuelEntry,
        saveRiderMetadata,
      }}
    >
      {children}
    </RiderDataContext.Provider>
  );
}

export function useRiderData(): RiderDataContextValue {
  const ctx = useContext(RiderDataContext);
  if (!ctx) throw new Error('useRiderData must be used inside RiderDataProvider');
  return ctx;
}
