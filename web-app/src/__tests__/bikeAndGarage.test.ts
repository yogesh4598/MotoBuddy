import { describe, expect, it } from 'vitest';
import {
  BIKE_SPECS_CATALOG,
  findBikeEconomy,
  findBikeSpec,
} from '../utilities/bikeSpecsCatalog';
import {
  analyzeFuelEconomy,
  calculateAverageMileage,
  computeDocumentExpiry,
  computePreRideReadiness,
  computeRiderBadges,
  forecastComponentHealth,
} from '../utilities/smartGarage';
import { buildCsvString, escapeCsvCell } from '../utilities/exportCsv';

describe('BikeSpecsCatalog & SmartGarageIntelligence', () => {
  it('contains all 60 catalog models including common Indian commuters and sport bikes', () => {
    expect(BIKE_SPECS_CATALOG.length).toBe(60);
    expect(findBikeSpec('Hero', 'Splendor Plus').engineOilGrade).toContain('10W-30');
    expect(findBikeSpec('Aprilia', 'RS 457').coldTyrePsiFront).toBe(32);
    expect(findBikeSpec('Aprilia', 'RS 457').coldTyrePsiRear).toBe(36);
    expect(findBikeSpec('Honda', 'Activa 6G').model).toBe('Activa 6G');
    expect(findBikeEconomy('Hero', 'Splendor Plus').kmPerLiter).toBe(65);

    // Expanded 60-bike catalog & strict alias disambiguation checks
    expect(findBikeSpec('Royal Enfield', 'Guerrilla 450').coldTyrePsiFront).toBe(32);
    expect(findBikeSpec('Royal Enfield', 'Super Meteor 650').engineOilGrade).toContain('10W-50');
    expect(findBikeSpec('TVS', 'Jupiter 125').model).toBe('Jupiter 125');
    expect(findBikeSpec('TVS', 'Ntorq 125').model).toBe('Ntorq 125');
    expect(findBikeSpec('Honda', 'CB350RS').model).toBe('CB350RS');
    expect(findBikeSpec('Triumph', 'Scrambler 400 X').model).toBe('Scrambler 400 X');
    expect(findBikeSpec('Yezdi', 'Adventure').make).toBe('Yezdi');
    expect(findBikeSpec('Kawasaki', 'Z900').coldTyrePsiRear).toBe(42);
    expect(findBikeSpec('Ducati', 'Monster').engineOilGrade).toContain('15W-50');
    expect(findBikeEconomy('Yamaha', 'Aerox 155').kmPerLiter).toBe(40);
  });

  it('returns uncalibrated state when no service bills exist for a component', () => {
    const forecasts = forecastComponentHealth(
      { make: 'Aprilia', model: 'RS 457', year: 2024, odometerKm: 4200 },
      []
    );
    expect(forecasts).toHaveLength(5);
    expect(forecasts.every((f) => !f.hasBillBasis && f.healthPercent === null)).toBe(true);
  });

  it('computes health percentage strictly from logged completed or upcoming service bills', () => {
    const forecasts = forecastComponentHealth(
      { make: 'Hero', model: 'Splendor Plus', year: 2023, odometerKm: 5500 },
      [
        {
          id: '1',
          title: 'Engine Oil Change',
          category: 'Engine Oil',
          date: '2026-01-10',
          odometerKm: 5000,
          isCompleted: true,
        },
        {
          id: '2',
          title: 'Brake Pads Service Due',
          category: 'Brakes',
          date: '2026-05-01',
          odometerKm: 6000,
          isCompleted: false,
        },
      ]
    );

    const oil = forecasts.find((f) => f.componentName.startsWith('Engine Oil'));
    const brakes = forecasts.find((f) => f.componentName.startsWith('Brake Pads'));
    expect(oil?.hasBillBasis).toBe(true);
    expect(oil?.healthPercent).toBeGreaterThan(70);
    expect(brakes?.hasBillBasis).toBe(true);
    expect(brakes?.remainingKm).toBe(500);
  });

  it('calculates tank-to-tank fuel economy and flags >=15% drop anomalies', () => {
    const logs = [
      { id: '1', date: '2026-01-01', odometerKm: 1000, liters: 5, pricePerLiter: 100, totalCost: 500 },
      { id: '2', date: '2026-01-10', odometerKm: 1200, liters: 5, pricePerLiter: 100, totalCost: 500 }, // 40 km/L
      { id: '3', date: '2026-01-20', odometerKm: 1400, liters: 5, pricePerLiter: 100, totalCost: 500 }, // 40 km/L
      { id: '4', date: '2026-01-30', odometerKm: 1520, liters: 5, pricePerLiter: 100, totalCost: 500 }, // 24 km/L (-40%)
    ];
    expect(calculateAverageMileage(logs)).toBeCloseTo(520 / 15, 2);

    const report = analyzeFuelEconomy(logs, {
      make: 'Honda',
      model: 'Shine 125',
      year: 2024,
      odometerKm: 1520,
    });
    expect(report.hasAnomaly).toBe(true);
    expect(report.dropPercent).toBeGreaterThanOrEqual(15);
    expect(report.suggestedSymptomPrompt).toContain('mileage dropped');
  });

  it('evaluates document expiry statuses and unlocks earned rider badges', () => {
    expect(computeDocumentExpiry('2020-01-01').status).toBe('EXPIRED');
    expect(computeDocumentExpiry('2099-12-31').status).toBe('VALID');
    expect(computeDocumentExpiry('').status).toBe('NO_DATE');

    const badges = computeRiderBadges({
      motorcycle: { make: 'Aprilia', model: 'RS 457', year: 2024, odometerKm: 11000 },
      maintenance: [{ title: 'Oil', category: 'Engine Oil', date: '2026-01-01', odometerKm: 10000, isCompleted: true }],
      trips: [],
      fuelLogs: [],
      contacts: [{ id: '1', name: 'Mom', relationship: 'Parent', phone: '9999999999' }],
      documents: [{ id: '1', docType: 'RC', docNumber: 'KA01', expiryDate: '2099-01-01', photoUri: '', notes: '' }],
      prefs: { useKm: true, offlineMapCache: true, weatherAlerts: true, maintenanceAlerts: true },
    });

    expect(badges.find((b) => b.title === 'FIRST WRENCH')?.isUnlocked).toBe(true);
    expect(badges.find((b) => b.title === '10K MILESTONE')?.isUnlocked).toBe(true);
    expect(badges.find((b) => b.title === 'SAFETY PREPARED')?.isUnlocked).toBe(true);
    expect(badges.find((b) => b.title === 'DIY MECHANIC')?.isUnlocked).toBe(false);
  });

  it('evaluates pre-ride readiness scores across bike, wear, fuel, docs, and ICE', () => {
    const ready = computePreRideReadiness({
      motorcycle: { make: 'Aprilia', model: 'RS 457', year: 2024, odometerKm: 4000 },
      maintenance: [
        { title: 'Engine Oil Change', category: 'Engine Oil', date: '2026-01-01', odometerKm: 3900, isCompleted: true },
        { title: 'Chain Service', category: 'Chain', date: '2026-01-01', odometerKm: 3900, isCompleted: true },
        { title: 'Brake Pads', category: 'Brakes', date: '2026-01-01', odometerKm: 3900, isCompleted: true },
        { title: 'Air Filter & Plug', category: 'Filters', date: '2026-01-01', odometerKm: 3900, isCompleted: true },
        { title: 'Tyres', category: 'Tyres', date: '2026-01-01', odometerKm: 3900, isCompleted: true },
      ],
      fuelLogs: [
        { id: '1', date: '2026-01-01', odometerKm: 3000, liters: 5, pricePerLiter: 100, totalCost: 500 },
        { id: '2', date: '2026-01-10', odometerKm: 3150, liters: 5, pricePerLiter: 100, totalCost: 500 },
        { id: '3', date: '2026-01-20', odometerKm: 3300, liters: 5, pricePerLiter: 100, totalCost: 500 },
      ],
      documents: [{ id: 'd1', docType: 'Insurance', docNumber: 'POL123', expiryDate: '2099-12-31', photoUri: '', notes: '' }],
      contacts: [{ id: 'c1', name: 'SOS Contact', relationship: 'Friend', phone: '9876543210' }],
    });
    expect(ready.scorePercent).toBe(100);
    expect(ready.gradeLabel).toBe('Track & Tour Ready');
    expect(ready.checks.every((c) => c.status === 'pass')).toBe(true);

    const incomplete = computePreRideReadiness({
      motorcycle: null,
      maintenance: [],
      fuelLogs: [],
      documents: [{ id: 'd2', docType: 'PUC', docNumber: 'PUC1', expiryDate: '2020-01-01', photoUri: '', notes: '' }],
      contacts: [],
    });
    expect(incomplete.scorePercent).toBeLessThan(30);
    expect(incomplete.gradeLabel).toBe('Incomplete Prep');
    expect(incomplete.checks.some((c) => c.status === 'fail')).toBe(true);
  });

  it('escapes RFC-4180 CSV cells containing quotes, commas, or line breaks cleanly', () => {
    expect(escapeCsvCell('Normal Text')).toBe('Normal Text');
    expect(escapeCsvCell(null)).toBe('');
    expect(escapeCsvCell('IndianOil, "XP95"')).toBe('"IndianOil, ""XP95"""');
    const csv = buildCsvString(
      ['Date', 'Notes'],
      [['2026-12-05', 'Chain lube,\nRear tyre']]
    );
    expect(csv).toBe('Date,Notes\r\n2026-12-05,"Chain lube,\nRear tyre"');
  });
});
