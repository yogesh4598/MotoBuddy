import { describe, expect, it } from 'vitest';
import { analyzeAcousticPcmLocally } from '../utilities/acousticWav';
import { parseReceiptTextLocally } from '../utilities/billParserLocal';
import { diagnoseOffline } from '../utilities/mechanicKnowledgeBase';
import {
  analyzeUpcomingCurve,
  buildGpxXml,
  buildRideCardMetrics,
  formatElapsedTime,
} from '../utilities/rideTrack';

describe('Offline AI Mechanic, Bill Parser & Ride Telemetry', () => {
  const testBike = { make: 'Hero', model: 'Splendor Plus', year: 2023, odometerKm: 8500 };

  it('diagnoses battery, brake, and factory spec queries offline', () => {
    const battery = diagnoseOffline("Engine won't start and rapid relay click", testBike);
    expect(battery.isOffline).toBe(true);
    expect(battery.content).toContain('DEAD 12V BATTERY');

    const brakes = diagnoseOffline('Front brake lever feels spongy and soft', testBike);
    expect(brakes.isWarning).toBe(true);
    expect(brakes.content).toContain('BRAKE FLUID');

    const specs = diagnoseOffline('What is the tyre pressure and oil viscosity spec?', testBike);
    expect(specs.content).toContain('Splendor Plus');
    expect(specs.content).toContain('10W-30');
  });

  it('asks clarifying follow-up on vague clicking symptoms', () => {
    const vague = diagnoseOffline('weird click sound', testBike);
    expect(vague.content).toContain('1.');
    expect(vague.content).toContain('3.');
  });

  it('parses completed vs upcoming service invoices locally', () => {
    const completed = parseReceiptTextLocally(
      'Tax Invoice Paid\nOdo: 8400 km\nMotul 10W40 Engine Oil + Chain Lube\nGrand Total Rs 1550\nNext due at 13400 km',
      8500
    );
    expect(completed.isUpcomingService).toBe(false);
    expect(completed.odometerKm).toBe(8400);
    expect(completed.nextDueOdometerKm).toBe(13400);
    expect(completed.totalCost).toContain('1550');

    const upcoming = parseReceiptTextLocally(
      'Upcoming Service Reminder scheduled at 13500 km for Brake Pads inspection',
      8500
    );
    expect(upcoming.isUpcomingService).toBe(true);
    expect(upcoming.odometerKm).toBe(13500);
  });

  it('exports valid GPX 1.1 XML and detects sharp bends in Corner Coach', () => {
    const gpx = buildGpxXml('Nandi Run', 'Aprilia RS 457', {
      maxLeftLeanDeg: 0,
      maxRightLeanDeg: 0,
      elevationGainMeters: 120,
      minAltitudeMeters: 900,
      maxAltitudeMeters: 1020,
      avgSpeedKmH: 52,
      maxSpeedKmH: 85,
      trackPoints: [
        {
          latitude: 13.0,
          longitude: 77.6,
          altitudeMeters: 920,
          speedKmH: 48,
          bearingDeg: 90,
          leanAngleDeg: 0,
          timestampMs: 1700000000000,
        },
      ],
    });
    expect(gpx).toContain('<gpx version="1.1"');
    expect(gpx).toContain('<trkpt lat="13.000000" lon="77.600000">');
    expect(formatElapsedTime(3665)).toBe('1:01:05');

    // Construct a sharp 90-deg turn ~80m ahead of rider
    const pts = [
      { lat: 13.0, lon: 77.6 },
      { lat: 13.0004, lon: 77.6 },
      { lat: 13.0008, lon: 77.6 },
      { lat: 13.001, lon: 77.6 },
      { lat: 13.001, lon: 77.6004 },
      { lat: 13.001, lon: 77.6008 },
    ];
    const alert = analyzeUpcomingCurve(13.0, 77.6, 70, 0, pts);
    expect(alert).not.toBeNull();
    expect(alert?.direction).toBe('RIGHT');
  });

  it('builds formatted ride telemetry card metrics in km and miles', () => {
    const summary = {
      maxLeftLeanDeg: 18,
      maxRightLeanDeg: 21,
      elevationGainMeters: 245,
      minAltitudeMeters: 800,
      maxAltitudeMeters: 1045,
      avgSpeedKmH: 60,
      maxSpeedKmH: 100,
      trackPoints: [
        {
          latitude: 13.0,
          longitude: 77.6,
          altitudeMeters: 800,
          speedKmH: 50,
          bearingDeg: 0,
          leanAngleDeg: 0,
          timestampMs: 1700000000000,
        },
        {
          latitude: 13.02,
          longitude: 77.62,
          altitudeMeters: 1045,
          speedKmH: 100,
          bearingDeg: 45,
          leanAngleDeg: 21,
          timestampMs: 1700000600000,
        },
      ],
    };

    const kmCard = buildRideCardMetrics({
      tripTitle: 'Nandi Sunrise Run',
      bikeName: 'Aprilia RS 457',
      distanceKm: 42.5,
      elapsedSeconds: 3665,
      summary,
      useKm: true,
      dateLabel: '2026-12-05',
    });
    expect(kmCard.distanceLabel).toBe('42.5 km');
    expect(kmCard.durationLabel).toBe('1:01:05');
    expect(kmCard.topSpeedLabel).toBe('100 km/h');
    expect(kmCard.elevationGainLabel).toBe('+245 m');
    expect(kmCard.gpsPointsLabel).toBe('2');

    const miCard = buildRideCardMetrics({
      tripTitle: 'Nandi Sunrise Run',
      bikeName: 'Aprilia RS 457',
      distanceKm: 100,
      elapsedSeconds: 3600,
      summary,
      useKm: false,
      dateLabel: '2026-12-05',
    });
    expect(miCard.distanceLabel).toBe('62.1 mi');
    expect(miCard.topSpeedLabel).toBe('62 mph');
  });

  it('enforces strict audio gating, invoice km-vs-cost exclusions, and gibberish rejection', () => {
    const quiet = analyzeAcousticPcmLocally(new Int16Array(16000), 'Aprilia RS 457');
    expect(quiet.condition).toBe('SIGNAL_TOO_QUIET');
    expect(quiet.confidence).toBe(0);

    const clipped = analyzeAcousticPcmLocally(new Int16Array(16000).fill(32767), 'Aprilia RS 457');
    expect(clipped.condition).toBe('AUDIO_CLIPPED');
    expect(clipped.confidence).toBe(0);

    const shortClip = analyzeAcousticPcmLocally(new Int16Array(500).fill(4000), 'Aprilia RS 457');
    expect(shortClip.condition).toBe('INSUFFICIENT_AUDIO');
    expect(shortClip.confidence).toBe(0);

    const kmBill = parseReceiptTextLocally(
      'Odometer: 12500 km\nTotal km: 12500 km\nMotul Engine Oil\nTotal Payable Rs 1350',
      12500
    );
    expect(kmBill.hasExtractableSignals).toBe(true);
    expect(kmBill.totalCost).toBe('Rs 1350');

    const junkBill = parseReceiptTextLocally('hello world screenshot', 12500);
    expect(junkBill.hasExtractableSignals).toBe(false);

    const gibberish = diagnoseOffline('xzqv kkk', testBike);
    expect(gibberish.isWarning).toBeFalsy();
    expect(gibberish.content).toContain('could not interpret');
  });
});
