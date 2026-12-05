export interface CuratedRoutePreset {
  id: string;
  title: string;
  region: string;
  origin: string;
  destination: string;
  distanceKm: number;
  estDurationHours: number;
  difficulty: 'Easy' | 'Moderate' | 'Technical';
  highlights: string;
  terrain: string;
}

export const CURATED_RIDING_ROUTES: CuratedRoutePreset[] = [
  {
    id: 'nandi-hills',
    title: 'Nandi Hills Sunrise Twisties',
    region: 'Karnataka · Bengaluru North',
    origin: 'Bengaluru, Karnataka',
    destination: 'Nandi Hills, Karnataka',
    distanceKm: 62,
    estDurationHours: 1.5,
    difficulty: 'Moderate',
    highlights: '40+ smooth switchbacks & cooler summit mist',
    terrain: 'Tarmac Ghats',
  },
  {
    id: 'mullayanagiri',
    title: 'Chikmagalur Coffee & Ridge Run',
    region: 'Karnataka · Western Ghats',
    origin: 'Chikmagalur, Karnataka',
    destination: 'Mullayanagiri Peak, Karnataka',
    distanceKm: 34,
    estDurationHours: 1.2,
    difficulty: 'Technical',
    highlights: 'Steep narrow ridge climb · Check brake pads before descent',
    terrain: 'Mountain Ridge',
  },
  {
    id: 'ooty-kalhatti',
    title: 'Masinagudi 36-Hairpin Ascent',
    region: 'Tamil Nadu · Nilgiris',
    origin: 'Masinagudi, Tamil Nadu',
    destination: 'Ooty, Tamil Nadu',
    distanceKm: 32,
    estDurationHours: 1.3,
    difficulty: 'Technical',
    highlights: '36 tight hairpins · Engine brake recommended downhill',
    terrain: 'Alpine Switchbacks',
  },
  {
    id: 'tamhini-ghat',
    title: 'Mulshi to Tamhini Monsoon Pass',
    region: 'Maharashtra · Sahyadri',
    origin: 'Pune, Maharashtra',
    destination: 'Tamhini Ghat, Maharashtra',
    distanceKm: 70,
    estDurationHours: 1.9,
    difficulty: 'Moderate',
    highlights: 'Sweeping fast corners & lakeside tarmac',
    terrain: 'Ghat Highway',
  },
  {
    id: 'munnar-gap',
    title: 'Munnar Gap Road Tea Escarpment',
    region: 'Kerala · Idukki',
    origin: 'Munnar, Kerala',
    destination: 'Pooppara, Kerala',
    distanceKm: 42,
    estDurationHours: 1.2,
    difficulty: 'Easy',
    highlights: 'Freshly paved canyon sweepers & scenic stops',
    terrain: 'Highland Highway',
  },
  {
    id: 'khardung-la',
    title: 'Leh to Khardung La High Pass',
    region: 'Ladakh · Himalayas',
    origin: 'Leh, Ladakh',
    destination: 'Khardung La, Ladakh',
    distanceKm: 39,
    estDurationHours: 1.8,
    difficulty: 'Technical',
    highlights: '5,359m altitude · Thin air tuning & gravel patches',
    terrain: 'High-Altitude Pass',
  },
];
