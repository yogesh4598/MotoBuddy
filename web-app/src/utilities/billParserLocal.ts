import type { ParsedServiceBill } from '../types';

const CATEGORY_RULES: { keywords: string[]; title: string; category: string }[] = [
  {
    keywords: [
      'engine oil',
      '15w50',
      '15w-50',
      '10w40',
      '10w-40',
      '10w50',
      '10w-50',
      '10w30',
      'motul',
      'oil filter',
      'synthetic oil',
      'periodic service',
      'full service',
    ],
    title: 'Engine Oil & Filter Service',
    category: 'Engine Oil',
  },
  {
    keywords: ['chain', 'sprocket', 'lube', 'tension', 'chain slack'],
    title: 'Chain & Sprocket Service',
    category: 'Chain Lube',
  },
  {
    keywords: ['brake pad', 'brake shoe', 'caliper', 'dot 4', 'dot4', 'brake fluid', 'disc pad', 'rotor', 'brakes'],
    title: 'Brake Pad / Fluid Service',
    category: 'Brakes',
  },
  {
    keywords: ['air filter', 'spark plug', 'throttle body', 'injector', 'ignition', 'plug'],
    title: 'Air Intake & Ignition Tune-up',
    category: 'Air Filter',
  },
  {
    keywords: ['tyre', 'tire', 'puncture', 'wheel balancing', 'tread'],
    title: 'Tyre / Wheel Service',
    category: 'Tyres',
  },
  {
    keywords: ['battery', 'stator', 'rectifier', 'fuse', 'charging'],
    title: 'Battery & Electrical Service',
    category: 'Battery',
  },
  {
    keywords: ['fork seal', 'fork oil', 'shock', 'suspension'],
    title: 'Suspension / Fork Service',
    category: 'Suspension',
  },
];

/**
 * Local fallback invoice extractor matching ServiceBillOcrParser.kt when parse_bill.php is offline.
 */
export function parseReceiptTextLocally(
  rawText: string,
  currentOdometer: number
): ParsedServiceBill {
  const clean = rawText.trim();
  const lower = clean.toLowerCase();

  let title = 'Workshop Periodic Service';
  let primaryCategory = 'General Service';
  const matchedKeywords: string[] = [];
  const matchedCategories: string[] = [];

  for (const rule of CATEGORY_RULES) {
    const hits = rule.keywords.filter((kw) => lower.includes(kw));
    if (hits.length > 0) {
      if (primaryCategory === 'General Service') {
        title = rule.title;
        primaryCategory = rule.category;
      }
      matchedCategories.push(rule.category);
      matchedKeywords.push(...hits);
    }
  }
  const uniqueCats = Array.from(new Set(matchedCategories));
  if (uniqueCats.length === 0) uniqueCats.push('General Service');
  if (uniqueCats.length > 1) {
    title = `Multi-Point Workshop Service (${uniqueCats.length} items)`;
  }

  let nextDueOdometerKm: number | null = null;
  const nextDuePatterns = [
    /(?:next\s*(?:service|oil|maintenance|due)\s*(?:due|date|odo|odometer|km)?|upcoming\s*(?:service|due)\s*(?:at|on|@|km)?|(?:service|oil)\s*due\s*(?:at|on|@|km)?|due\s*(?:at|on|@|km))[\s:.\-@]*([0-9][0-9,]{2,6})/,
    /([0-9][0-9,]{2,6})\s*km\s*(?:due|next)/,
  ];
  for (const rx of nextDuePatterns) {
    const match = lower.match(rx);
    const val = match?.[1] ? Number(match[1].replace(/,/g, '')) : NaN;
    if (Number.isFinite(val) && val >= 100 && val <= 400000) {
      nextDueOdometerKm = val;
      break;
    }
  }

  let odometerKm = Math.max(0, currentOdometer);
  let explicitOdoFound = false;
  const odoPatterns = [
    /(?:odo|odometer|mileage|km\s*reading|kms?\s*run|present\s*km)[\s:.\-]*([0-9][0-9,]{2,6})/,
    /\b([0-9]{3,6})\s*(?:km|kms)\b/,
  ];
  for (const rx of odoPatterns) {
    const match = lower.match(rx);
    const val = match?.[1] ? Number(match[1].replace(/,/g, '')) : NaN;
    if (Number.isFinite(val) && val >= 50 && val <= 400000 && val !== nextDueOdometerKm) {
      odometerKm = val;
      explicitOdoFound = true;
      break;
    }
  }

  const upcomingCue = [
    'upcoming',
    'next service',
    'service due',
    'due at',
    'reminder',
    'estimate',
    'scheduled',
    'appointment',
  ].some((k) => lower.includes(k));
  const paidCue = ['paid', 'tax invoice', 'cash memo', 'receipt', 'grand total', 'gst'].some((k) =>
    lower.includes(k)
  );
  const isUpcomingService =
    upcomingCue && !paidCue && (nextDueOdometerKm !== null || odometerKm >= currentOdometer);
  if (isUpcomingService && odometerKm === currentOdometer && nextDueOdometerKm !== null) {
    odometerKm = nextDueOdometerKm;
  }

  const costPatterns = [
    /(?:grand\s*total|net\s*amount|total\s*amount|total\s*payable|total\s*due|subtotal|amount\s*due|total|amount|est(?:imate)?)[\s:.\-]*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?!\s*(?:km|kms|cc|ml|psi)\b)/g,
    /(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?!\s*(?:km|kms)\b)/g,
  ];
  const amounts: number[] = [];
  for (const rx of costPatterns) {
    for (const match of lower.matchAll(rx)) {
      const val = match[1] ? Number(match[1].replace(/,/g, '')) : NaN;
      const rounded = Math.round(val);
      if (
        Number.isFinite(val) &&
        val >= 50 &&
        val <= 200000 &&
        rounded !== odometerKm &&
        rounded !== (nextDueOdometerKm ?? -1)
      ) {
        amounts.push(val);
      }
    }
  }
  const totalCost = amounts.length > 0 ? `Rs ${Math.round(Math.max(...amounts))}` : '';
  const hasExtractableSignals =
    matchedKeywords.length > 0 ||
    amounts.length > 0 ||
    nextDueOdometerKm !== null ||
    explicitOdoFound;

  const dateMatch = clean.match(
    /\b(\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4})\b/
  );
  const date = dateMatch?.[1] ?? new Date().toISOString().slice(0, 10);

  const uniqueParts = Array.from(new Set(matchedKeywords)).slice(0, 5).join(', ');
  const noteBits: string[] = [
    hasExtractableSignals
      ? isUpcomingService
        ? 'Upcoming Due Service'
        : 'Completed Service Bill'
      : 'No workshop line-items, odometer, or total recognized — review invoice text',
  ];
  if (uniqueParts) noteBits.push(`Items: ${uniqueParts}`);
  if (totalCost) noteBits.push(`Total: ${totalCost}`);
  if (nextDueOdometerKm && !isUpcomingService) noteBits.push(`Next Due @ ${nextDueOdometerKm} km`);

  return {
    title,
    category: primaryCategory,
    matchedCategories: uniqueCats,
    isUpcomingService,
    date,
    odometerKm,
    nextDueOdometerKm,
    totalCost,
    notes: noteBits.join(' · ') || 'Parsed locally in browser',
    hasExtractableSignals,
  };
}
